package com.cloudspace.share

import com.cloudspace.common.Page

import org.postgresql.util.PSQLException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class DownloadReservationService(private val repository: DownloadReservationRepository) {
    // Each repository call uses its own autocommit SQL statement. In particular,
    // after a failed INSERT the key lookup must not run inside an aborted transaction.
    fun create(permitId: Long, email: String, key: UUID): CreateResult {
        repository.findByKey(key)?.let { return replay(it, permitId, email) }
        return try {
            CreateResult(repository.insert(permitId, email, key), created = true)
        } catch (ex: DataIntegrityViolationException) {
            // Same-key concurrent requests may collide with either unique index.
            // PostgreSQL has resolved the competing insert by the time this fails.
            val pg = generateSequence<Throwable>(ex) { it.cause }
                .filterIsInstance<PSQLException>().firstOrNull() ?: throw ex
            val constraint = pg.serverErrorMessage?.constraint
            when (pg.sqlState to constraint) {
                ("23503" to "fk_download_reservations_permit") -> {
                    repository.findByKey(key)?.let { return replay(it, permitId, email) }
                    throw ApiException(ErrorKind.PERMIT_NOT_FOUND)
                }
                ("23505" to "uq_download_reservations_active_permit"),
                ("23505" to "uq_download_reservations_request_key") -> {
                    repository.findByKey(key)?.let { return replay(it, permitId, email) }
                    if (constraint == "uq_download_reservations_active_permit") throw ApiException(ErrorKind.PERMIT_BUSY)
                    throw ex
                }
                else -> throw ex
            }
        }
    }

    private fun replay(reservation: DownloadReservation, permitId: Long, email: String): CreateResult {
        if (reservation.permitId != permitId || reservation.userEmail != email) throw ApiException(ErrorKind.KEY_CONFLICT)
        return CreateResult(reservation, created = false)
    }

    fun get(id: Long): DownloadReservation = repository.find(id) ?: throw ApiException(ErrorKind.RESERVATION_NOT_FOUND)

    fun list(status: ReservationStatus?, permitId: Long?, afterId: Long, size: Int): Page<DownloadReservation> {
        if (afterId < 0 || (permitId != null && permitId <= 0) || size !in 1..100) throw ApiException(ErrorKind.INVALID)
        return Page.from(repository.list(status, permitId, afterId, size + 1), size, DownloadReservation::id)
    }

    fun cancel(id: Long): DownloadReservation {
        // Atomic conditional UPDATE: even two concurrent cancellations cannot both succeed.
        repository.cancel(id)?.let { return it }
        if (repository.find(id) == null) throw ApiException(ErrorKind.RESERVATION_NOT_FOUND)
        throw ApiException(ErrorKind.ALREADY_CANCELLED)
    }
}
