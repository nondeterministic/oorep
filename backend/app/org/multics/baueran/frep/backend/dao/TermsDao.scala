package org.multics.baueran.frep.backend.dao

import io.getquill._
import org.multics.baueran.frep.backend.db

case class TermVersionView(id: Long, docType: String, version: String, title: String, contentText: String, contentUrl: Option[String], publishedAt: String, acceptanceCount: Long)
case class MemberAcceptanceView(docType: String, version: String, title: String, contentText: String, acceptedAt: String)

class TermsDao(dbContext: db.db.DBContext) {

  import dbContext._

  def listTerms(): List[TermVersionView] = {
    val q = quote {
      sql"""SELECT tv.id AS "_1", tv.doc_type AS "_2", tv.version AS "_3", tv.title AS "_4", tv.content_text AS "_5", tv.content_url AS "_6", tv.published_at::text AS "_7",
                   COUNT(ma.id) AS "_8"
            FROM meta.terms_versions tv
            LEFT JOIN meta.member_acceptances ma ON ma.terms_version_id = tv.id
            GROUP BY tv.id, tv.doc_type, tv.version, tv.title, tv.content_text, tv.content_url, tv.published_at
            ORDER BY tv.doc_type ASC, tv.published_at DESC, tv.id DESC""".as[Query[(Long, String, String, String, String, Option[String], String, Long)]]
    }
    run(q).map { case (id, docType, version, title, content, url, publishedAt, count) =>
      TermVersionView(id, docType, version, title, content, url, publishedAt, count)
    }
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
