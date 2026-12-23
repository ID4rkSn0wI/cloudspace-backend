package com.cloudspace.share

import org.springframework.jdbc.core.RowMapper
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import java.time.OffsetDateTime
import java.util.UUID

@Repository
class DownloadReservationRepository(private val jdbc: JdbcClient) {
    private val columns = "id, permit_id, user_email, status, created_at, cancelled_at"
    private val mapper = RowMapper<DownloadReservation> { rs, _ ->
        DownloadReservation(
            id = rs.getLong("id"),
            permitId = rs.getLong("permit_id"),
            userEmail = rs.getString("user_email"),
            status = ReservationStatus.valueOf(rs.getString("status")),
            createdAt = rs.getObject("created_at", OffsetDateTime::class.java).toInstant(),
            cancelledAt = rs.getObject("cancelled_at", OffsetDateTime::class.java)?.toInstant(),
        )
    }

    fun insert(permitId: Long, email: String, key: UUID): DownloadReservation = jdbc.sql(
        """INSERT INTO download_reservations (permit_id, user_email, request_key)
           VALUES (:permitId, :email, :key) RETURNING $columns"""
    ).param("permitId", permitId).param("email", email).param("key", key).query(mapper).single()

    fun find(id: Long): DownloadReservation? = jdbc.sql("SELECT $columns FROM download_reservations WHERE id = :id")
        .param("id", id).query(mapper).optional().orElse(null)

    fun findByKey(key: UUID): DownloadReservation? = jdbc.sql("SELECT $columns FROM download_reservations WHERE request_key = :key")
        .param("key", key).query(mapper).optional().orElse(null)

    fun list(status: ReservationStatus?, permitId: Long?, afterId: Long, limit: Int): List<DownloadReservation> {
        val sql = buildString {
            append("SELECT $columns FROM download_reservations WHERE id > :afterId")
            if (status != null) append(" AND status = :status")
            if (permitId != null) append(" AND permit_id = :permitId")
            append(" ORDER BY id ASC LIMIT :limit")
        }
        val query = jdbc.sql(sql).param("afterId", afterId).param("limit", limit)
        if (status != null) query.param("status", status.name)
        if (permitId != null) query.param("permitId", permitId)
        return query.query(mapper).list()
    }

    fun cancel(id: Long): DownloadReservation? = jdbc.sql(
        """UPDATE download_reservations SET status = 'CANCELLED', cancelled_at = CURRENT_TIMESTAMP
           WHERE id = :id AND status = 'ACTIVE' RETURNING $columns"""
    ).param("id", id).query(mapper).optional().orElse(null)
}
