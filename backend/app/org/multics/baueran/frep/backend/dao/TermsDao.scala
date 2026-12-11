package org.multics.baueran.frep.backend.dao

import io.getquill._
import org.multics.baueran.frep.backend.db

case class TermVersionView(id: Long, docType: String, version: String, title: String, contentText: String, contentUrl: Option[String], publishedAt: String)
case class MemberAcceptanceView(docType: String, version: String, title: String, contentText: String, acceptedAt: String)

private case class TermVersionRow(id: Long, doc_type: String, version: String, title: String, content_text: String, content_url: Option[String], published_at: java.time.OffsetDateTime, created_at: java.time.OffsetDateTime)

class TermsDao(dbContext: db.db.DBContext) {

  import dbContext._

  private val tableTerms = quote { querySchema[TermVersionRow]("meta.terms_versions") }

  def listTerms(): List[TermVersionView] = {
    run(quote { tableTerms.sortBy(t => (t.doc_type, t.published_at))(Ord(Ord.asc, Ord.desc)) })
      .map(t => TermVersionView(t.id, t.doc_type, t.version, t.title, t.content_text, t.content_url, t.published_at.toString))
  }

  def getAcceptancesForMember(memberId: Int): List[MemberAcceptanceView] = {
    val q = quote {
      sql"""SELECT tv.doc_type AS "_1", tv.version AS "_2", tv.title AS "_3", tv.content_text AS "_4", ma.accepted_at::text AS "_5"
            FROM meta.member_acceptances ma
            JOIN meta.terms_versions tv ON tv.id = ma.terms_version_id
            WHERE ma.member_id = ${lift(memberId)}
            ORDER BY tv.doc_type ASC, ma.accepted_at DESC""".as[Query[(String, String, String, String, String)]]
    }
    run(q).map { case (docType, version, title, content, acceptedAt) =>
      MemberAcceptanceView(docType, version, title, content, acceptedAt)
    }
  }

  def createTerm(docType: String, version: String, title: String, contentText: String, contentUrl: Option[String], publishedAt: String): Long = {
    val q = quote {
      sql"""INSERT INTO meta.terms_versions (doc_type, version, title, content_text, content_url, published_at)
            VALUES (${lift(docType)}, ${lift(version)}, ${lift(title)}, ${lift(contentText)}, ${lift(contentUrl)}, ${lift(publishedAt)}::timestamptz)"""
        .as[Insert[Long]]
    }
    run(q)
  }

  def deleteTerm(id: Long): Long = {
    val q = quote {
      sql"""DELETE FROM meta.terms_versions WHERE id = ${lift(id)}""".as[Delete[Long]]
    }
    run(q)
  }
}
