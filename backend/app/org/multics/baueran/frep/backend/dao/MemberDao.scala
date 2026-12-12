package org.multics.baueran.frep.backend.dao

import io.getquill._
import org.multics.baueran.frep.shared.{Member, MyDate}
import org.multics.baueran.frep.backend.db

case class MemberActivityInfo(timeFrom: java.time.LocalDate, timeTo: java.time.LocalDate, accountType: String)
case class MemberContentCounts(files: Long, cases: Long)

private case class Activity(memer_id: Int, time_from: java.time.LocalDate, time_to: java.time.LocalDate, account_type: String, amount_paid: Option[BigDecimal])
private case class FileMemberRow(member_id: Int)
private case class CazeMemberRow(member_id: Int)

class MemberDao(dbContext: db.db.DBContext) {

  import dbContext._

  private val tableMember = quote { query[Member] }
  private val tableActivity = quote { querySchema[Activity]("activity") }
  private val tableFile = quote { querySchema[FileMemberRow]("file") }
  private val tableCaze = quote { querySchema[CazeMemberRow]("caze") }

  // Stores the hash of `password` in auth.credentials.
  def updatePassword(password: String, id: Int) = {
    val upsertAuth = quote {
      sql"""INSERT INTO auth.credentials (member_id, hash, created_at, updated_at)
            VALUES (${lift(id)}, crypt(${lift(password)}, gen_salt('bf')), now(), now())
            ON CONFLICT (member_id) DO UPDATE SET hash = EXCLUDED.hash, updated_at = now()"""
        .as[Insert[Long]]
    }
    run(upsertAuth)
  }

  def get(id: Int): Option[Member] = {
    val select = quote {
      tableMember.filter(_.member_id == lift(id))
    }
    run(select) match {
      case member :: Nil => Some(member)
      case _ => None
    }
  }

  def getFromEmail(email: String) = {
    val select = quote{ query[Member].filter(_.email == lift(email)) }
    run(select)
  }

  def getFromUsername(username: String) = {
    val select = quote{ query[Member].filter(_.member_name == lift(username)) }
    run(select)
  }

  def setLastSeen(memberId: Int, date: MyDate) = {
    run {
      quote {
        tableMember
          .filter(_.member_id == lift(memberId))
          .update(_.lastseen -> Some(lift(date.toString())))
      }
    }
  }

  def increaseLoginCounter(memberId: Int) = {
    run {
      quote {
        tableMember
          .filter(_.member_id == lift(memberId))
          .update(member => member.numberoflogins -> (member.numberoflogins + 1))
      }
    }
  }

  def getAll(): List[Member] = {
    run(quote { tableMember.sortBy(_.member_id) })
  }

  def nextMemberId(): Int = {
    run(quote { tableMember.map(_.member_id).max }).map(_ + 1).getOrElse(1)
  }

  def createMember(member: Member): Long = {
    val q = quote {
      sql"""INSERT INTO member (member_id, member_name, realname, email, mobile, country, company, title, student_until, profession, lastseen, numberoflogins, access, isadmin, bannedsince)
            VALUES (${lift(member.member_id)}, ${lift(member.member_name)}, ${lift(member.realname)}, ${lift(member.email)}, ${lift(member.mobile)}, ${lift(member.country)}, ${lift(member.company)}, ${lift(member.title)}, ${lift(member.student_until)}, ${lift(member.profession)}, ${lift(member.lastseen)}, ${lift(member.numberoflogins)}, ${lift(member.access)}, ${lift(member.isadmin)}, ${lift(member.bannedsince)})"""
        .as[Insert[Long]]
    }
    run(q)
  }

  def getMemberActivity(memberId: Int): Option[MemberActivityInfo] = {
    run(quote {
      tableActivity.filter(_.memer_id == lift(memberId)).sortBy(_.time_from)(Ord.asc).take(1)
    }).headOption.map(a => MemberActivityInfo(a.time_from, a.time_to, a.account_type))
  }

  def getMemberContentCounts(memberId: Int): MemberContentCounts = {
    val files = run(quote { tableFile.filter(_.member_id == lift(memberId)).size })
    val cases = run(quote { tableCaze.filter(_.member_id == lift(memberId)).size })
    MemberContentCounts(files, cases)
  }

  def isMembershipExpired(memberId: Int): Boolean = {
    val maxTo = run(quote {
      tableActivity.filter(_.memer_id == lift(memberId)).map(_.time_to).max
    })
    maxTo.exists(_.isBefore(java.time.LocalDate.now()))
  }

  def insertActivity(memberId: Int, timeFrom: java.time.LocalDate, timeTo: java.time.LocalDate, accountType: String): Long = {
    run(quote {
      tableActivity.insertValue(lift(Activity(memberId, timeFrom, timeTo, accountType, None)))
    })
  }

  def setBannedSince(memberId: Int, date: String): Long =
    run(quote { tableMember.filter(_.member_id == lift(memberId)).update(_.bannedsince -> Some(lift(date))) })

  def clearBannedSince(memberId: Int): Long =
    run(quote { tableMember.filter(_.member_id == lift(memberId)).update(_.bannedsince -> lift(Option.empty[String])) })

  def setAdmin(memberId: Int, isAdmin: Boolean): Long =
    run(quote { tableMember.filter(_.member_id == lift(memberId)).update(_.isadmin -> Some(lift(isAdmin))) })

  def setAccess(memberId: Int, access: Option[String]): Long =
    run(quote { tableMember.filter(_.member_id == lift(memberId)).update(_.access -> lift(access)) })

  def setMemberUntil(memberId: Int, until: java.time.LocalDate): Long = {
    run(quote {
      tableActivity.filter(_.memer_id == lift(memberId)).update(_.time_to -> lift(until))
    })
  }

  def updateMemberStringField(memberId: Int, field: String, value: String): Long = field match {
    case "title" => run(quote { tableMember.filter(_.member_id == lift(memberId)).update(_.title -> Some(lift(value))) })
    case "realname" => run(quote { tableMember.filter(_.member_id == lift(memberId)).update(_.realname -> lift(value)) })
    case "member_name" => run(quote { tableMember.filter(_.member_id == lift(memberId)).update(_.member_name -> lift(value)) })
    case "email" => run(quote { tableMember.filter(_.member_id == lift(memberId)).update(_.email -> lift(value)) })
    case "mobile" => run(quote { tableMember.filter(_.member_id == lift(memberId)).update(_.mobile -> Some(lift(value))) })
    case "country" => run(quote { tableMember.filter(_.member_id == lift(memberId)).update(_.country -> lift(value)) })
    case "company" => run(quote { tableMember.filter(_.member_id == lift(memberId)).update(_.company -> Some(lift(value))) })
    case "profession" => run(quote { tableMember.filter(_.member_id == lift(memberId)).update(_.profession -> Some(lift(value))) })
    case "student_until" => run(quote { tableMember.filter(_.member_id == lift(memberId)).update(_.student_until -> Some(lift(value))) })
    case _ => 0L
  }

  def clearMemberStringField(memberId: Int, field: String): Long = field match {
    case "title" => run(quote { tableMember.filter(_.member_id == lift(memberId)).update(_.title -> lift(Option.empty[String])) })
    case "mobile" => run(quote { tableMember.filter(_.member_id == lift(memberId)).update(_.mobile -> lift(Option.empty[String])) })
    case "company" => run(quote { tableMember.filter(_.member_id == lift(memberId)).update(_.company -> lift(Option.empty[String])) })
    case "profession" => run(quote { tableMember.filter(_.member_id == lift(memberId)).update(_.profession -> lift(Option.empty[String])) })
    case "student_until" => run(quote { tableMember.filter(_.member_id == lift(memberId)).update(_.student_until -> lift(Option.empty[String])) })
    case _ => 0L
  }

  def recordAllCurrentTermAcceptances(memberId: Int, userAgent: String = "admin-created"): Long = {
    val allowed = org.multics.baueran.frep.backend.dao.TermsPolicy.ConsentRequiredDocTypes.toList
    val q = quote {
      sql"""INSERT INTO meta.member_acceptances (member_id, doc_type, terms_version_id, accepted_at, user_agent)
            SELECT ${lift(memberId)}, tv.doc_type, tv.id, now(), ${lift(userAgent)}
            FROM (
              SELECT DISTINCT ON (doc_type) id, doc_type
              FROM meta.terms_versions
              WHERE doc_type = ANY(${lift(allowed)})
              ORDER BY doc_type, published_at DESC, id DESC
            ) tv
            WHERE NOT EXISTS (
              SELECT 1 FROM meta.member_acceptances ma
              WHERE ma.member_id = ${lift(memberId)} AND ma.terms_version_id = tv.id
            )""".as[Insert[Long]]
    }
    run(q)
  }

  def hardDeleteMember(memberId: Int): Long = {
    transaction {
      run(quote { sql"""DELETE FROM cazesubrubric WHERE cazerubricid IN (SELECT id FROM cazerubric WHERE cazeid IN (SELECT id FROM caze WHERE member_id = ${lift(memberId)}))""".as[Delete[Long]] })
      run(quote { sql"""DELETE FROM cazerubric WHERE cazeid IN (SELECT id FROM caze WHERE member_id = ${lift(memberId)})""".as[Delete[Long]] })
      run(quote { sql"""DELETE FROM caze WHERE member_id = ${lift(memberId)}""".as[Delete[Long]] })
      run(quote { sql"""DELETE FROM file WHERE member_id = ${lift(memberId)}""".as[Delete[Long]] })
      run(quote { sql"""DELETE FROM passwordchangerequest WHERE member_id = ${lift(memberId)}""".as[Delete[Long]] })
      run(quote { sql"""DELETE FROM activity WHERE memer_id = ${lift(memberId)}""".as[Delete[Long]] })
      run(quote { sql"""DELETE FROM meta.member_acceptances WHERE member_id = ${lift(memberId)}""".as[Delete[Long]] })
      run(quote { sql"""DELETE FROM member WHERE member_id = ${lift(memberId)}""".as[Delete[Long]] })
    }
  }

}
