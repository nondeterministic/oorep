package org.multics.baueran.frep.backend.dao

import io.getquill._
import org.multics.baueran.frep.backend.db

case class SystemSettings(maxFilesPerUser: Int, maxCasesPerFile: Int, bannerText: Option[String] = None)

private case class SystemSettingsRow(id: Boolean, max_files_per_user: Int, max_cases_per_file: Int, banner_text: Option[String])
private case class MemberQuotaRow(member_id: Int, max_files_override: Option[Int], max_cases_per_file_override: Option[Int])

class SystemSettingsDao(dbContext: db.db.DBContext) {

  import dbContext._

  private val tableSystemSettings = quote { querySchema[SystemSettingsRow]("meta.system_settings") }
  private val tableMemberQuota = quote { querySchema[MemberQuotaRow]("member") }

  def getSystemSettings(): SystemSettings = {
    run(quote { tableSystemSettings.filter(_.id == true) }).headOption
      .map(r => SystemSettings(r.max_files_per_user, r.max_cases_per_file, r.banner_text.map(_.trim).filter(_.nonEmpty)))
      .getOrElse(SystemSettings(20, 20, None))
  }

  def updateSystemSettings(maxFilesPerUser: Int, maxCasesPerFile: Int, bannerText: Option[String]): Long = {
    val q = quote {
      sql"""INSERT INTO meta.system_settings (id, max_files_per_user, max_cases_per_file, banner_text, updated_at)
            VALUES (true, ${lift(maxFilesPerUser)}, ${lift(maxCasesPerFile)}, ${lift(bannerText)}, now())
            ON CONFLICT (id) DO UPDATE SET
              max_files_per_user = EXCLUDED.max_files_per_user,
              max_cases_per_file = EXCLUDED.max_cases_per_file,
              banner_text = EXCLUDED.banner_text,
              updated_at = now()""".as[Insert[Long]]
    }
    run(q)
  }

  def getEffectiveMaxFilesForMember(memberId: Int): Int = {
    val overrideOpt = run(quote {
      tableMemberQuota.filter(_.member_id == lift(memberId)).map(_.max_files_override)
    }).headOption.flatten
    overrideOpt.getOrElse(getSystemSettings().maxFilesPerUser)
  }

  def getEffectiveMaxCasesPerFile(memberId: Int): Int = {
    val overrideOpt = run(quote {
      tableMemberQuota.filter(_.member_id == lift(memberId)).map(_.max_cases_per_file_override)
    }).headOption.flatten
    overrideOpt.getOrElse(getSystemSettings().maxCasesPerFile)
  }

  def setMemberOverrides(memberId: Int, maxFilesOverride: Option[Int], maxCasesPerFileOverride: Option[Int]): Long = {
    run(quote {
      tableMemberQuota
        .filter(_.member_id == lift(memberId))
        .update(_.max_files_override -> lift(maxFilesOverride), _.max_cases_per_file_override -> lift(maxCasesPerFileOverride))
    })
  }

  def getMemberOverrides(memberId: Int): (Option[Int], Option[Int]) = {
    run(quote { tableMemberQuota.filter(_.member_id == lift(memberId)) }).headOption
      .map(r => (r.max_files_override, r.max_cases_per_file_override))
      .getOrElse((None, None))
  }
}
