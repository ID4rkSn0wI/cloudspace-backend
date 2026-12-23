package com.cloudspace.share

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size
import java.time.Instant

enum class ReservationStatus { ACTIVE, CANCELLED }

data class CreateDownloadReservation(
    @field:NotNull @field:Positive val permitId: Long? = null,
    @field:NotBlank @field:Email @field:Size(max = 254) val userEmail: String? = null,
)

data class DownloadReservation(
    val id: Long,
    val permitId: Long,
    val userEmail: String,
    val status: ReservationStatus,
    val createdAt: Instant,
    val cancelledAt: Instant?,
)

data class CreateResult(val reservation: DownloadReservation, val created: Boolean)
