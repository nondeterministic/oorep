package org.multics.baueran.frep.backend.controllers

import javax.inject._
import play.api.mvc._
import org.multics.baueran.frep.backend.dao.MemberDao
import org.multics.baueran.frep.backend.db.db.DBContext
import org.multics.baueran.frep.shared.Defs.CookieFields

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

  def users() = Action { implicit request: Request[AnyContent] =>
    adminOnly(request) {
      val members = memberDao.getAll()
      Ok(views.html.index_static_content(request, views.html.partial.admin_users.render(members), "OOREP - Admin - Users"))
    }
  }

}
