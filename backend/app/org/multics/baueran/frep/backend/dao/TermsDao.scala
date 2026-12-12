package org.multics.baueran.frep.backend.dao

import io.getquill._
import org.multics.baueran.frep.backend.db

case class TermVersionView(id: Long, docType: String, version: String, title: String, contentText: String, contentUrl: Option[String], publishedAt: String, acceptanceCount: Long)
case class MemberAcceptanceView(docType: String, version: String, title: String, contentText: String, acceptedAt: String)

object TermsPolicy {
  val ConsentRequiredDocTypes: Set[String] = Set("privacy_policy_en", "privacy_policy_de", "terms_of_service")

  def requiresAcceptance(docType: String): Boolean = ConsentRequiredDocTypes.contains(docType)
}

private case class TermVersionRow(id: Long, doc_type: String, version: String, title: String, content_text: String, content_url: Option[String], published_at: java.time.OffsetDateTime)
private case class MemberAcceptanceRow(id: Long, member_id: Int, doc_type: String, terms_version_id: Long, accepted_at: java.time.OffsetDateTime, user_agent: Option[String])
private case class MemberIdRow(member_id: Int)

class TermsDao(dbContext: db.db.DBContext) {

  import dbContext._

  private val termsTable = quote { querySchema[TermVersionRow]("meta.terms_versions") }
  private val acceptancesTable = quote { querySchema[MemberAcceptanceRow]("meta.member_acceptances") }
  private val membersTable = quote { querySchema[MemberIdRow]("member") }

  private def latestTermsRows(): List[TermVersionRow] =
    run(quote(termsTable))
      .groupBy(_.doc_type)
      .values
      .flatMap(_.sortBy(t => (-t.published_at.toInstant.toEpochMilli, -t.id)).headOption)
      .toList
      .sortBy(_.doc_type)

  private def latestConsentRequiredTermsRows(): List[TermVersionRow] =
    latestTermsRows().filter(t => TermsPolicy.requiresAcceptance(t.doc_type))

  def listTerms(): List[TermVersionView] = {
    val q = quote {
      sql"""SELECT tv.id AS "_1", tv.doc_type AS "_2", tv.version AS "_3", tv.title AS "_4", tv.content_text AS "_5", tv.content_url AS "_6", tv.published_at::text AS "_7",
                   COUNT(ma.id) AS "_8"
            FROM meta.terms_versions tv
            LEFT JOIN meta.member_acceptances ma ON ma.terms_version_id = tv.id
            GROUP BY tv.id, tv.doc_type, tv.version, tv.title, tv.content_text, tv.content_url, tv.published_at
            ORDER BY tv.doc_type ASC, tv.published_at DESC, tv.id DESC""".as[Query[(Long, String, String, String, String, Option[String], String, Long)]]
    }
    run(q).map { case (id, docType, version, title, content, url, publishedAt, count) =>
      TermVersionView(id, docType, version, title, content, url, publishedAt, count)
    }
  }

  def getAcceptancesForMember(memberId: Int): List[MemberAcceptanceView] = {
    val rows = run(quote {
      acceptancesTable.filter(_.member_id == lift(memberId))
        .join(termsTable).on(_.terms_version_id == _.id)
    })
    rows
      .groupBy { case (_, tv) => tv.doc_type }
      .values
      .flatMap(_.sortBy { case (ma, tv) => (-tv.published_at.toInstant.toEpochMilli, -tv.id, -ma.accepted_at.toInstant.toEpochMilli) }.headOption)
      .toList
      .sortBy { case (_, tv) => tv.doc_type }
      .map { case (ma, tv) =>
        MemberAcceptanceView(tv.doc_type, tv.version, tv.title, tv.content_text, ma.accepted_at.toString)
      }
  }

  def createTerm(docType: String, version: String, title: String, contentText: String, contentUrl: Option[String], publishedAt: String): Long = {
    val q = quote {
      sql"""INSERT INTO meta.terms_versions (doc_type, version, title, content_text, content_url, published_at)
            VALUES (${lift(docType)}, ${lift(version)}, ${lift(title)}, ${lift(contentText)}, ${lift(contentUrl)}, ${lift(publishedAt)}::timestamptz)"""
        .as[Insert[Long]]
    }
    run(q)
  }

  def deleteTerm(id: Long): Long =
    run(quote(termsTable.filter(_.id == lift(id)).delete))

  def deleteTermWithAcceptances(id: Long): Long = {
    transaction {
      run(quote(acceptancesTable.filter(_.terms_version_id == lift(id)).delete))
      run(quote(termsTable.filter(_.id == lift(id)).delete))
    }
  }

  def getLatestTerms(): List[TermVersionView] =
    latestTermsRows().map(tv => TermVersionView(tv.id, tv.doc_type, tv.version, tv.title, tv.content_text, tv.content_url, tv.published_at.toString, 0L))

  def getMissingLatestTermsForMember(memberId: Int): List[TermVersionView] = {
    val latest = latestConsentRequiredTermsRows()
    if (latest.isEmpty) Nil
    else {
      val acceptedTermIds = run(quote {
        acceptancesTable.filter(_.member_id == lift(memberId)).map(_.terms_version_id)
      }).toSet
      latest.filterNot(tv => acceptedTermIds.contains(tv.id))
        .map(tv => TermVersionView(tv.id, tv.doc_type, tv.version, tv.title, tv.content_text, tv.content_url, tv.published_at.toString, 0L))
    }
  }

  def memberIdsMissingLatestTerms(): Set[Int] = {
    val latestIds = latestConsentRequiredTermsRows().map(_.id).toSet
    if (latestIds.isEmpty) Set.empty
    else {
      val memberIds = run(quote(membersTable.map(_.member_id)))
      val accepted = run(quote(acceptancesTable.filter(a => liftQuery(latestIds.toList).contains(a.terms_version_id)).map(a => (a.member_id, a.terms_version_id))))
      val acceptedByMember = accepted.groupBy(_._1).map { case (mid, rows) => mid -> rows.map(_._2).toSet }
      memberIds.filterNot(mid => latestIds.subsetOf(acceptedByMember.getOrElse(mid, Set.empty[Long]))).toSet
    }
  }
}
