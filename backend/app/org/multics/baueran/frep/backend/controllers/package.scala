package org.multics.baueran.frep.backend

import play.api.mvc._
import org.multics.baueran.frep.backend.dao.{CazeDao, EmailHistoryDao, FileDao, MMDao, MemberDao, PasswordChangeRequestDao, RepertoryDao, SystemSettingsDao}
import org.multics.baueran.frep.shared.Defs.{CookieFields, HeaderFields}
import org.multics.baueran.frep.shared.Member
import scala.compiletime.uninitialized

package object controllers {

  var memberDao: MemberDao = uninitialized
  var cazeDao: CazeDao = uninitialized
  var fileDao: FileDao = uninitialized
  var passwordDao: PasswordChangeRequestDao = uninitialized
  var emailHistoryDao: EmailHistoryDao = uninitialized
  var repertoryDao: RepertoryDao = uninitialized
  var mmDao: MMDao = uninitialized
  var systemSettingsDao: SystemSettingsDao = uninitialized

  def getSystemBannerText(): Option[String] =
    try systemSettingsDao.getSystemSettings().bannerText
    catch { case _: Throwable => None }

  private val Logger = play.api.Logger(this.getClass)

  def getFromRequestCookie(request: Request[AnyContent], name: String): Option[String] = {
    request.cookies.get(name) match {
      case Some(cookie) => Some(cookie.value)
      case None => None
    }
  }

  /**
    * Check if user has received a cookie after authentication (but do not check authorization here! This is not
    * a login method or the like!  Look inside Post.scala for how login is done, AFTER which a cookie is stored.)
    *
    * This cookie needs to contain a matching member ID and salt (and lately also cookie creation date!), so
    * that a user cannot access protected parts of the site.
    *
    * @param request
    * @return true, if the user who triggered the call of this function has a cookie with the corresponding salt value
    *         as in the DB.  This indicates that the user has prior logged in to the system.
    */

  def getAuthenticatedUser(request: Request[AnyContent]): Option[Member] = {
    request.headers.get("X-Remote-User") match {
      case Some(uidStr) if (uidStr.length > 0 && uidStr.forall(_.isDigit)) =>
        Logger.debug(s"getAuthenticatedUser: SUCCESS: uid: ${uidStr}.")
        memberDao.get(uidStr.toInt) match {
          case Some(member) if member.bannedsince.isDefined =>
            Logger.warn(s"getAuthenticatedUser: BLOCKED banned user uid=${uidStr}.")
            None
          case Some(member) if memberDao.isMembershipExpired(member.member_id) =>
            Logger.warn(s"getAuthenticatedUser: BLOCKED expired membership uid=${uidStr}.")
            None
          case other => other
        }
      case Some(uidStr) if (uidStr.length == 0) =>
        Logger.debug(s"getAuthenticatedUser: DEBUG: uid: ${uidStr}.")
        None
      case _ =>
        Logger.error(s"getAuthenticatedUser: FAILED: uid: ${request.headers.get("X-Remote-User")}.")
        None
    }
  }

  /**
    * Check if user is authorized to access a resource for a member with ID
    * tries_to_access_data_of_member_id.  Under normal circumstances those IDs should be
    * the same, or we'll assume something fishy is going on (and return false here).
    *
    * @param request
    * @param tries_to_access_data_of_member_id
    * @return true, if user is authorised; false otherwise.
    */

  def isUserAuthorized(request: Request[AnyContent], tries_to_access_data_of_member_id: Int) = {
    getAuthenticatedUser(request) match {
      case Some(member) => member.member_id == tries_to_access_data_of_member_id
      case None => false
    }
  }

}
