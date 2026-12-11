package org.multics.baueran.frep.backend.dao

import io.getquill._
import org.multics.baueran.frep.backend.db

case class SystemSettings(maxFilesPerUser: Int, maxCasesPerFile: Int)

private case class SystemSettingsRow(id: Boolean, max_files_per_user: Int, max_cases_per_file: Int)
private case class MemberQuotaRow(member_id: Int, max_files_override: Option[Int], max_cases_per_file_override: Option[Int])

class SystemSettingsDao(dbContext: db.db.DBContext) {

  import dbContext._

  private val tableSystemSettings = quote { querySchema[SystemSettingsRow]("meta.system_settings") }
  private val tableMemberQuota = quote { querySchema[MemberQuotaRow]("member") }

  def getSystemSettings(): SystemSettings = {
    run(quote { tableSystemSettings.filter(_.id == true) }).headOption
      .map(r => SystemSettings(r.max_files_per_user, r.max_cases_per_file))
      .getOrElse(SystemSettings(20, 20))
  }

  def updateSystemSettings(maxFilesPerUser: Int, maxCasesPerFile: Int): Long = {
    val q = quote {
      sql"""INSERT INTO meta.system_settings (id, max_files_per_user, max_cases_per_file, updated_at)
            VALUES (true, ${lift(maxFilesPerUser)}, ${lift(maxCasesPerFile)}, now())
            ON CONFLICT (id) DO UPDATE SET
              max_files_per_user = EXCLUDED.max_files_per_user,
              max_cases_per_file = EXCLUDED.max_cases_per_file,
              updated_at = now()""".as[Insert[Long]]
    }
    run(q)
  }

  def getEffectiveMaxFilesForMember(memberId: Int): Int = {
    val q = quote {
      sql"""SELECT COALESCE(m.max_files_override, s.max_files_per_user)
            FROM public.member m, meta.system_settings s
            WHERE m.member_id = ${lift(memberId)} AND s.id = true""".as[Query[Int]]
    }
    run(q).headOption.getOrElse(getSystemSettings().maxFilesPerUser)
  }

  def getEffectiveMaxCasesPerFile(memberId: Int): Int = {
    val q = quote {
      sql"""SELECT COALESCE(m.max_cases_per_file_override, s.max_cases_per_file)
            FROM public.member m, meta.system_settings s
            WHERE m.member_id = ${lift(memberId)} AND s.id = true""".as[Query[Int]]
    }
    run(q).headOption.getOrElse(getSystemSettings().maxCasesPerFile)
  }

  def setMemberOverrides(memberId: Int, maxFilesOverride: Option[Int], maxCasesPerFileOverride: Option[Int]): Long = {
    val q = quote {
      sql"""UPDATE member
            SET max_files_override = ${lift(maxFilesOverride)},
                max_cases_per_file_override = ${lift(maxCasesPerFileOverride)}
            WHERE member_id = ${lift(memberId)}""".as[Update[Long]]
    }
    run(q)
  }

  def getMemberOverrides(memberId: Int): (Option[Int], Option[Int]) = {
    run(quote { tableMemberQuota.filter(_.member_id == lift(memberId)) }).headOption
      .map(r => (r.max_files_override, r.max_cases_per_file_override))
      .getOrElse((None, None))
  }
}
