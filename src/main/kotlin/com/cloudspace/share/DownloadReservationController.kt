package com.cloudspace.share

import com.cloudspace.common.Page

import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.net.URI
import java.util.UUID

@RestController
@RequestMapping("/api/v1/download-reservations", produces = [MediaType.APPLICATION_JSON_VALUE])
class DownloadReservationController(private val service: DownloadReservationService) {
    private val uuidPattern = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")

    @PostMapping(consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun create(
        @RequestHeader("Idempotency-Key") key: String,
        @Valid @RequestBody request: CreateDownloadReservation,
    ): ResponseEntity<DownloadReservation> {
        if (!uuidPattern.matches(key)) throw ApiException(ErrorKind.INVALID)
        val permitId = request.permitId ?: throw ApiException(ErrorKind.INVALID)
        val email = request.userEmail ?: throw ApiException(ErrorKind.INVALID)
        val result = service.create(permitId, email, UUID.fromString(key))
        return ResponseEntity.status(if (result.created) HttpStatus.CREATED else HttpStatus.OK)
            .location(URI.create("/api/v1/download-reservations/${result.reservation.id}"))
            .body(result.reservation)
    }

    @GetMapping("/{id}")
    fun get(@PathVariable("id") id: Long): DownloadReservation = service.get(positiveId(id))

    @GetMapping
    fun list(
        @RequestParam("status", required = false) status: ReservationStatus?,
        @RequestParam("permitId", required = false) permitId: Long?,
        @RequestParam("afterId", defaultValue = "0") afterId: Long,
        @RequestParam("size", defaultValue = "20") size: Int,
    ): Page<DownloadReservation> = service.list(status, permitId, afterId, size)

    @PostMapping("/{id}/cancellations")
    fun cancel(@PathVariable("id") id: Long): DownloadReservation = service.cancel(positiveId(id))

    private fun positiveId(id: Long): Long {
        if (id <= 0) throw ApiException(ErrorKind.INVALID)
        return id
    }
}
