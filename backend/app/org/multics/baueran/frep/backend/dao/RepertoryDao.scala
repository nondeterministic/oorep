package org.multics.baueran.frep.backend.dao

import org.multics.baueran.frep.shared._
import org.multics.baueran.frep.backend.db
import Defs.{ResourceAccessLvl, maxNumberOfResultsPerPage, maxNumberOfSymptoms, smallRepertoriesMaxSize}

import scala.collection.mutable
import io.getquill._

import scala.collection.mutable.ArrayBuffer

class RepertoryDao(dbContext: db.db.DBContext) {

  import dbContext._

  private val Logger = play.api.Logger(this.getClass)

  // The following declarations make the backend somewhat more stateful but not stateful
  // in the sense that they store client information, which would absolutely break the
  // REST-philosophy.  Instead, these vars are a form of caching to avoid uneccessary
  // database queries and should scale, survive restarts, etc.
  //
  // The only thing that these variables don't do is update on database changes without
  // a restart of the backend.  But a database change always requires restarting of the
  // backend, so it's no practical problem.

  private var _remedies: List[Remedy] = List()
  private val _repertories = new Repertories()
  private var _extendedInfosLoggedInUpToPrivate: List[InfoExtended] = List()
  private var _extendedInfosLoggedInUpToProtected: List[InfoExtended] = List()
  private var _extendedInfosAnonymous: List[InfoExtended] = List()
  private val _numberOfRubricsInRep = new mutable.HashMap[String, Int]()

  private def getNumberOfRubrics(abbrev: String): Int = {
    _numberOfRubricsInRep.get(abbrev) match {
      case Some(numberOfRubrics) => numberOfRubrics
      case _ => {
        val numberOfRubrics = run {
          quote {
            query[Rubric].filter(_.abbrev == lift(abbrev)).map(_.id)
          }.size
        }
        if (numberOfRubrics > 0)
          _numberOfRubricsInRep.put(abbrev, numberOfRubrics.toInt)
        else
          Logger.error(s"ERROR: number of rubrics 0 for abbrev '${abbrev}'. This is a bug, in that malformed abbrev information should not have made it this far into the backend.")

        numberOfRubrics.toInt
      }
    }
  }

  // case class Rubric(abbrev: String, id: Int, mother: Option[Int], isMother: Option[Boolean],
  //                   chapterId: Int, fullPath: String, path: Option[String], textt: Option[String])

  def getRubric(rubricId: Int, abbrev: String): Option[Rubric] = {
    run(quote(query[Rubric]
      .filter(rubric => rubric.id == lift(rubricId) && rubric.abbrev == lift(abbrev))
    )) match {
      case r :: Nil => Some(r)
      case _ => None
    }
  }

  // case class RubricRemedy(abbrev: String, rubricId: Int, remedyId: Int, weight: Int, chapterId: Int)

  def getRubricRemedies(rubricId: Int, abbrev: String): List[RubricRemedy] = {
    run(quote(query[RubricRemedy]
      .filter(rr => rr.rubricId == lift(rubricId) && rr.abbrev == lift(abbrev))
    ))
  }

  def getRemedy(remedyId: Int): Option[Remedy] = {
    run(quote(query[Remedy]
      .filter(_.id == lift(remedyId))
    )) match {
      case remedy :: Nil => Some(remedy)
      case _ => None
    }
  }

  def getRemedy(remedyAbbrev: String): Option[Remedy] = {
    run(quote(query[Remedy]
      .filter(_.nameAbbrev == lift(remedyAbbrev))
    )) match {
      case remedy :: Nil => Some(remedy)
      case _ => None
    }
  }

  def getRemedies(): List[Remedy] = {
    if (_remedies.length == 0) {
      Logger.info("RepetoryDao: Getting all remedies from DB...")
      _remedies = run(quote(query[Remedy].filter(_ => true)))
    }

    _remedies
  }

  private def getRemedies(abbrev: String): List[Remedy] = {
    val cleanAbbrev = abbrev.replaceAll("[^0-9A-Za-z\\-]", "")

    if (cleanAbbrev.length == 0 || cleanAbbrev.length > 15)
      return List()

    _repertories.getRemedies(cleanAbbrev) match {
      case Nil => {
        Logger.info("RepertoryDao: Getting abbrev-remedies from DB...")
        val remedies = {
          run {
            quote {
              sql"""select remedy.id, remedy.nameabbrev, remedy.namelong, remedy.namealt
                     from remedy
                        join repertoriesandremedies on abbrev='#${cleanAbbrev}' and remedy.id = any(remedy_ids::int[])"""
                .as[Query[Remedy]]
            }
          }
        }

        (_extendedInfosAnonymous ::: _extendedInfosLoggedInUpToPrivate).find(_.info.abbrev == cleanAbbrev) match {
          case Some(extInfo) => _repertories.put(extInfo, new Remedies(remedies))
          case None => Logger.error("RepertoryDao: tried to add repertory remedies to data structure, but couldn't find extended repertory info.")
        }

        remedies
      }
      case remedies => {
        Logger.info("RepertoryDao: Getting abbrev-remedies from RAM...")
        remedies
      }
    }
  }

  def getRepsAndRemedies(loggedinMember: Option[Member]): List[InfoExtended] = {

    // ////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////
    // There is also this helpful view here in the DB which we query here and which needs REFRESHING,
    // when the DB data changes (e.g., when new repertory is added or rubrics modified manually):
    //
    // (TODO: Can we automatically trigger such a refresh within PostgreSQL, say, tied to modifications  in table 'rubricremedy' or multiple tables?)
    //
    // CREATE MATERIALIZED VIEW repertoriesAndRemedies AS
    //       SELECT abbrev, array_agg(id) AS remedy_ids
    //       FROM (SELECT DISTINCT remedy.id, rubricremedy.abbrev
    //             FROM remedy
    //             JOIN rubricremedy ON remedyid=remedy.id
    //             JOIN info ON rubricremedy.abbrev=info.abbrev
    //             ORDER BY remedy.id)
    //       AS x GROUP BY (abbrev);
    //
    // ===> or rather, the new, udpated version, here:
    //
    // CREATE MATERIALIZED VIEW repertoriesandremedies AS
    //       SELECT info.abbrev, title, languag, authorlastname, authorfirstname, yearr, publisher, license, edition, access, displaytitle,
    //              ARRAY_AGG(DISTINCT remedy.id) AS remedy_ids // TODO: Delete: ', CARDINALITY(ARRAY_AGG(DISTINCT rubricremedy.rubricid)) AS nonemptyrubrics'
    //       FROM info
    //       JOIN rubricremedy ON rubricremedy.abbrev=info.abbrev
    //       JOIN remedy ON remedy.id=rubricremedy.remedyid
    //       GROUP BY(info.abbrev, title, languag, authorlastname, authorfirstname, yearr, publisher, license, edition, access, displaytitle);
    //
    // Or simply refresh a materialized view: `REFRESH MATERIALIZED VIEW repertoriesandremedies;`
    // cf. https://www.postgresql.org/docs/current/sql-refreshmaterializedview.html
    //
    // ////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////

    case class TmpRepsAndRemedies(abbrev: String, title: String, languag: String,
                                  authorLastName: Option[String], authorFirstName: Option[String],
                                  yearr: Option[Int], publisher: Option[String], license: Option[String],
                                  edition: Option[String], access: String, displaytitle: Option[String],
                                  remedy_ids: List[Int])

    object TmpRepsAndRemedies {
      import io.circe.{Decoder, Encoder}
      import io.circe.generic.semiauto.{deriveDecoder, deriveEncoder}
      implicit val myDecoderTmpRepsSandRemedies: Decoder[TmpRepsAndRemedies] = deriveDecoder[TmpRepsAndRemedies]
      implicit val myEncoderTmpRepsSandRemedies: Encoder[TmpRepsAndRemedies] = deriveEncoder[TmpRepsAndRemedies]
    }

    val tmpResults = run {
      quote {
        sql"""SELECT * FROM repertoriesandremedies"""
          .as[Query[TmpRepsAndRemedies]]
      }
    }.map { res =>
      InfoExtended(
        Info(res.abbrev, res.title, res.languag, res.authorLastName, res.authorFirstName, res.yearr, res.publisher, res.license, res.edition, ResourceAccessLvl.withName(res.access), res.displaytitle),
        res.remedy_ids
      )
    }

    loggedinMember match {
      case Some(member) =>
        // Show Public, Default, and Protected if `access` permits it.
        if (member.access.getOrElse("") == ResourceAccessLvl.Private.toString) {
          if (_extendedInfosLoggedInUpToPrivate.length == 0)
            _extendedInfosLoggedInUpToPrivate = tmpResults
          _extendedInfosLoggedInUpToPrivate
        }
        else {
          if (_extendedInfosLoggedInUpToProtected.length == 0)
            _extendedInfosLoggedInUpToProtected = tmpResults.filter(_.info.access != ResourceAccessLvl.Private)
          _extendedInfosLoggedInUpToProtected
        }
      case None =>
        // Show Public and Default.
        if (_extendedInfosAnonymous.length == 0)
          _extendedInfosAnonymous = tmpResults.filter(extendedInfo => extendedInfo.info.access == ResourceAccessLvl.Public || extendedInfo.info.access == ResourceAccessLvl.Default)
        _extendedInfosAnonymous
    }
  }

  def queryRepertory(abbrevFromMenu: String, searchTerms: SearchTerms, page: Int, remedyString: String, minWeight: Int, getRemedies: Boolean, chapterIdOpt: Option[Int] = None, clientIp: String = "-"): Option[(ResultsCazeRubrics, List[ResultsRemedyStats])] = {
    val abbrev = abbrevFromMenu.replaceAll("[^0-9A-Za-z\\-]", "")

    // Determining entered remedy is a bit more work than a simple declaration...
    val remedies = this.getRemedies(abbrev)
    val remedyList = new Remedies(remedies)
    val remedyEntered = remedyList.getRemedyEntered(remedyString) match {
      case RemedyEntered(Some(id), _) => remedies.find(_.id == id)
      case _ => None
    }

    if (remedyString.length > 0 && remedyEntered == None) {
      Logger.error(s"ERROR: Search for '${searchTerms.symptom}' aborted: remedy ${remedyString} not found in repertory.")
      return None
    }

    if (searchTerms.positive.length == 0 && remedyString.length == 0) {
      Logger.error(s"ERROR: Search for '${searchTerms.symptom}' aborted: no positive search terms or remedy entered.")
      return None
    }
    else if (searchTerms.positive.length + searchTerms.negative.length >= maxNumberOfSymptoms) {
      Logger.error(s"ERROR: Cannot enter more than $maxNumberOfSymptoms symptoms.")
      return None
    }
    else if (searchTerms.positive.length == 0 && searchTerms.negative.length > 0 && remedyEntered != None) {
      Logger.error(s"ERROR: Cannot search with just negative search terms.")
      return None
    }
    else if (searchTerms.positive.filter(_.length > 2).length == 0 && remedyEntered == None) {
      Logger.error(s"ERROR: Search term(s) too short.")
      return None
    }

    // Use of approximateSearchTerm is an oversimplification to narrow down the first
    // DB-lookup, which otherwise would return ALWAYS the entire repertory upon a symptom-search.
    val approximateSearchTerm = {
      if (searchTerms.exactPositiveOnly.length > 0)
        "%" + searchTerms.exactPositiveOnly.head.replaceAll("[\\*]", "%").toLowerCase + "%"
      else if (searchTerms.positive.length > 0)
        "%" + searchTerms.positive.head.replaceAll("[^A-Za-z0-9 äÄÜüÖöß\\-]", "").toLowerCase + "%"
      else
        ""
    }

    // We determine the total number of a repertory's rubrics, because small repertories will be presented in
    // full, when the user sends a query - irrespective of the entered search term (cf. Tyler's cold repertory)
    val totalNumberOfRepertoryRubrics = getNumberOfRubrics(abbrev)

    var tmpRubricsAll =
      remedyEntered match {
        // User has NOT provided a remedy in search to restrict it
        case None => {
          // Only when weight > 0, do we do a join with remedies.  Otherwise we also want empty rubrics,
          // i.e., those that have no remedy and therefore no weights (which is the else-case of this
          // if-statement).
          if (minWeight > 0) {
            // The following corresponds roughly to this (except for approx. search term):
            //
            //  select distinct rubric.abbrev, rubric.id, rubric.fullpath from rubric
            //    inner join rubricremedy on rubric.abbrev='publicum' and rubric.fullpath like '%pain%'
            //                               and rubricremedy.abbrev=rubric.abbrev and rubricremedy.weight=1 and rubricremedy.rubricid=rubric.id;
            run {
              quote {
                for {
                  rubric <- query[Rubric]
                  rubricRemedy <- query[RubricRemedy] if {
                    rubric.abbrev == lift(abbrev) &&
                      (lift(chapterIdOpt).isEmpty || rubric.chapterId == lift(chapterIdOpt.getOrElse(-1))) &&
                      rubric.abbrev == rubricRemedy.abbrev &&
                      (rubric.fullPath.toLowerCase.like(lift(approximateSearchTerm)) ||
                        rubric.textt.getOrElse("").toLowerCase.like(lift(approximateSearchTerm)) ||
                        rubric.path.getOrElse("").toLowerCase.like(lift(approximateSearchTerm))) &&
                      rubricRemedy.weight >= lift(minWeight) &&
                      rubricRemedy.rubricId == rubric.id
                  }
                } yield (rubric)
              }.distinct.sortBy(_.fullPath)
            }.filter(_.isMatchFor(searchTerms))
          }
          else {
            run {
              quote {
                query[Rubric]
                  .filter(rubric =>
                    rubric.abbrev == lift(abbrev) &&
                      (lift(chapterIdOpt).isEmpty || rubric.chapterId == lift(chapterIdOpt.getOrElse(-1))) &&
                      (rubric.fullPath.toLowerCase.like(lift(approximateSearchTerm)) ||
                        rubric.textt.getOrElse("").toLowerCase.like(lift(approximateSearchTerm)) ||
                        rubric.path.getOrElse("").toLowerCase.like(lift(approximateSearchTerm)))
                  )
              }
            }.filter(_.isMatchFor(searchTerms))
              .sortBy(_.fullPath)
          }
        }
        // User has provided a remedy in search to restrict it
        case Some(remedy) => {
          if (searchTerms.positive.length > 0) {
            run {
              quote {
                for {
                  rubric <- query[Rubric]
                  rubricRemedy <- query[RubricRemedy] if {
                    rubric.abbrev == lift(abbrev) &&
                      (lift(chapterIdOpt).isEmpty || rubric.chapterId == lift(chapterIdOpt.getOrElse(-1))) &&
                      rubric.abbrev == rubricRemedy.abbrev &&
                      (rubric.fullPath.toLowerCase.like(lift(approximateSearchTerm)) ||
                        rubric.textt.getOrElse("").toLowerCase.like(lift(approximateSearchTerm)) ||
                        rubric.path.getOrElse("").toLowerCase.like(lift(approximateSearchTerm))) &&
                      rubricRemedy.weight >= lift(minWeight) &&
                      rubricRemedy.rubricId == rubric.id &&
                      rubricRemedy.remedyId == lift(remedy).id
                  }
                } yield (rubric)
              }.distinct.sortBy(_.fullPath)
            }.filter(_.isMatchFor(searchTerms))
          }
          else {
            run {
              quote {
                for {
                  rubric <- query[Rubric]
                  rubricRemedy <- query[RubricRemedy] if {
                    rubric.abbrev == lift(abbrev) &&
                      (lift(chapterIdOpt).isEmpty || rubric.chapterId == lift(chapterIdOpt.getOrElse(-1))) &&
                      rubric.abbrev == rubricRemedy.abbrev &&
                      rubricRemedy.weight >= lift(minWeight) &&
                      rubricRemedy.rubricId == rubric.id &&
                      rubricRemedy.remedyId == lift(remedy).id
                  }
                } yield (rubric)
              }.distinct.sortBy(_.fullPath)
            }
          }
        }
      }

    // If search was not successful, we stop if repertory was of normal, big size.
    // But if repertory was small, we simply return the entire repertory instead.
    if (tmpRubricsAll.length <= 0) {
      if (totalNumberOfRepertoryRubrics > smallRepertoriesMaxSize) {
        return None
      } else {
        tmpRubricsAll = chapterIdOpt match {
          case Some(chId) => run(query[Rubric].filter(r => r.abbrev == lift(abbrev) && r.chapterId == lift(chId))).sortBy(_.fullPath)
          case None => run(query[Rubric].filter(_.abbrev == lift(abbrev))).sortBy(_.fullPath)
        }
      }
    }

    val remedyStats = new ArrayBuffer[ResultsRemedyStats]()
    if (getRemedies == true) {
      val rawQuery = quote {
        sql"""SELECT rem.nameabbrev, count(rem.nameabbrev), sum(rr.weight) AS cumulativeweight FROM rubric AS rub
                 JOIN rubricremedy AS rr ON rub.id = rr.rubricid AND rr.abbrev='#${abbrev}' AND rr.rubricid IN (#${tmpRubricsAll.map(_.id).mkString(",")})
                 JOIN remedy AS rem ON rem.id=rr.remedyid AND rub.abbrev=rr.abbrev
                 GROUP BY rem.nameabbrev ORDER BY count DESC"""
            .as[Query[ResultsRemedyStats]]
      }
      val result = run(rawQuery)
      remedyStats.addAll(result)
    }

    val tmpRubricsTruncated =
      tmpRubricsAll
        .drop(page * maxNumberOfResultsPerPage) // Start on page <page>, where each page is maxNumberOfResultsPerPage long (so first page is obviously 0!!)
        .take(maxNumberOfResultsPerPage)

    val tmpRubricRemedies = run {
      quote {
        query[RubricRemedy]
          .filter(rr =>
            rr.abbrev == lift(abbrev)
              && liftQuery(tmpRubricsTruncated.map(_.id)).contains(rr.rubricId)
          )
      }
    }

    val tmpRemedies = run {
      quote {
        query[Remedy]
          .filter(r =>
            liftQuery(tmpRubricRemedies.map(_.remedyId)).contains(r.id)
          )
      }
    }

    // println(s"tmpRemedies: #${tmpRemedies.length}")

    def getWeightedRemedies(rubric: Rubric) = {
      tmpRubricRemedies.filter(_.rubricId == rubric.id).map(rr =>
        WeightedRemedy(tmpRemedies.filter(_.id == rr.remedyId).head, rr.weight))
    }

    //    case class CazeRubric(id: Int,
    //                          subRubrics: List[CazeSubRubric],
    //                          var rubricWeight: Int,
    //                          var rubricLabel: Option[String]) {
    // val caseRubrics = tmpRubricsTruncated.map(rubric => CazeRubric(rubric, abbrev, 1, None, getWeightedRemedies(rubric)))

    // Compute the to be returned results...
    val caseRubrics = tmpRubricsTruncated.map(rubric => 
      CazeRubric(-1, -1, List(CazeSubRubric(rubric, getWeightedRemedies(rubric))), 1, None)
    )
    val returnTotalNumberOfPages = math.ceil(tmpRubricsAll.size.toDouble / maxNumberOfResultsPerPage.toDouble).toInt
    Logger.info(s"[${clientIp}] queryRepertory(abbrev: ${abbrev}, symptom: ${searchTerms.symptom}, page: ${page}, remedy: ${remedyString}, weight: ${minWeight}, getRemedies: $getRemedies) found ${tmpRubricsAll.size} rubrics.")
    Some((ResultsCazeRubrics(totalNumberOfRepertoryRubrics, tmpRubricsAll.size, returnTotalNumberOfPages, page, caseRubrics), remedyStats.toList))
  }

  def getChaptersForBrowse(abbrevFromMenu: String): List[RepertoryBrowseChapterInfo] = {
    val abbrev = abbrevFromMenu.replaceAll("[^0-9A-Za-z\\-]", "")
    val chapters = quote {
      querySchema[Chapter]("chapter", _.text -> "textt")
    }
    val chapterList = run(quote(chapters.filter(_.abbrev == lift(abbrev)).sortBy(_.id)))
    val chapterIds = chapterList.map(_.id)
    val countsByChapter: Map[Int, Int] =
      if (chapterIds.isEmpty) Map.empty
      else run(
        quote(
          query[RubricRemedy]
            .filter(rr => rr.abbrev == lift(abbrev) && liftQuery(chapterIds).contains(rr.chapterId))
            .groupBy(_.chapterId)
            .map { case (chapterId, rows) => (chapterId, rows.map(_.rubricId).distinct.size) }
        )
      ).map { case (chapterId, count) => (chapterId, count.toInt) }.toMap

    chapterList.map(ch => RepertoryBrowseChapterInfo(ch, countsByChapter.getOrElse(ch.id, 0)))
  }

  def getBrowseChapterRubrics(abbrevFromMenu: String, chapterId: Int): List[RepertoryBrowseRubric] = {
    val abbrev = abbrevFromMenu.replaceAll("[^0-9A-Za-z\\-]", "")
    val rubrics = run(
      quote(
        query[Rubric]
          .filter(r => r.abbrev == lift(abbrev) && r.chapterId == lift(chapterId))
          .sortBy(r => r.id)
      )
    )
    val rubricIdsWithRemedies =
      if (rubrics.isEmpty) Set.empty[Int]
      else run(
        quote(
          query[RubricRemedy]
            .filter(rr => rr.abbrev == lift(abbrev) && rr.chapterId == lift(chapterId))
            .map(_.rubricId)
            .distinct
        )
      ).toSet

    rubrics.map(r => RepertoryBrowseRubric(r.id, r.mother, r.isMother, r.chapterId, r.fullPath, r.path, rubricIdsWithRemedies.contains(r.id)))
  }

  def getRubricRemediesForBrowse(abbrevFromMenu: String, rubricId: Int): Option[RepertoryRubricRemedies] = {
    val abbrev = abbrevFromMenu.replaceAll("[^0-9A-Za-z\\-]", "")
    getRubric(rubricId, abbrev).map { rubric =>
      val rubricRemedies = getRubricRemedies(rubricId, abbrev)
      val remedies = if (rubricRemedies.isEmpty) List.empty[Remedy]
      else run(quote(query[Remedy].filter(r => liftQuery(rubricRemedies.map(_.remedyId)).contains(r.id))))
      val weighted = rubricRemedies.flatMap { rr =>
        remedies.find(_.id == rr.remedyId).map(rem => WeightedRemedy(rem, rr.weight))
      }.sortBy(wr => (-wr.weight, wr.remedy.nameAbbrev.toLowerCase))
      RepertoryRubricRemedies(rubric, weighted)
    }
  }

  def getRubricContext(abbrev: String, rubricId: Int): Option[(Rubric, Option[Chapter])] = {
    val safeAbbrev = abbrev.replaceAll("[^0-9A-Za-z\\-]", "")
    getRubric(rubricId, safeAbbrev).map { rubric =>
      val chapters = quote { querySchema[Chapter]("chapter", _.text -> "textt") }
      val chapter = run(quote(chapters.filter(c => c.id == lift(rubric.chapterId) && c.abbrev == lift(rubric.abbrev)))).headOption
      (rubric, chapter)
    }
  }

  def getAllRemedies(): List[Remedy] =
    run(quote(query[Remedy])).sortBy(r => (r.nameAbbrev.toLowerCase, r.id))

  def getRubricWeightedRemedies(abbrev: String, rubricId: Int): List[WeightedRemedy] = {
    val safeAbbrev = abbrev.replaceAll("[^0-9A-Za-z\\-]", "")
    val rubricRemedies = getRubricRemedies(rubricId, safeAbbrev)
    if (rubricRemedies.isEmpty) Nil
    else {
      val remedies = run(quote(query[Remedy].filter(r => liftQuery(rubricRemedies.map(_.remedyId)).contains(r.id))))
      rubricRemedies.flatMap { rr =>
        remedies.find(_.id == rr.remedyId).map(rem => WeightedRemedy(rem, rr.weight))
      }.sortBy(wr => (-wr.weight, wr.remedy.nameAbbrev.toLowerCase, wr.remedy.id))
    }
  }

  def updateRubricAndRemedies(abbrev: String, rubricId: Int, chapterId: Int, path: Option[String], textt: Option[String], remedies: List[(Int, Int)]): Unit = {
    val safeAbbrev = abbrev.replaceAll("[^0-9A-Za-z\\-]", "")
    transaction {
      run(quote {
        query[Rubric]
          .filter(r => r.id == lift(rubricId) && r.abbrev == lift(safeAbbrev))
          .update(_.path -> lift(path), _.textt -> lift(textt))
      })
      run(quote(query[RubricRemedy].filter(rr => rr.abbrev == lift(safeAbbrev) && rr.rubricId == lift(rubricId)).delete))
      if (remedies.nonEmpty) {
        val rows = remedies.map { case (remedyId, weight) => RubricRemedy(safeAbbrev, rubricId, remedyId, weight, chapterId) }
        run(quote(liftQuery(rows).foreach(r => query[RubricRemedy].insertValue(r))))
      }
    }
  }

}
