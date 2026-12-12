package org.multics.baueran.frep.backend.controllers

import javax.inject.*
import io.circe.syntax.*
import io.circe.Json
import play.api.mvc._
import org.multics.baueran.frep.backend.dao.{CazeDao, EmailHistoryDao, FileDao, MMDao, MemberDao, PasswordChangeRequestDao, RepertoryDao, SystemSettingsDao}
import org.multics.baueran.frep.shared._
import org.multics.baueran.frep.backend.db.db.DBContext
import org.multics.baueran.frep.backend.security.{SessionGuard, SessionGuardDecision}
import Defs._
import play.api.libs.json.JsResult.Exception

import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat

/**
 * This controller creates an `Action` to handle HTTP requests to the application's home page.
 */

@Singleton
class Get @Inject()(cc: ControllerComponents, dbContext: DBContext, sessionGuard: SessionGuard) extends AbstractController(cc) with ServerUrl {
  // TODO: I'm not sure, if DAOs shouldn't be local to the calling methods due to potential locking-waiting issues with many requests. I simply don't know enough how Play controllers handle concurrent access, really...
  // TODO: If there are every problems that smell like that, turn those DAOs local to the method that is using them and remove those global variables here!
  cazeDao = new CazeDao(dbContext)
  fileDao = new FileDao(dbContext)
  memberDao = new MemberDao(dbContext)
  passwordDao = new PasswordChangeRequestDao(dbContext)
  emailHistoryDao = new EmailHistoryDao(dbContext)
  repertoryDao = new RepertoryDao(dbContext)
  mmDao = new MMDao(dbContext)
  systemSettingsDao = new SystemSettingsDao(dbContext)
  private val termsDao = new org.multics.baueran.frep.backend.dao.TermsDao(dbContext)

  private def redirectIfTermsPending(request: Request[AnyContent]): Option[Result] =
    getAuthenticatedUser(request) match {
      case Some(member) if termsDao.getMissingLatestTermsForMember(member.member_id).nonEmpty =>
        Some(Redirect(routes.Get.acceptTermsPage()))
      case _ => None
    }

  private val Logger = play.api.Logger(this.getClass)

  private def withAnonymousSession(result: Result, request: RequestHeader): Result = {
    val (sid, _) = sessionGuard.ensureSession(request)
    if (sid.nonEmpty && !request.session.get("sid").contains(sid)) result.addingToSession("sid" -> sid)(request)
    else result
  }

  private def guardedApi(expensive: Boolean = false)(block: Request[AnyContent] => Result): Action[AnyContent] = Action { request =>
    sessionGuard.checkPublicApi(request, expensive) match {
      case SessionGuardDecision.Allowed(sid, newSession) =>
        val res = block(request)
        if (newSession && sid.nonEmpty) res.addingToSession("sid" -> sid)(request) else res
      case SessionGuardDecision.Rejected(res) => res
    }
  }

  /**
    * Login is handled by an external service provider, such as mod_auth_mellon, and an external
    * identiy provider, such as SimpleSAML, for example. In this scenario, you should run OOREP
    * behind an (Apache) reverse proxy and intercept calls to the location "/login", such that a
    * valid Mellon user is required and requested for this location.
    *
    * OOREP doesn't do any authentication itself, it merely expects the web server (or rather:
    * reverse proxy) to send the variable "X-Remote-User" to the application server, containing
    * the authenticated user's ID (see @getAuthenticatedUser).  So this method here merely
    * redirects to the landing page and won't do anything, unless your web server / reverse proxy
    * handles incoming connections to "/login" separately.
    *
    * see @logout
    */

  def login() = Action { implicit request: Request[AnyContent] =>
    getAuthenticatedUser(request) match {
      case None =>
        Logger.error(s"[${sessionGuard.clientIp(request)}] login() not completed successfully: sending user to logout to be safe.")
        Redirect(sys.env.get("OOREP_URL_LOGOUT").getOrElse(""))
      case Some(member) =>
        memberDao.increaseLoginCounter(member.member_id)
        memberDao.setLastSeen(member.member_id, new MyDate())
        Logger.debug(s"[${sessionGuard.clientIp(request)}] login() completed for user ${member.member_id.toString}.")
        Redirect(serverUrl(request))
          .withCookies(Cookie(CookieFields.cookiePopupAccepted.toString, "1", secure = true, httpOnly = false))
    }
  }

  /**
    * Logout is handled by an external service provider, such as mod_auth_mellon, for example.
    * A valid logout URL could be https://www.oorep.com/mellon/logout?ReturnTo=https://www.oorep.com/
    * when /mellon/ is your Mellon-endpoint path. (You will also need an IdP for all this to work,
    * such as SimpleSAML, for example.)
    *
    * see @login
    */

  def logout() = Action { implicit request: Request[AnyContent] =>
    Redirect(sys.env.get("OOREP_URL_LOGOUT").getOrElse(""))
  }

  def show(repertory: String, symptom: String, page: Int, remedyString: String, minWeight: Int, chapterId: Int = -1) = Action { implicit request: Request[AnyContent] =>
    withAnonymousSession(Ok(views.html.index_lookup(request, repertory, URLEncoder.encode(symptom, StandardCharsets.UTF_8.toString()), page - 1, remedyString, minWeight, chapterId, s"OOREP - ${symptom} (${repertory})")), request)
  }

  def showMM(materiaMedica: String, symptom: String, page: Int, hideSections: Boolean, remedyString: String) = Action { implicit (request: Request[AnyContent]) =>
    withAnonymousSession(Ok(views.html.index_lookup_mm(request, materiaMedica, URLEncoder.encode(symptom, StandardCharsets.UTF_8.toString()), page - 1, hideSections, remedyString, s"OOREP - ${symptom} (${materiaMedica})")), request)
  }

  def admin() = Action { implicit request: Request[AnyContent] =>
    getAuthenticatedUser(request) match {
      case Some(member) if member.isadmin.contains(true) =>
        withAnonymousSession(Ok(views.html.index_static_content(request, views.html.partial.admin.render(), "OOREP - Admin")), request)
      case Some(_) =>
        Forbidden("Admin access required.")
      case None =>
        Unauthorized("Authentication required.")
    }
  }

  def serve_static_html(page: String) = Action { implicit request: Request[AnyContent] =>
    val maybeTermsRedirect = if (page == "index") redirectIfTermsPending(request) else None
    val result = maybeTermsRedirect.getOrElse {
      page match {
        case "index" => Ok(views.html.index_landing(request))
        case "cookies" => Ok(views.html.index_static_content(request, views.html.partial.cookies.render(), "OOREP - Privacy policy"))
        case "contact" => Ok(views.html.index_static_content(request, views.html.partial.contact.render(), "OOREP - Contact"))
        case "datenschutz" => Ok(views.html.index_static_content(request, views.html.partial.datenschutz.render(), "OOREP - Datenschutzerklärung"))
        case "faq" => Ok(views.html.index_static_content(request, views.html.partial.faq.render(), "OOREP - Frequently asked questions and answers"))
        case "forgot_password" => Ok(views.html.index_static_content(request, views.html.partial.forgot_password.render(), s"OOREP ${xml.Utility.escape("—")} open online homeopathic repertory"))
        case "impressum" => Ok(views.html.index_static_content(request, views.html.partial.impressum.render(), "OOREP - Impressum", "de"))
        case "register" => Ok(views.html.index_static_content(request, views.html.partial.register.render(), "OOREP - Registration"))
        case _ => NotFound(views.html.defaultpages.notFound("GET", page))
      }
    }
    withAnonymousSession(result, request)
  }

  def acceptTermsPage() = Action { implicit request: Request[AnyContent] =>
    getAuthenticatedUser(request) match {
      case Some(member) =>
        val missing = termsDao.getMissingLatestTermsForMember(member.member_id)
        if (missing.isEmpty) Redirect(serverUrl(request))
        else withAnonymousSession(Ok(views.html.index_static_content(request, views.html.partial.accept_terms.render(missing, request), "OOREP - Accept terms")), request)
      case None =>
        Unauthorized("Authentication required.")
    }
  }

  def changePassword(pcrId: String) = Action { implicit request: Request[AnyContent] =>
    val errorMessage = s"Get: The password-change-request ID is invalid or has expired. Go to main page ${serverUrl(request)} and create a new request, if you still want to change your password."

    val passwordChangeRequestInstance = passwordDao.get(pcrId) match {
      case entry :: Nil => Some(entry)
      case _ => None
    }

    passwordChangeRequestInstance match {
      case Some(pcr) =>
        val pcrDate = new MyDate((new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ")).parse(pcr.date_))

        // A password change request must not be older than 5h...
        if (pcrDate.age() <= 5.0)
          Ok(views.html.index_changepassword(request, pcr.member_id, pcr.id, s"OOREP ${xml.Utility.escape("—")} open online homeopathic repertory"))
        else
          BadRequest(views.html.defaultpages.badRequest("GET", request.uri, errorMessage))

      case None =>
        BadRequest(views.html.defaultpages.badRequest("GET", request.uri, errorMessage))
    }
  }
  
  def apiDisplayGetErrorPage(message: String) = Action { implicit (request: Request[AnyContent]) =>
    BadRequest(views.html.defaultpages.badRequest("GET", request.uri, message))
  }

  def apiStoreCookie(name: String, value: String) = Action { (request: Request[AnyContent]) =>
    if (name == CookieFields.cookiePopupAccepted.toString)
      Ok.withCookies(Cookie(CookieFields.cookiePopupAccepted.toString, value, secure = true, httpOnly = false))
    else if (name == CookieFields.theme.toString)
      Ok.withCookies(Cookie(CookieFields.theme.toString, value, secure = true, httpOnly = false))
    else {
      Logger.error(s"Get: [${sessionGuard.clientIp(request)}] apiStoreCookie(${name}, ${value}): failed")
      BadRequest
    }
  }

  def apiAuthenticate() = Action { (request: Request[AnyContent]) =>
    getAuthenticatedUser(request) match {
      case Some(member) =>
        Ok(member.member_id.toString)
      case None =>
        Logger.warn(s"[${sessionGuard.clientIp(request)}] apiAuthenticate(): User cannot be authenticated.")
        Unauthorized(s"Get: apiAuthenticate(): User cannot be authenticated.")
    }
  }

  def apiAvailableRemedies() = guardedApi() { (request: Request[AnyContent]) =>
    Ok(repertoryDao.getRemedies().asJson.toString())
  }

  def apiAvailableRepertoriesAndRemedies() = guardedApi() { (request: Request[AnyContent]) =>
    Ok((repertoryDao.getRepsAndRemedies(getAuthenticatedUser(request)).asJson.toString))
  }

  def apiAvailableMateriaMedicasAndRemedies() = guardedApi() { (request: Request[AnyContent]) =>
    Ok(mmDao.getMMsAndRemedies(getAuthenticatedUser(request)).asJson.toString())
  }

  def apiSecSettings(memberId: Int) = Action { implicit (request: Request[AnyContent]) =>
    getAuthenticatedUser(request) match {
      case None =>
        Logger.error(s"[${sessionGuard.clientIp(request)}] apiSecSettings() failed: not authenticated")
        Unauthorized(s"Get: apiSecSettings() failed: not authenticated")
      case Some(member) =>
        if (!isUserAuthorized(request, memberId)) {
          Logger.error(s"[${sessionGuard.clientIp(request)}] apiSecSettings() failed: not authorised")
          Forbidden(s"Get: apiSecSettings() failed: not authorised")
        } else {
          Ok(member.asJson.toString())
        }
    }
  }

  /**
    * Won't actually return files with associated cases, but a list of tuples, (file ID, file header, file creation date).
    */
  def apiSecAvailableFiles(memberId: Int) = Action { (request: Request[AnyContent]) =>
    getAuthenticatedUser(request) match {
      case None =>
        Logger.error(s"[${sessionGuard.clientIp(request)}] apiSecAvailableFiles() failed: not authenticated")
        Unauthorized(s"Get: apiSecAvailableFiles() failed: not authenticated")
      case Some(_) =>
        if (!isUserAuthorized(request, memberId)) {
          Logger.error(s"[${sessionGuard.clientIp(request)}] apiSecAvailableFiles() failed: not authorised")
          Forbidden(s"Get: apiSecAvailableFiles() failed: not authorised")
        } else {
          val dbFiles = fileDao.getDbFilesForMember(memberId)
          Ok(dbFiles.asJson.toString())
        }
    }
  }

  def apiSecGetFile(fileId: String) = Action { (request: Request[AnyContent]) =>
    getAuthenticatedUser(request) match {
      case None =>
        Logger.error(s"[${sessionGuard.clientIp(request)}] apiSecGetFile(): not authenticated")
        Unauthorized(s"Get: apiSecGetFile(): not authenticated")
      case Some(_) => {
        fileDao.getFIle(fileId.toInt) match {
          case file :: Nil =>
            if (!isUserAuthorized(request, file.member_id)) {
              Logger.error(s"[${sessionGuard.clientIp(request)}] apiSecGetFile() failed: not authorised")
              Forbidden(s"Get: apiSecGetFile() failed: not authorised")
            } else {
              Ok(file.asJson.toString())
            }
          case _ =>
            Logger.error(s"[${sessionGuard.clientIp(request)}] apiSecGetFile() returned nothing")
            BadRequest(s"Get: apiSecGetFile() returned nothing")
        }
      }
    }
  }

  def apiSecGetCase(caseId: String) = Action { (request: Request[AnyContent]) =>
    getAuthenticatedUser(request) match {
      case Some(member) if (caseId.forall(_.isDigit)) => {
        cazeDao.get(caseId.toInt) match {
          case Some(caze) if (caze.member_id == member.member_id) =>
            if (!isUserAuthorized(request, caze.member_id)) {
              Logger.error(s"[${sessionGuard.clientIp(request)}] apiSecGetCase() failed: not authorised.")
              Forbidden(s"Get: apiSecGetCase() failed: not authorised.")
            } else {
              Ok(caze.asJson.toString())
            }
          case _ =>
            Logger.error(s"[${sessionGuard.clientIp(request)}] apiSecGetCase() failed: DB returned nothing.")
            BadRequest(s"Get: apiSecGetCase() failed: DB returned nothing.")
        }
      }
      case _ =>
        Unauthorized(s"Get: apiSecGetCase() failed: not authenticated.")
    }
  }

  def apiSecGetCaseRubrics(caseId: Int, caseMemberId: Int) = Action { (request: Request[AnyContent]) =>
    getAuthenticatedUser(request) match {
      case Some(member) if (caseMemberId == member.member_id) => {
        cazeDao.getCaseRubrics(caseId) match {
          case cazeRubrics  =>
            if (!isUserAuthorized(request, caseMemberId)) {
              Logger.error(s"[${sessionGuard.clientIp(request)}] apiSecGetCaseRubrics() failed: not authorised.")
              Forbidden(s"Get: apiSecGetCaseRubrics() failed: not authorised.")
            } else {
              Ok(cazeRubrics.asJson.toString())
            }
        }
      }
      case _ =>
        Unauthorized(s"Get: apiSecGetCaseRubrics() failed: not authenticated or authorized.")
    }
  }

  /**
    * Returns basically a list of pairs with single entries like
    *
    * (file_description, Some(case_id), Some("[date] 'header'")),
    *
    * but JSON-encoded, of course.  (Descr, None, None) if no cases
    * are associated.
    */
  // TODO: This, unfortunately, is a super slow method and needs improvement!! (or rather, it needs improvement inside FileDao.scala)
  def apiSecFileOverview(fileId: String) = Action { implicit (request: Request[AnyContent]) =>
    getAuthenticatedUser(request) match {
      case Some(_) if (fileId.forall(_.isDigit)) =>
        val files = fileDao.getFIle(fileId.toInt)

        if (files.length > 0) {
          val results =
            files
              .flatMap(f =>
                f.cazes match {
                  case Nil => List(FileOverviewRow(f.description, None, None))
                  case cazes => cazes.map(c => FileOverviewRow(f.description, Some(c.id), Some(s"[${c.date.take(10)}] '${c.header}'")))
                }
              )

          if (!isUserAuthorized(request, files.head.member_id)) {
            Logger.error(s"[${sessionGuard.clientIp(request)}] apiSecFileOverview() failed: not authorised")
            Forbidden(s"Get: apiSecFileOverview() failed: not authorised")
          }
          else
            Ok(results.asJson.toString())
        }
        else {
          Logger.warn(s"[${sessionGuard.clientIp(request)}] apiSecFileOverview(${fileId}): nothing found.")
          NoContent
        }
      case _ =>
        Logger.error(s"[${sessionGuard.clientIp(request)}] apiSecFileOverview failed: not authenticated")
        Unauthorized(s"Get: apiSecFileOverview failed: not authenticated")
    }
  }

  def apiLookupRep(repertoryAbbrev: String, symptom: String, page: Int, remedyString: String, minWeight: Int, getRemedies: Int, chapterId: Int = -1): Action[AnyContent] =
    guardedApi(expensive = true) { (request: Request[AnyContent]) =>
      // We don't allow '*' in the middle of a search term.  '*' can only be at beginning or end of a word, whether exact search term or not.
      if (symptom.trim.matches(".*\\w+\\*\\w+.*") || symptom.trim.contains(" * ")) {
        NoContent
      } else {
        val searchTerms = new SearchTerms(symptom.trim)
        val cleanedUpAbbrev = repertoryAbbrev.replaceAll("[^0-9A-Za-z\\-]", "")
        val chapterFilter = if (chapterId >= 0) Some(chapterId) else None

        // Check if user is allowed to access the resource at all (might be Private or Protected and user not logged in)
        if (repertoryDao.getRepsAndRemedies(getAuthenticatedUser(request)).find(_.info.abbrev == cleanedUpAbbrev) == None) {
          Logger.warn(s"[${sessionGuard.clientIp(request)}] apiLookupRep(abbrev: ${repertoryAbbrev}, symptom: ${symptom}, page: ${page}, remedy: ${remedyString}, weight: ${minWeight}, chapterId: ${chapterId}): user not allowed to access ressource.")
          NoContent
        }
        else {
          // Do actual look-up and return results in case of success.
          repertoryDao.queryRepertory(cleanedUpAbbrev, searchTerms, page, remedyString.trim, minWeight, getRemedies != 0, chapterFilter, clientIp = sessionGuard.clientIp(request)) match {
            case Some((ResultsCazeRubrics(totalNumberOfRepertoryRubrics, totalNumberOfResults, totalNumberOfPages, page, results), remedyStats)) if (totalNumberOfPages > 0) =>
              Ok((ResultsCazeRubrics(totalNumberOfRepertoryRubrics, totalNumberOfResults, totalNumberOfPages, page, results), remedyStats).asJson.toString())
            case _ =>
              Logger.info(s"[${sessionGuard.clientIp(request)}] apiLookupRep(abbrev: ${repertoryAbbrev}, symptom: ${symptom}, page: ${page}, remedy: ${remedyString}, weight: ${minWeight}, chapterId: ${chapterId}): no results found")
              NoContent
          }
        }
      }
    }

  def apiLookupMM(mmAbbrev: String, symptom: String, page: Int, remedyString: String): Action[AnyContent] =
    guardedApi(expensive = true) { (request: Request[AnyContent]) =>
      // We don't allow '*' in the middle of a search term.  '*' can only be at beginning or end of a word, whether exact search term or not.
      if (symptom.trim.matches(".*\\w+\\*\\w+.*") || symptom.trim.contains(" * ")) {
        NoContent
      } else {
        val searchTerms = new SearchTerms(symptom.trim)
        val cleanedUpAbbrev = mmAbbrev.replaceAll("[^0-9A-Za-z\\-]", "")

        // Check if user is allowed to access the resource at all (might be Private or Protected and user not logged in)
        if (mmDao.getMMsAndRemedies(getAuthenticatedUser(request)).find(_.mminfo.abbrev == cleanedUpAbbrev) == None) {
          Logger.info(s"[${sessionGuard.clientIp(request)}] apiLookupMM(abbrev: ${mmAbbrev}, symptom: ${symptom}, page: ${page}, remedy: ${remedyString}): user not allowed to access ressource.")
          NoContent
        }
        else {
          // Do actual look-up and return results in case of success.
          mmDao.getSectionHits(cleanedUpAbbrev, searchTerms, page, Some(remedyString), clientIp = sessionGuard.clientIp(request)) match {
            case Some(sectionHits) if (sectionHits.results.length > 0 || sectionHits.numberOfMatchingSectionsPerChapter.length > 0) =>
              Ok(sectionHits.asJson.toString())
            case _ =>
              Logger.info(s"[${sessionGuard.clientIp(request)}] apiLookupMM(abbrev: ${mmAbbrev}, symptom: ${symptom}, page: ${page}, remedy: ${remedyString}): no results found")
              NoContent
          }
        }
      }
    }

  def apiBrowseRepertory(repertory: String): Action[AnyContent] =
    guardedApi(expensive = true) { (request: Request[AnyContent]) =>
      val cleanedUpAbbrev = repertory.replaceAll("[^0-9A-Za-z\\-]", "")
      if (repertoryDao.getRepsAndRemedies(getAuthenticatedUser(request)).find(_.info.abbrev == cleanedUpAbbrev).isEmpty) {
        Logger.warn(s"[${sessionGuard.clientIp(request)}] apiBrowseRepertory(abbrev: ${repertory}): user not allowed to access resource.")
        NoContent
      }
      else {
        val chapters = repertoryDao.getChaptersForBrowse(cleanedUpAbbrev)
        if (chapters.isEmpty) {
          Logger.info(s"[${sessionGuard.clientIp(request)}] apiBrowseRepertory(abbrev: ${repertory}): no chapters found")
          NoContent
        }
        else
          Ok(RepertoryBrowseChaptersResponse(chapters).asJson.toString())
      }
    }

  def apiBrowseChapter(repertory: String, chapterId: Int): Action[AnyContent] =
    guardedApi(expensive = true) { (request: Request[AnyContent]) =>
      val cleanedUpAbbrev = repertory.replaceAll("[^0-9A-Za-z\\-]", "")
      if (repertoryDao.getRepsAndRemedies(getAuthenticatedUser(request)).find(_.info.abbrev == cleanedUpAbbrev).isEmpty) {
        Logger.warn(s"[${sessionGuard.clientIp(request)}] apiBrowseChapter(abbrev: ${repertory}, chapterId: ${chapterId}): user not allowed to access resource.")
        NoContent
      }
      else {
        val rubrics = repertoryDao.getBrowseChapterRubrics(cleanedUpAbbrev, chapterId)
        Ok(RepertoryBrowseChapterResponse(chapterId, rubrics).asJson.toString())
      }
    }

  def apiBrowseRubricRemedies(repertory: String, rubricId: Int): Action[AnyContent] =
    guardedApi(expensive = true) { (request: Request[AnyContent]) =>
      val cleanedUpAbbrev = repertory.replaceAll("[^0-9A-Za-z\\-]", "")
      if (repertoryDao.getRepsAndRemedies(getAuthenticatedUser(request)).find(_.info.abbrev == cleanedUpAbbrev).isEmpty) {
        Logger.warn(s"[${sessionGuard.clientIp(request)}] apiBrowseRubricRemedies(abbrev: ${repertory}, rubricId: ${rubricId}): user not allowed to access resource.")
        NoContent
      }
      else {
        repertoryDao.getRubricRemediesForBrowse(cleanedUpAbbrev, rubricId) match {
          case Some(result) => Ok(result.asJson.toString())
          case None =>
            Logger.info(s"[${sessionGuard.clientIp(request)}] apiBrowseRubricRemedies(abbrev: ${repertory}, rubricId: ${rubricId}): rubric not found")
            NoContent
        }
      }
    }

}

// Used in HTML-templates/-files
object Get extends ServerUrl {
  val staticServerUrl = serverUrl()
  val staticAssetsPath = "/assets/html"
}
