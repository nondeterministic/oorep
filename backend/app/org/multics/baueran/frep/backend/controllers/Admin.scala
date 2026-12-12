package org.multics.baueran.frep.backend.controllers

import javax.inject._
import play.api.mvc._
import org.multics.baueran.frep.backend.dao.{AuditDao, AuditLogEntry, MMDao, MemberDao, RepertoryDao, SystemSettingsDao, TermsDao}
import org.multics.baueran.frep.backend.db.db.DBContext
import org.multics.baueran.frep.shared.{MyDate, Member}
import org.multics.baueran.frep.shared.Defs.ResourceAccessLvl

@Singleton
class Admin @Inject()(cc: ControllerComponents, dbContext: DBContext) extends AbstractController(cc) with ServerUrl {

  private val Logger = play.api.Logger(this.getClass)
  private val memberDao = new MemberDao(dbContext)
  private val systemSettingsDao = new SystemSettingsDao(dbContext)
  private val termsDao = new TermsDao(dbContext)
  private val auditDao = new AuditDao(dbContext)
  private val mmDao = new MMDao(dbContext)
  private val repertoryDao = new RepertoryDao(dbContext)

  private def redirectIfTermsPending(member: org.multics.baueran.frep.shared.Member): Option[Result] =
    if (termsDao.getMissingLatestTermsForMember(member.member_id).nonEmpty) Some(Redirect(routes.Get.acceptTermsPage()))
    else None

  private def adminOnly(request: Request[AnyContent])(f: => Result): Result =
    getAuthenticatedUser(request) match {
      case Some(member) if member.isadmin.contains(true) => redirectIfTermsPending(member).getOrElse(f)
      case Some(_) => Forbidden("Admin access required.")
      case None => Unauthorized("Authentication required.")
    }

  private def adminOnlyMember(request: Request[AnyContent])(f: org.multics.baueran.frep.shared.Member => Result): Result =
    getAuthenticatedUser(request) match {
      case Some(member) if member.isadmin.contains(true) => redirectIfTermsPending(member).getOrElse(f(member))
      case Some(_) => Forbidden("Admin access required.")
      case None => Unauthorized("Authentication required.")
    }

  private def adminMember(request: Request[AnyContent])(f: org.multics.baueran.frep.shared.Member => Result): Result =
    getAuthenticatedUser(request) match {
      case Some(member) if member.isadmin.contains(true) => redirectIfTermsPending(member).getOrElse(f(member))
      case Some(_) => Forbidden("Admin access required.")
      case None => Unauthorized("Authentication required.")
    }

  private def audit(actor: org.multics.baueran.frep.shared.Member, action: String, targetType: Option[String] = None, targetId: Option[String] = None, details: Option[String] = None): Unit =
    auditDao.log(AuditLogEntry(Some(actor.member_id), Some(actor.member_name), action, targetType, targetId, details))

  private def userDetailRedirect(id: Int) = Redirect(routes.Admin.user(id))

  private def formParam(request: Request[AnyContent], name: String): Option[String] =
    request.body.asFormUrlEncoded.flatMap(_.get(name).flatMap(_.headOption))

  def users() = Action { implicit request: Request[AnyContent] =>
    adminOnly(request) {
      val members = memberDao.getAll()
      val missingTerms = termsDao.memberIdsMissingLatestTerms()
      Ok(views.html.index_static_content(request, views.html.partial.admin_users.render(members, missingTerms, request), "OOREP - Admin - Users"))
    }
  }

  def user(id: Int) = Action { implicit request: Request[AnyContent] =>
    adminMember(request) { currentAdmin =>
      memberDao.get(id) match {
        case Some(member) =>
          val memberActivity = memberDao.getMemberActivity(id)
          val contentCounts = memberDao.getMemberContentCounts(id)
          val (maxFilesOverride, maxCasesOverride) = systemSettingsDao.getMemberOverrides(id)
          val settings = systemSettingsDao.getSystemSettings()
          val acceptances = termsDao.getAcceptancesForMember(id)
          val missingLatestTerms = termsDao.getMissingLatestTermsForMember(id).nonEmpty
          val canDelete = currentAdmin.member_id != member.member_id && !member.isadmin.contains(true) && !member.access.contains("Private")
          Ok(views.html.index_static_content(request, views.html.partial.admin_user.render(member, memberActivity, contentCounts, maxFilesOverride, maxCasesOverride, settings, acceptances, missingLatestTerms, canDelete, request), s"OOREP - Admin - User ${member.member_id}"))
        case None =>
          NotFound(s"User $id not found.")
      }
    }
  }

  def banUser(id: Int) = Action { implicit request: Request[AnyContent] =>
    adminMember(request) { currentAdmin =>
      if (currentAdmin.member_id == id)
        BadRequest("You cannot ban yourself.")
      else {
        memberDao.setBannedSince(id, new MyDate().toString())
        audit(currentAdmin, "user.banned", Some("member"), Some(id.toString))
        userDetailRedirect(id)
      }
    }
  }

  def unbanUser(id: Int) = Action { implicit request: Request[AnyContent] =>
    adminOnlyMember(request) { currentAdmin =>
      memberDao.clearBannedSince(id)
      audit(currentAdmin, "user.unbanned", Some("member"), Some(id.toString))
      userDetailRedirect(id)
    }
  }

  def setAccountStatus(id: Int) = Action { implicit request: Request[AnyContent] =>
    adminMember(request) { currentAdmin =>
      formParam(request, "status").map(_.trim.toLowerCase) match {
        case Some("active") =>
          memberDao.clearBannedSince(id)
          if (memberDao.isMembershipExpired(id))
            memberDao.setMemberUntil(id, java.time.LocalDate.parse("2099-12-31"))
          audit(currentAdmin, "user.status_changed", Some("member"), Some(id.toString), Some("status=active"))
          userDetailRedirect(id)
        case Some("banned") =>
          if (currentAdmin.member_id == id) BadRequest("You cannot ban yourself.")
          else {
            memberDao.setBannedSince(id, new MyDate().toString())
            audit(currentAdmin, "user.status_changed", Some("member"), Some(id.toString), Some("status=banned"))
            userDetailRedirect(id)
          }
        case Some("expired") =>
          if (currentAdmin.member_id == id) BadRequest("You cannot expire your own account.")
          else {
            memberDao.clearBannedSince(id)
            memberDao.setMemberUntil(id, java.time.LocalDate.now().minusDays(1))
            audit(currentAdmin, "user.status_changed", Some("member"), Some(id.toString), Some("status=expired"))
            userDetailRedirect(id)
          }
        case Some("unverified") =>
          if (currentAdmin.member_id == id) BadRequest("You cannot change your own account to unverified.")
          else {
            memberDao.setBannedSince(id, "UNVERIFIED")
            audit(currentAdmin, "user.status_changed", Some("member"), Some(id.toString), Some("status=unverified"))
            userDetailRedirect(id)
          }
        case _ => BadRequest("Invalid status.")
      }
    }
  }

  def setAdminFlag(id: Int) = Action { implicit request: Request[AnyContent] =>
    adminMember(request) { currentAdmin =>
      val enabled = formParam(request, "enabled").contains("true")
      if (currentAdmin.member_id == id && !enabled)
        Forbidden("You cannot remove your own admin access.")
      else {
        memberDao.setAdmin(id, enabled)
        audit(currentAdmin, "user.admin_flag_changed", Some("member"), Some(id.toString), Some(s"enabled=$enabled"))
        userDetailRedirect(id)
      }
    }
  }

  def setAccess(id: Int) = Action { implicit request: Request[AnyContent] =>
    adminOnlyMember(request) { currentAdmin =>
      val access = formParam(request, "access").map(_.trim).filter(_.nonEmpty)
      val allowed = ResourceAccessLvl.values.map(_.toString)
      access match {
        case Some(a) if allowed.contains(a) =>
          memberDao.setAccess(id, Some(a))
          audit(currentAdmin, "user.access_changed", Some("member"), Some(id.toString), Some(s"access=$a"))
          userDetailRedirect(id)
        case Some(_) =>
          BadRequest("Invalid access value.")
        case None =>
          memberDao.setAccess(id, None)
          audit(currentAdmin, "user.access_changed", Some("member"), Some(id.toString), Some("access="))
          userDetailRedirect(id)
      }
    }
  }

  def setMemberUntil(id: Int) = Action { implicit request: Request[AnyContent] =>
    adminOnlyMember(request) { currentAdmin =>
      formParam(request, "member_until").map(_.trim).filter(_.nonEmpty) match {
        case Some(dateStr) =>
          try {
            val date = java.time.LocalDate.parse(dateStr)
            memberDao.setMemberUntil(id, date)
            audit(currentAdmin, "user.member_until_changed", Some("member"), Some(id.toString), Some(s"member_until=$dateStr"))
            userDetailRedirect(id)
          } catch {
            case _: Throwable => BadRequest("Invalid date. Expected yyyy-MM-dd.")
          }
        case None =>
          BadRequest("member_until is required.")
      }
    }
  }

  def settings() = Action { implicit request: Request[AnyContent] =>
    adminOnly(request) {
      val s = systemSettingsDao.getSystemSettings()
      Ok(views.html.index_static_content(request, views.html.partial.admin_settings.render(s, request), "OOREP - Admin - Settings"))
    }
  }

  def terms() = Action { implicit request: Request[AnyContent] =>
    adminOnly(request) {
      val terms = termsDao.listTerms()
      Ok(views.html.index_static_content(request, views.html.partial.admin_terms.render(terms, request), "OOREP - Admin - Terms"))
    }
  }

  def auditLog(page: Int = 1) = Action { implicit request: Request[AnyContent] =>
    adminOnly(request) {
      val pageSize = 50
      val (items, total) = auditDao.list(page, pageSize)
      Ok(views.html.index_static_content(request, views.html.partial.admin_audit.render(items, page, pageSize, total, request), "OOREP - Admin - Audit log"))
    }
  }

  def createTerm() = Action { implicit request: Request[AnyContent] =>
    adminOnlyMember(request) { currentAdmin =>
      def p(name: String) = formParam(request, name).map(_.trim).getOrElse("")
      def opt(name: String) = formParam(request, name).map(_.trim).filter(_.nonEmpty)
      val docType = p("doc_type")
      val version = p("version")
      val title = p("title")
      val contentText = p("content_text")
      val publishedAt = p("published_at")
      val contentUrl = opt("content_url")
      if (List(docType, version, title, contentText, publishedAt).exists(_.isEmpty))
        BadRequest("Missing required fields.")
      else {
        try {
          termsDao.createTerm(docType, version, title, contentText, contentUrl, publishedAt)
          audit(currentAdmin, "terms.created", Some("terms_version"), None, Some(s"type=$docType version=$version"))
          Redirect(routes.Admin.terms())
        } catch {
          case e: Throwable =>
            BadRequest(s"Could not create term: ${e.getMessage}")
        }
      }
    }
  }

  def deleteTerm(id: Long) = Action { implicit request: Request[AnyContent] =>
    adminOnlyMember(request) { currentAdmin =>
      val confirm = formParam(request, "confirm").contains("1")
      try {
        val deleted = if (confirm) termsDao.deleteTermWithAcceptances(id) else termsDao.deleteTerm(id)
        if (deleted == 0L) NotFound("Term not found.")
        else {
          audit(currentAdmin, "terms.deleted", Some("terms_version"), Some(id.toString), if (confirm) Some("with_acceptances=true") else None)
          Redirect(routes.Admin.terms())
        }
      } catch {
        case _: Throwable =>
          Redirect(routes.Admin.terms().url + "?delete_error=linked")
      }
    }
  }

  def updateSettings() = Action { implicit request: Request[AnyContent] =>
    adminOnlyMember(request) { currentAdmin =>
      def pInt(name: String) = formParam(request, name).map(_.trim).filter(_.nonEmpty).flatMap(v => scala.util.Try(v.toInt).toOption)
      val maxFiles = pInt("max_files_per_user")
      val maxCases = pInt("max_cases_per_file")
      val bannerText = formParam(request, "banner_text").map(_.trim).filter(_.nonEmpty)
      (maxFiles, maxCases) match {
        case (Some(f), Some(c)) if f > 0 && c > 0 =>
          systemSettingsDao.updateSystemSettings(f, c, bannerText)
          audit(currentAdmin, "settings.updated", Some("system_settings"), Some("default"), Some(s"max_files=$f max_cases_per_file=$c banner=${if (bannerText.isDefined) "set" else "cleared"}"))
          Redirect(routes.Admin.settings())
        case _ =>
          BadRequest("Invalid settings values (must be positive integers).")
      }
    }
  }

  def setUserQuota(id: Int) = Action { implicit request: Request[AnyContent] =>
    adminOnlyMember(request) { currentAdmin =>
      def raw(name: String) = formParam(request, name).map(_.trim).getOrElse("")
      def parsed(name: String): Either[String, Option[Int]] = {
        val v = raw(name)
        if (v.isEmpty) Right(None)
        else scala.util.Try(v.toInt).toEither.left.map(_ => "invalid").flatMap(i => if (i > 0) Right(Some(i)) else Left("invalid"))
      }
      (parsed("max_files_override"), parsed("max_cases_per_file_override")) match {
        case (Right(files), Right(cases)) =>
          systemSettingsDao.setMemberOverrides(id, files, cases)
          audit(currentAdmin, "user.quota_changed", Some("member"), Some(id.toString), Some(s"max_files_override=${files.getOrElse("")} max_cases_per_file_override=${cases.getOrElse("")}"))
          userDetailRedirect(id)
        case _ =>
          BadRequest("Invalid quota values (must be positive integers or empty).")
      }
    }
  }

  def updateField(id: Int) = Action { implicit request: Request[AnyContent] =>
    adminOnlyMember(request) { currentAdmin =>
      (formParam(request, "field"), formParam(request, "value")) match {
        case (Some(field), Some(value)) =>
          val trimmed = value.trim
          val optionalFields = Set("title", "mobile", "company", "profession", "student_until")
          val requiredFields = Set("realname", "member_name", "email", "country")
          if (optionalFields.contains(field)) {
            if (trimmed.isEmpty) memberDao.clearMemberStringField(id, field)
            else memberDao.updateMemberStringField(id, field, trimmed)
            audit(currentAdmin, "user.field_changed", Some("member"), Some(id.toString), Some(s"field=$field"))
            userDetailRedirect(id)
          } else if (requiredFields.contains(field)) {
            if (trimmed.isEmpty) BadRequest(s"$field cannot be empty.")
            else {
              memberDao.updateMemberStringField(id, field, trimmed)
              audit(currentAdmin, "user.field_changed", Some("member"), Some(id.toString), Some(s"field=$field"))
              userDetailRedirect(id)
            }
          } else BadRequest("Unknown or unsupported field.")
        case _ =>
          BadRequest("Missing field or value.")
      }
    }
  }

  def createUser() = Action { implicit request: Request[AnyContent] =>
    adminOnlyMember(request) { currentAdmin =>
      def p(name: String) = formParam(request, name).map(_.trim).getOrElse("")
      def opt(name: String) = formParam(request, name).map(_.trim).filter(_.nonEmpty)

      val memberName = p("member_name")
      val realName = p("realname")
      val email = p("email")
      val country = p("country")
      val password = p("password")
      val passwordConfirm = p("password_confirm")

      if (List(memberName, realName, email, country, password).exists(_.isEmpty))
        BadRequest("Missing required fields.")
      else if (password.length < 10)
        Redirect(routes.Admin.users().url + "?pw_error=short")
      else if (password != passwordConfirm)
        BadRequest("Passwords do not match.")
      else {
        val id = memberDao.nextMemberId()
        val member = Member(
          member_id = id,
          member_name = memberName,
          realname = realName,
          email = email,
          mobile = opt("mobile"),
          country = country,
          numberoflogins = 0,
          company = opt("company"),
          title = opt("title"),
          student_until = opt("student_until"),
          profession = opt("profession"),
          access = opt("access").filter(a => ResourceAccessLvl.values.map(_.toString).contains(a)),
          lastseen = None,
          isadmin = Some(false),
          bannedsince = None
        )
        memberDao.createMember(member)
        memberDao.updatePassword(password, id)

        val memberSince = opt("member_since").flatMap(s => try Some(java.time.LocalDate.parse(s)) catch { case _: Throwable => None }).getOrElse(java.time.LocalDate.now())
        val memberUntil = opt("member_until").flatMap(s => try Some(java.time.LocalDate.parse(s)) catch { case _: Throwable => None }).getOrElse(java.time.LocalDate.parse("2099-12-31"))
        val accountType = opt("account_type").getOrElse("standard")
        memberDao.insertActivity(id, memberSince, memberUntil, accountType)
        memberDao.recordAllCurrentTermAcceptances(id)
        audit(currentAdmin, "user.created", Some("member"), Some(id.toString), Some(s"member_name=$memberName"))

        Redirect(routes.Admin.user(id))
      }
    }
  }

  def changePassword(id: Int) = Action { implicit request: Request[AnyContent] =>
    adminOnlyMember(request) { currentAdmin =>
      (formParam(request, "password"), formParam(request, "password_confirm")) match {
        case (Some(pw), Some(pw2)) if pw.length < 10 =>
          Redirect(routes.Admin.user(id).url + "?pw_error=short")
        case (Some(pw), Some(pw2)) if pw == pw2 =>
          memberDao.updatePassword(pw, id)
          audit(currentAdmin, "user.password_changed", Some("member"), Some(id.toString))
          userDetailRedirect(id)
        case (Some(pw), Some(pw2)) if pw != pw2 =>
          BadRequest("Passwords do not match.")
        case _ =>
          BadRequest("Password is required.")
      }
    }
  }

  def deleteUser(id: Int) = Action { implicit request: Request[AnyContent] =>
    adminMember(request) { currentAdmin =>
      memberDao.get(id) match {
        case None => NotFound(s"User $id not found.")
        case Some(target) =>
          val confirm = formParam(request, "confirm").getOrElse("")
          if (currentAdmin.member_id == id)
            BadRequest("You cannot delete your own account.")
          else if (target.isadmin.contains(true))
            BadRequest("Admin accounts cannot be deleted.")
          else if (target.access.contains("Private"))
            BadRequest("Private access accounts cannot be deleted.")
          else if (confirm != target.member_name)
            BadRequest("Confirmation did not match username.")
          else {
            memberDao.hardDeleteMember(id)
            audit(currentAdmin, "user.deleted", Some("member"), Some(id.toString), Some(s"member_name=${target.member_name}"))
            Redirect(routes.Admin.users())
          }
      }
    }
  }

  def editMMSection(id: Int) = Action { implicit request: Request[AnyContent] =>
    adminOnly(request) {
      mmDao.getSectionContext(id) match {
        case Some((section, chapter, info, remedy)) =>
          Ok(views.html.index_static_content(request, views.html.partial.admin_mm_section.render(section, chapter, info, remedy, request.flash.get("saved").contains("1"), request), s"OOREP - Admin - MM section ${id}"))
        case None =>
          NotFound(s"MM section $id not found.")
      }
    }
  }

  def updateMMSection(id: Int) = Action { implicit request: Request[AnyContent] =>
    adminOnlyMember(request) { currentAdmin =>
      val heading = formParam(request, "heading").map(_.trim.replaceAll("\\s+", " ")).filter(_.nonEmpty)
      val content = formParam(request, "content").map(_.trim).filter(_.nonEmpty)
      mmDao.updateSection(id, heading, content)
      audit(currentAdmin, "mm.section_updated", Some("mm_section"), Some(id.toString))
      Redirect(routes.Admin.editMMSection(id)).flashing("saved" -> "1")
    }
  }

  private def normalizeOneLine(s: String): String = s.trim.replaceAll("\\s+", " ")

  private def normalizeRemedyToken(s: String): String =
    s.trim.toLowerCase.replace(".", "").replace(" ", "")

  private def canonicalRemediesText(weighted: List[org.multics.baueran.frep.shared.WeightedRemedy]): String =
    weighted.sortBy(w => (-w.weight, w.remedy.nameAbbrev.toLowerCase, w.remedy.id))
      .map(w => s"${w.remedy.nameAbbrev} (${w.weight})")
      .mkString(", ")

  private def parseRubricRemedies(input: String, allRemedies: List[org.multics.baueran.frep.shared.Remedy]): Either[String, List[(Int, Int)]] = {
    import scala.util.boundary, boundary.break

    val trimmed = input.trim
    if (trimmed.isEmpty) Right(Nil)
    else {
      val tokens = trimmed.split(",", -1).toList.map(_.trim)
      if (tokens.exists(_.isEmpty)) Left("Invalid remedies format: empty entry (check commas/spaces).")
      else {
        val byNorm = allRemedies.groupBy(r => normalizeRemedyToken(r.nameAbbrev))
        val seen = scala.collection.mutable.LinkedHashSet[Int]()
        val parsed = scala.collection.mutable.ListBuffer[(Int, Int)]()
        val entryPattern = """^\s*(.*?)\s*\(\s*([+-]?\d+)\s*\)\s*$""".r

        boundary[Either[String, List[(Int, Int)]]] {
          for (token <- tokens) {
            token match {
              case entryPattern(nameRaw, weightRaw) =>
                val name = nameRaw.trim
                if (name.isEmpty) break(Left(s"Invalid remedy entry '$token': remedy name is missing."))
                val weight =
                  try weightRaw.toInt
                  catch { case _: NumberFormatException => break(Left(s"Invalid remedy entry '$token': weight must be an integer.")) }
                if (weight < 1) break(Left(s"Invalid remedy entry '$token': weight must be >= 1."))
                val norm = normalizeRemedyToken(name)
                if (norm.isEmpty) break(Left(s"Invalid remedy entry '$token': remedy name is missing."))
                byNorm.get(norm) match {
                  case None =>
                    break(Left(s"Unknown remedy abbrev '$name' in entry '$token'."))
                  case Some(matches) if matches.size > 1 =>
                    break(Left(s"Ambiguous remedy abbrev '$name' in entry '$token'."))
                  case Some(remedy :: Nil) =>
                    if (!seen.add(remedy.id)) break(Left(s"Duplicate remedy '${remedy.nameAbbrev}' (entered as '$name')."))
                    parsed += ((remedy.id, weight))
                  case Some(_) =>
                    break(Left(s"Unknown remedy abbrev '$name' in entry '$token'."))
                }
              case _ =>
                break(Left(s"Invalid remedy entry '$token'. Expected format like 'Sulph. (3)'."))
            }
          }
          Right(parsed.toList)
        }
      }
    }
  }

  private def renderRubricEditPage(request: Request[AnyContent],
                                   rubric: org.multics.baueran.frep.shared.Rubric,
                                   chapter: Option[org.multics.baueran.frep.shared.Chapter],
                                   pathValue: String,
                                   fullPathValue: String,
                                   texttValue: String,
                                   remediesValue: String,
                                   errorMessage: Option[String] = None,
                                   confirmEmptyRemedies: Boolean = false,
                                   saved: Boolean = false): Result = {
    val allRemedies = repertoryDao.getAllRemedies()
    Ok(views.html.index_static_content(request, views.html.partial.admin_rubric.render(rubric, chapter, allRemedies, pathValue, fullPathValue, texttValue, remediesValue, errorMessage, confirmEmptyRemedies, saved, request), s"OOREP - Admin - Rubric ${rubric.abbrev}/${rubric.id}"))
  }

  def editRubric(abbrev: String, id: Int) = Action { implicit request: Request[AnyContent] =>
    adminOnly(request) {
      repertoryDao.getRubricContext(abbrev, id) match {
        case Some((rubric, chapter)) =>
          val remedies = repertoryDao.getRubricWeightedRemedies(rubric.abbrev, rubric.id)
          renderRubricEditPage(request, rubric, chapter,
            rubric.path.getOrElse(""), rubric.fullPath, rubric.textt.getOrElse(""),
            canonicalRemediesText(remedies), saved = request.flash.get("saved").contains("1"))
        case None =>
          NotFound(s"Rubric $abbrev/$id not found.")
      }
    }
  }

  def updateRubric(abbrev: String, id: Int) = Action { implicit request: Request[AnyContent] =>
    adminOnlyMember(request) { currentAdmin =>
      repertoryDao.getRubricContext(abbrev, id) match {
        case None => NotFound(s"Rubric $abbrev/$id not found.")
        case Some((rubric, chapter)) =>
          val path = normalizeOneLine(formParam(request, "path").getOrElse(""))
          val fullPath = rubric.fullPath
          val textt = Option(normalizeOneLine(formParam(request, "textt").getOrElse(""))).filter(_.nonEmpty)
          val remediesText = formParam(request, "remedies").getOrElse("")
          val confirmEmpty = formParam(request, "confirm_empty_remedies").contains("1")

          if (path.isEmpty) {
            renderRubricEditPage(request, rubric, chapter, path, fullPath, textt.getOrElse(""), remediesText,
              errorMessage = Some("Path is required."))
          } else {
            val allRemedies = repertoryDao.getAllRemedies()
            parseRubricRemedies(remediesText, allRemedies) match {
              case Left(err) =>
                renderRubricEditPage(request, rubric, chapter, path, fullPath, textt.getOrElse(""), remediesText,
                  errorMessage = Some(err))
              case Right(parsed) if parsed.isEmpty && !confirmEmpty =>
                renderRubricEditPage(request, rubric, chapter, path, fullPath, textt.getOrElse(""), remediesText,
                  errorMessage = Some("Remedies list is empty. Confirm the warning to save an empty remedies list."),
                  confirmEmptyRemedies = true)
              case Right(parsed) =>
                repertoryDao.updateRubricAndRemedies(rubric.abbrev, rubric.id, rubric.chapterId, Some(path), textt, parsed)
                audit(currentAdmin, "rubric.updated", Some("rubric"), Some(s"${rubric.abbrev}:${rubric.id}"), Some(s"remedies=${parsed.size}"))
                Redirect(routes.Admin.editRubric(abbrev, id)).flashing("saved" -> "1")
            }
          }
      }
    }
  }

}
