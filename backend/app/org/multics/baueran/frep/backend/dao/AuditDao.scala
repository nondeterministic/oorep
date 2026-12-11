package org.multics.baueran.frep.backend.dao

import io.getquill._
import org.multics.baueran.frep.backend.db

case class AuditLogRow(
  id: Long,
  created_at: java.time.OffsetDateTime,
  actor_id: Option[Int],
  actor_name: Option[String],
  action: String,
  target_type: Option[String],
  target_id: Option[String],
  details: Option[String]
)

case class AuditLogEntry(
  actorId: Option[Int],
  actorName: Option[String],
  action: String,
  targetType: Option[String],
  targetId: Option[String],
  details: Option[String]
)

class AuditDao(dbContext: db.db.DBContext) {

  import dbContext._

  private val tableAudit = quote { querySchema[AuditLogRow]("meta.audit_log", _.created_at -> "created_at") }

  def log(entry: AuditLogEntry): Long = {
    run(quote {
      sql"""INSERT INTO meta.audit_log (actor_id, actor_name, action, target_type, target_id, details)
            VALUES (${lift(entry.actorId)}, ${lift(entry.actorName)}, ${lift(entry.action)}, ${lift(entry.targetType)}, ${lift(entry.targetId)}, ${lift(entry.details)})""".as[Insert[Long]]
    })
  }

  def list(page: Int, pageSize: Int): (List[AuditLogRow], Long) = {
    val safePage = if (page < 1) 1 else page
    val safeSize = if (pageSize < 1) 50 else if (pageSize > 200) 200 else pageSize
    val offset = (safePage - 1) * safeSize
    val items = run(quote {
      tableAudit.sortBy(_.created_at)(Ord.desc).drop(lift(offset)).take(lift(safeSize))
    })
    val total = run(quote { tableAudit.size })
    (items, total)
  }
}
