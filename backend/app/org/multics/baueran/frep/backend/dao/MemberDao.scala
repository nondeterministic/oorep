package org.multics.baueran.frep.backend.dao

import io.getquill._
import org.multics.baueran.frep.shared.{Member, MyDate}
import org.multics.baueran.frep.backend.db

case class MemberActivityInfo(timeFrom: java.time.LocalDate, timeTo: java.time.LocalDate, accountType: String)

class MemberDao(dbContext: db.db.DBContext) {

  import dbContext._

  private val tableMember = quote { query[Member] }

  // Stores the hash of `password` in the member table of database
  def updatePassword(password: String, id: Int) = {
    val rawInsert = quote {
      sql"""UPDATE member SET hash=(crypt(${lift(password)}, gen_salt('bf'))) WHERE member_id=${lift(id)}"""
        .as[Update[Long]]
    }
    run(rawInsert)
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
    val q = quote { sql"""SELECT COALESCE(MAX(member_id), 0) + 1 FROM member""".as[Query[Int]] }
    run(q).headOption.getOrElse(1)
  }

  def createMember(member: Member): Long = {
    run(quote { tableMember.insertValue(lift(member)) })
  }

  def getMemberActivity(memberId: Int): Option[MemberActivityInfo] = {
    val q = quote {
      sql"""SELECT time_from AS "_1", time_to AS "_2", account_type AS "_3" FROM activity WHERE memer_id = ${lift(memberId)} ORDER BY time_from ASC LIMIT 1"""
        .as[Query[(java.time.LocalDate, java.time.LocalDate, String)]]
    }
    run(q).headOption.map { case (from, to, accountType) => MemberActivityInfo(from, to, accountType) }
  }

  def insertActivity(memberId: Int, timeFrom: java.time.LocalDate, timeTo: java.time.LocalDate, accountType: String): Long = {
    val q = quote {
      sql"""INSERT INTO activity (memer_id, time_from, time_to, account_type, amount_paid) VALUES (${lift(memberId)}, ${lift(timeFrom)}, ${lift(timeTo)}, ${lift(accountType)}, NULL)""".as[Insert[Long]]
    }
    run(q)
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
    val q = quote {
      sql"""UPDATE activity SET time_to = ${lift(until)} WHERE memer_id = ${lift(memberId)}""".as[Update[Int]]
    }
    run(q)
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

  def hardDeleteMember(memberId: Int): Long = {
    transaction {
      run(quote { sql"""DELETE FROM cazesubrubric WHERE cazerubricid IN (SELECT id FROM cazerubric WHERE cazeid IN (SELECT id FROM caze WHERE member_id = ${lift(memberId)}))""".as[Delete[Long]] })
      run(quote { sql"""DELETE FROM cazerubric WHERE cazeid IN (SELECT id FROM caze WHERE member_id = ${lift(memberId)})""".as[Delete[Long]] })
      run(quote { sql"""DELETE FROM caze WHERE member_id = ${lift(memberId)}""".as[Delete[Long]] })
      run(quote { sql"""DELETE FROM file WHERE member_id = ${lift(memberId)}""".as[Delete[Long]] })
      run(quote { sql"""DELETE FROM passwordchangerequest WHERE member_id = ${lift(memberId)}""".as[Delete[Long]] })
      run(quote { sql"""DELETE FROM activity WHERE memer_id = ${lift(memberId)}""".as[Delete[Long]] })
      run(quote { sql"""DELETE FROM member WHERE member_id = ${lift(memberId)}""".as[Delete[Long]] })
    }
  }

}
