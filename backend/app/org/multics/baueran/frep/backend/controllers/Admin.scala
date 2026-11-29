package org.multics.baueran.frep.backend.controllers

import javax.inject._
import play.api.mvc._
import org.multics.baueran.frep.backend.dao.MemberDao
import org.multics.baueran.frep.backend.db.db.DBContext
import org.multics.baueran.frep.shared.MyDate
import org.multics.baueran.frep.shared.Defs.ResourceAccessLvl

@Singleton
class Admin @Inject()(cc: ControllerComponents, dbContext: DBContext) extends AbstractController(cc) with ServerUrl {

  private val Logger = play.api.Logger(this.getClass)
  private val memberDao = new MemberDao(dbContext)

  private def adminOnly(request: Request[AnyContent])(f: => Result): Result =
    getAuthenticatedUser(request) match {
      case Some(member) if member.isadmin.contains(true) => f
      case Some(_) => Forbidden("Admin access required.")
      case None => Unauthorized("Authentication required.")
    }

  private def adminMember(request: Request[AnyContent])(f: org.multics.baueran.frep.shared.Member => Result): Result =
    getAuthenticatedUser(request) match {
      case Some(member) if member.isadmin.contains(true) => f(member)
      case Some(_) => Forbidden("Admin access required.")
      case None => Unauthorized("Authentication required.")
    }

  private def userDetailRedirect(id: Int) = Redirect(routes.Admin.user(id))

  private def formParam(request: Request[AnyContent], name: String): Option[String] =
    request.body.asFormUrlEncoded.flatMap(_.get(name).flatMap(_.headOption))

  def users() = Action { implicit request: Request[AnyContent] =>
    adminOnly(request) {
      val members = memberDao.getAll()
      Ok(views.html.index_static_content(request, views.html.partial.admin_users.render(members), "OOREP - Admin - Users"))
    }
  }

  def user(id: Int) = Action { implicit request: Request[AnyContent] =>
    adminOnly(request) {
      memberDao.get(id) match {
        case Some(member) =>
          val memberActivity = memberDao.getMemberActivity(id)
          Ok(views.html.index_static_content(request, views.html.partial.admin_user.render(member, memberActivity, request), s"OOREP - Admin - User ${member.member_id}"))
        case None =>
          NotFound(s"User $id not found.")
      }
    }
  }

  def banUser(id: Int) = Action { implicit request: Request[AnyContent] =>
    adminOnly(request) {
      memberDao.setBannedSince(id, new MyDate().toString())
      userDetailRedirect(id)
    }
  }

  def unbanUser(id: Int) = Action { implicit request: Request[AnyContent] =>
    adminOnly(request) {
      memberDao.clearBannedSince(id)
      userDetailRedirect(id)
    }
  }

  def setAdminFlag(id: Int) = Action { implicit request: Request[AnyContent] =>
    adminMember(request) { currentAdmin =>
      val enabled = formParam(request, "enabled").contains("true")
      if (currentAdmin.member_id == id && !enabled)
        Forbidden("You cannot remove your own admin access.")
      else {
        memberDao.setAdmin(id, enabled)
        userDetailRedirect(id)
      }
    }
  }

  def setAccess(id: Int) = Action { implicit request: Request[AnyContent] =>
    adminOnly(request) {
      val access = formParam(request, "access").map(_.trim).filter(_.nonEmpty)
      val allowed = ResourceAccessLvl.values.map(_.toString)
      access match {
        case Some(a) if allowed.contains(a) =>
          memberDao.setAccess(id, Some(a))
          userDetailRedirect(id)
        case Some(_) =>
          BadRequest("Invalid access value.")
        case None =>
          memberDao.setAccess(id, None)
          userDetailRedirect(id)
      }
    }
  }

  def setMemberUntil(id: Int) = Action { implicit request: Request[AnyContent] =>
    adminOnly(request) {
      formParam(request, "member_until").map(_.trim).filter(_.nonEmpty) match {
        case Some(dateStr) =>
          try {
            val date = java.time.LocalDate.parse(dateStr)
            memberDao.setMemberUntil(id, date)
            userDetailRedirect(id)
          } catch {
            case _: Throwable => BadRequest("Invalid date. Expected yyyy-MM-dd.")
          }
        case None =>
          BadRequest("member_until is required.")
      }
    }
  }

  def updateField(id: Int) = Action { implicit request: Request[AnyContent] =>
    adminOnly(request) {
      (formParam(request, "field"), formParam(request, "value")) match {
        case (Some(field), Some(value)) =>
          val trimmed = value.trim
          val optionalFields = Set("title", "mobile", "company", "profession", "student_until")
          val requiredFields = Set("realname", "member_name", "email", "country")
          if (optionalFields.contains(field)) {
            if (trimmed.isEmpty) memberDao.clearMemberStringField(id, field)
            else memberDao.updateMemberStringField(id, field, trimmed)
            userDetailRedirect(id)
          } else if (requiredFields.contains(field)) {
            if (trimmed.isEmpty) BadRequest(s"$field cannot be empty.")
            else {
              memberDao.updateMemberStringField(id, field, trimmed)
              userDetailRedirect(id)
            }
          } else BadRequest("Unknown or unsupported field.")
        case _ =>
          BadRequest("Missing field or value.")
      }
    }
  }

}
