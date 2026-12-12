package org.multics.baueran.frep.backend.controllers

import javax.inject._
import play.api.mvc._

import scala.concurrent.Future
import scala.concurrent.ExecutionContext.Implicits.global
import scala.util.{Failure, Success}
import org.multics.baueran.frep._
import shared.{CazeRubric, CazeRubricJsonHelper, Caze, EmailHistory, FIle, MyDate, PasswordChangeRequest, Member}
import backend.db.db.DBContext
import org.multics.baueran.frep.backend.dao.SystemSettingsDao

import io.circe.syntax.*
import io.circe.Json

import io.circe.parser._
import io.circe.generic.auto._ // Brings implicit Decoders for standard types (like List[Int]) into scope
import scala.util.{Left, Right} // For pattern matching on the Either result

class Post @Inject()(cc: ControllerComponents, dbContext: DBContext) extends AbstractController(cc) with ServerUrl {

  private val Logger = play.api.Logger(this.getClass)
  private val termsDao = new org.multics.baueran.frep.backend.dao.TermsDao(dbContext)
  private val auditDao = new org.multics.baueran.frep.backend.dao.AuditDao(dbContext)

  def submitNewPassword() = Action { implicit request: Request[AnyContent] =>
    val errorMessage = s"Update of password failed. Please go back to main page ${serverUrl(request)} and try again, if you still want to change your password."
    val password = request.body.asFormUrlEncoded.get("pass1").head
    val pcrId = request.body.asFormUrlEncoded.get("pcrId").head
    val memberId = request.body.asFormUrlEncoded.get("memberId").head.toInt

    passwordDao.get(pcrId) match {
      case pcr :: Nil =>
        if ((new MyDate(pcr.date_)).age() > 5.0 || passwordDao.delete(pcrId) != 1) {
          Logger.error(s"Post: submitNewPassword: delete of old request failed for member ${memberId}.")
          BadRequest(views.html.defaultpages.badRequest("GET", request.uri, errorMessage))
        }
        else {
          if (memberDao.updatePassword(password, memberId) != 1) {
            Logger.error(s"Post: submitNewPassword: updating password failed for member ${memberId}.")
            BadRequest(views.html.defaultpages.badRequest("GET", request.uri, errorMessage))
          }
          else
            Redirect(serverUrl(request))
        }
      case _ =>
        Logger.error(s"Post: submitNewPassword: delete of old request aborted for member ${memberId}.")
        BadRequest(views.html.defaultpages.badRequest("GET", request.uri, errorMessage))
    }
  }

  def requestUsername() = Action { implicit request: Request[AnyContent] =>
    val inputEmail: String =
      request.body.asFormUrlEncoded.get("inputEmail").head
        .replaceAll("[ ;']", "")
        .toLowerCase

    // Delete old (-ish) entries from email history to clean up...
    val oldEmailHistory = emailHistoryDao.getAllOlderThan(25.0)
    Logger.debug(s"Deleted ${emailHistoryDao.deleteAll(oldEmailHistory.map(_.id))} old entries from email history table.")

    // We don't want OOREP to send more than 6 emails to the same address within 24 hours (to avoid abuse)
    val recentEmailsToMember = emailHistoryDao.getAllYoungerThan(24.0).filter(_.email == inputEmail)

    memberDao.getFromEmail(inputEmail) match {
      case member :: Nil if (recentEmailsToMember.size < 6) => {
        import backend.mail._

        // ID doesn't matter as it is inserted by the database
        val emailHistoryItem = EmailHistory(-1, (new MyDate()).toString(), member.email, "Username")
        emailHistoryDao.insert(emailHistoryItem)

        val f = Future {
          send `a` new Mail(
            from = ("info@" + serverDomain(request), "OOREP-Support"),
            to = member.email,
            subject = "Username",
            message = s"You (or someone else) has requested that your OOREP username be emailed\n" +
              s"to you. Your OOREP username is:\n\n" +
              s"  ${member.member_name}\n\n" +
              s"IMPORTANT: If you did not request your username to be emailed to you, you can\n" +
              s"ignore this email, but be aware that someone possibly tried to gain access\n" +
              "to your OOREP account!\n\n" +
              s"Thanks,\n" +
              s"OOREP-Team"
          )
        }

        f.onComplete {
          case Success(_) => Logger.debug(s"requestUsername() sent an email to ${member.email}")
          case Failure(e) => Logger.error(s"requestUsername() did NOT send an email: ${e.getMessage}")
        }
      }
      case _ =>
        Logger.warn(s"Post: requestUsername: failed for ${inputEmail}.")
    }

    Redirect(serverUrl(request))
  }

  /**
    * This method is called when a user has pressed the button for requesting an email
    * which contains the link for changing the password. The user will have entered
    * either username or email in order to be identified in the database at all, and to
    * retrieve the corresponding email address.
    *
    * @return It is important that this method always returns Ok-status, whether user
    *         exists or not.
    */

  def requestPasswordChange() = Action { implicit request: Request[AnyContent] =>
    def genRandomString(length: Int) = {
      val chars = ('A' to 'Z').toList ::: ('a' to 'z').toList ::: (0 to 9).toList.map(_.toString).map(_.head)
      scala.util.Random.shuffle(chars ::: chars).take(length).mkString
    }

    val inputUsernameOrEmail: String =
      request.body.asFormUrlEncoded.get("inputUsernameOrEmail").head
        .replaceAll("[ ;']", "")
        .toLowerCase

    val memberDatabaseResult = memberDao.getFromEmail(inputUsernameOrEmail) match {
      case member :: Nil => Some(member)
      case _ =>
        memberDao.getFromUsername(inputUsernameOrEmail) match {
          case member :: Nil => Some(member)
          case _ => None
        }
    }

    memberDatabaseResult match {
      case Some(member) =>

        // Delete old (-ish) entries from email history to clean up...
        val oldEmailHistory = emailHistoryDao.getAllOlderThan(25.0)
        val deletedEmails = emailHistoryDao.deleteAll(oldEmailHistory.map(_.id))
        Logger.debug(s"Deleted ${deletedEmails} old entries from email history table.")

        // We don't want OOREP to send more than 6 emails to the same address within 24 hours (to avoid abuse)
        val recentEmailsToMember = emailHistoryDao.getAllYoungerThan(24.0).filter(_.email == member.email)

        if (recentEmailsToMember.size < 6) {
          import backend.mail._

          val randomIdString = genRandomString(30)
          val requestDate = new MyDate()
          val emailLink = "https://" + serverDomain(request) + "/change_password?id=" + randomIdString

          dbContext.transaction {
            // A member may at most have one password change request in the database
            passwordDao.deleteForMemberId(member.member_id)

            // Create new password change request
            passwordDao.insert(PasswordChangeRequest(randomIdString, requestDate.toString(), member.member_id))
          }

          // ID doesn't matter as it is inserted by the database
          val emailHistoryItem = EmailHistory(-1, (new MyDate()).toString(), member.email, "Password")
          emailHistoryDao.insert(emailHistoryItem)

          val f = Future {
            send `a` new Mail(
              from = ("info@" + serverDomain(request), "OOREP-Support"),
              to = member.email,
              subject = "Password reset",
              message = s"You (or someone else) has requested that you reset your OOREP password.\n\n" +
                s"If you click on the link below, you will be directed to a web-page where you can reset\n" +
                s"your password:\n\n" +
                s"  ${emailLink}\n\n" +
                s"IMPORTANT: If you did not request a password change, you may want to ignore this request,\n" +
                s"but be aware that someone possibly tried to gain access to your OOREP account!\n\n" +
                s"Thanks,\n" +
                s"OOREP-Team"
            )
          }

          f.onComplete {
            case Success(_) => Logger.debug(s"requestPasswordChange() sent an email to ${member.email}")
            case Failure(e) => Logger.error(s"requestPasswordChange() did NOT send an email: ${e.getMessage}")
          }
        }
        else
          Logger.warn(s"Post: requestPasswordChange: failed for ${inputUsernameOrEmail}: already too many emails sent today.")
      case None =>
        Logger.warn(s"Post: requestPasswordChange: failed for ${inputUsernameOrEmail}.")
    }

    Redirect(serverUrl(request))
  }

  /**
    * @return Ok(case ID) of stored case as it is in the DB,
    *         or BadRequest(error string) if something went wrong.
    */

  def saveCaze() = Action { (request: Request[AnyContent]) =>
    getAuthenticatedUser(request) match {
      case Some(_) => {
        val requestData = request.body.asFormUrlEncoded.get
        (requestData("fileId"), requestData("case").toList) match {
          case (Seq(fileId), cazeJson :: Nil) => {
            Caze.decode(cazeJson.toString) match {
              case Some(caze) =>
                var newCaseId = caze.id

                if (!isUserAuthorized(request, caze.member_id)) {
                  val err = s"Post: saveCaze() failed: not authorised."
                  Logger.error(err)
                  Forbidden(err)
                } else if (newCaseId < 0) {
                  val systemSettingsDao = new SystemSettingsDao(dbContext)
                  val maxCases = systemSettingsDao.getEffectiveMaxCasesPerFile(caze.member_id)
                  val currentCases = fileDao.countCasesInFile(fileId.toInt)
                  if (currentCases >= maxCases) {
                    BadRequest(s"Max. number of cases reached (${maxCases}).")
                  } else cazeDao.insert(caze) match {
                    case Some(newCase) => {
                      newCaseId = newCase.id

                      if (fileDao.addCaseIdToFile(newCaseId, fileId.toInt))
                        Ok(newCase.asJson.toString())
                      else
                        BadRequest(s"Post: saveCaze() failed: failed to add case with new ID ${newCaseId} (old case id: ${caze.id}) to file with ID ${fileId}.")
                    }
                    case None =>
                      BadRequest(s"Post: saveCaze() failed: failed to create a new case with ID ${newCaseId} (old case id: ${caze.id}) for file with ID ${fileId}.")
                  }
                }
                else
                  BadRequest(s"Post: saveCaze() failed: failed to create a new case with ID ${newCaseId} (old case id: ${caze.id}) for file with ID ${fileId}.")
              case None =>
                BadRequest("Post: saveCaze() failed: decoding of caze failed. Json wrong? " + cazeJson)
            }
          }
          case _ =>
            BadRequest("Post: saveCaze() failed: no data received in request: " + requestData)
        }
      }
      case None =>
        Unauthorized("Post: saveCaze() failed: not authenticated.")
    }
  }

  def addCaseRubricsToCaze() = Action { (request: Request[AnyContent]) =>
    getAuthenticatedUser(request) match {
      case Some(_) => {
        val requestData = request.body.asFormUrlEncoded.get

        (requestData("memberID"), requestData("caseID"), requestData("caserubrics")) match {
          case (Seq(memberIdStr), Seq(cazeIDStr), Seq(caserubricsJson)) if (cazeIDStr.forall(_.isDigit) && (memberIdStr.forall(_.isDigit))) =>
            (memberIdStr.toInt, cazeIDStr.toInt, CazeRubric.decodeList(caserubricsJson)) match {
              case (memberId, caseID, Some(caseRubrics)) =>
                if (!isUserAuthorized(request, memberId)) {
                  val err = s"Post: addRubricsToCaze() failed: not authorised."
                  Logger.error(err)
                  Forbidden(err)
                } else {
                  val newlyAddedCaseRubricIds = cazeDao.addCaseRubrics(caseID, caseRubrics)
                  if (newlyAddedCaseRubricIds.length > 0) {
                    Logger.debug(s"Post: addCaseRubricsToCaze(): success")
                    Ok(newlyAddedCaseRubricIds.mkString(", "))
                  }
                  else {
                    val err = s"Post: addCaseRubricsToCaze() failed"
                    Logger.error(err)
                    BadRequest(err)
                  }
                }
              case _ =>
                val err = s"Post: addCaseRubricsToCaze() failed: type conversion error which should never have happened"
                Logger.error(err)
                BadRequest(err)
            }
          case _ => {
            val err = s"Post: addCaseRubricsToCaze() failed: no or the wrong form data received."
            Logger.error(err)
            BadRequest(err)
          }
        }
      }
      case None =>
        Unauthorized("Post: addCaseRubricsToCaze(): not authenticated.")
    }
  }

  def saveFile() = Action { (request: Request[AnyContent]) =>
    getAuthenticatedUser(request) match {
      case Some(_) => {
        FIle.decode(request.body.asText.get) match {
          case Some(file) =>
            if (!isUserAuthorized(request, file.member_id)) {
              val err = s"Post: saveFile() failed: not authorised."
              Logger.error( err)
              Forbidden(err)
            } else {
              val systemSettingsDao = new SystemSettingsDao(dbContext)
              val maxFiles = systemSettingsDao.getEffectiveMaxFilesForMember(file.member_id)
              val currentFiles = fileDao.countFilesForMember(file.member_id)
              if (currentFiles >= maxFiles)
                BadRequest(s"Max. number of files reached (${maxFiles}).")
              else if (fileDao.getAllFilesWithHeader(file.header).length == 0)
                Ok(fileDao.insert(file).toString())
              else
                Conflict("Error inserting file, file with that name/header probably already exists.")
            }
          case None =>
            BadRequest(s"Post: saveFile() failed for input: ${request.body.asText}.")
        }
      }
      case None =>
        Unauthorized("Post: saveFile(): not authenticated.")
    }
  }

  def acceptTerms() = Action { implicit request: Request[AnyContent] =>
    getAuthenticatedUser(request) match {
      case Some(member) =>
        val missing = termsDao.getMissingLatestTermsForMember(member.member_id)
        if (missing.nonEmpty) {
          memberDao.recordAllCurrentTermAcceptances(member.member_id, "self-accepted")
          auditDao.log(org.multics.baueran.frep.backend.dao.AuditLogEntry(Some(member.member_id), Some(member.member_name), "terms.accepted", Some("member"), Some(member.member_id.toString), Some(s"accepted=${missing.map(t => s"${t.docType}:${t.version}").mkString(",")}")) )
        }
        Redirect(serverUrl(request))
      case None => Unauthorized("Authentication required.")
    }
  }

  def declineTerms() = Action { implicit request: Request[AnyContent] =>
    getAuthenticatedUser(request) match {
      case Some(member) =>
        auditDao.log(org.multics.baueran.frep.backend.dao.AuditLogEntry(Some(member.member_id), Some(member.member_name), "terms.declined", Some("member"), Some(member.member_id.toString), None))
        Redirect(routes.Get.logout())
      case None => Redirect(serverUrl(request))
    }
  }

}
