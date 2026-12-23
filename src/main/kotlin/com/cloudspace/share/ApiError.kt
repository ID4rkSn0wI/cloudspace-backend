package com.cloudspace.share

import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.ConstraintViolationException
import org.slf4j.LoggerFactory
import org.springframework.http.MediaType
import org.springframework.http.ProblemDetail
import org.springframework.http.HttpStatusCode
import java.net.URI
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingRequestHeaderException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.HandlerMethodValidationException
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException

enum class ErrorKind(val code: Int, val slug: String, val title: String, val detail: String) {
    INVALID(400, "invalid-request", "Invalid request", "Request parameters or body are invalid."),
    PERMIT_NOT_FOUND(404, "permit-not-found", "Download permit not found", "The requested download permit does not exist."),
    RESERVATION_NOT_FOUND(404, "reservation-not-found", "Download reservation not found", "The requested download reservation does not exist."),
    PERMIT_BUSY(409, "permit-busy", "Download permit is busy", "The download permit already has an active reservation."),
    KEY_CONFLICT(409, "idempotency-conflict", "Idempotency key conflict", "This key was already used with different request data."),
    ALREADY_CANCELLED(409, "already-cancelled", "Download reservation already cancelled", "The download reservation has already been cancelled."),
    INTERNAL(500, "internal-error", "Internal server error", "An unexpected error occurred."),
}

class ApiException(val kind: ErrorKind) : RuntimeException(kind.detail)

@RestControllerAdvice(assignableTypes = [DownloadReservationController::class])
class ApiErrorHandler {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(ApiException::class)
    fun known(ex: ApiException, request: HttpServletRequest): ResponseEntity<ProblemDetail> = response(ex.kind, request)

    @ExceptionHandler(
        MethodArgumentNotValidException::class,
        HttpMessageNotReadableException::class,
        MissingRequestHeaderException::class,
        MethodArgumentTypeMismatchException::class,
        HandlerMethodValidationException::class,
        ConstraintViolationException::class,
    )
    fun invalid(request: HttpServletRequest): ResponseEntity<ProblemDetail> = response(ErrorKind.INVALID, request)

    @ExceptionHandler(Exception::class)
    fun unexpected(ex: Exception, request: HttpServletRequest): ResponseEntity<ProblemDetail> {
        log.error("Unexpected error in {} {}", request.method, request.requestURI, ex)
        return response(ErrorKind.INTERNAL, request)
    }

    private fun response(kind: ErrorKind, request: HttpServletRequest): ResponseEntity<ProblemDetail> {
        val problem = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(kind.code), kind.detail)
        problem.type = URI.create("urn:cloudspace:problem:${kind.slug}")
        problem.title = kind.title
        problem.instance = URI.create(request.requestURI)
        return ResponseEntity.status(kind.code)
            .contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .body(problem)
    }
}
