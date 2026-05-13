package com.assassin.authservice.config.exception

import mu.KotlinLogging
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.request.WebRequest
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.server.ResponseStatusException
import org.springframework.web.servlet.resource.NoResourceFoundException

private val logger = KotlinLogging.logger {}


@RestControllerAdvice
class GlobalExceptionHandler {

    // ── Custom App Exceptions ──────────────────────────────────────────

    @ExceptionHandler(ResourceNotFoundException::class)
    fun handleNotFound(ex: ResourceNotFoundException, request: WebRequest): ResponseEntity<ErrorResponse> {
        logger.warn(ex) { "Resource not found [${extractPath(request)}]: ${ex.message}" }
        return buildResponse(HttpStatus.NOT_FOUND, ex.message, request)
    }

    @ExceptionHandler(ResourceAlreadyExistsException::class)
    fun handleConflict(ex: ResourceAlreadyExistsException, request: WebRequest): ResponseEntity<ErrorResponse> {
        logger.warn(ex) { "Resource already exists [${extractPath(request)}]: ${ex.message}" }
        return buildResponse(HttpStatus.CONFLICT, ex.message, request)
    }

    @ExceptionHandler(BadRequestException::class)
    fun handleBadRequest(ex: BadRequestException, request: WebRequest): ResponseEntity<ErrorResponse> {
        logger.warn(ex) { "Bad request [${extractPath(request)}]: ${ex.message}" }
        return buildResponse(HttpStatus.BAD_REQUEST, ex.message, request)
    }

    @ExceptionHandler(UnauthorizedException::class)
    fun handleUnauthorized(ex: UnauthorizedException, request: WebRequest): ResponseEntity<ErrorResponse> {
        logger.warn(ex) { "Unauthorized [${extractPath(request)}]: ${ex.message}" }
        return buildResponse(HttpStatus.UNAUTHORIZED, ex.message, request)
    }

    @ExceptionHandler(AccessDeniedException::class)
    fun handleAccessDenied(ex: AccessDeniedException, request: WebRequest): ResponseEntity<ErrorResponse> {
        logger.warn(ex) { "Access denied [${extractPath(request)}]: ${ex.message}" }
        return buildResponse(HttpStatus.FORBIDDEN, ex.message, request)
    }

    @ExceptionHandler(PermissionDeniedException::class)
    fun handlePermissionDenied(ex: PermissionDeniedException, request: WebRequest): ResponseEntity<ErrorResponse> {
        logger.warn(ex) { "Permission denied [${extractPath(request)}]: ${ex.message}" }
        return buildResponse(HttpStatus.FORBIDDEN, ex.message, request)
    }

    @ExceptionHandler(BusinessRuleException::class)
    fun handleBusinessRule(ex: BusinessRuleException, request: WebRequest): ResponseEntity<ErrorResponse> {
        logger.warn(ex) { "Business rule violation [${extractPath(request)}]: ${ex.message}" }
        return buildResponse(HttpStatus.UNPROCESSABLE_ENTITY, ex.message, request)
    }

    // ── Bean Validation (@Valid) ───────────────────────────────────────

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidation(ex: MethodArgumentNotValidException, request: WebRequest): ResponseEntity<ErrorResponse> {
        logger.warn { "Validation failed [${extractPath(request)}]: ${ex.bindingResult.fieldErrors.map { "${it.field}: ${it.defaultMessage}" }}" }
        val fieldErrors = ex.bindingResult.fieldErrors.map { fe ->
            FieldError(
                field = fe.field,
                rejectedValue = fe.rejectedValue,
                message = fe.defaultMessage
            )
        }
        val body = ErrorResponse(
            status = HttpStatus.BAD_REQUEST.value(),
            error = HttpStatus.BAD_REQUEST.reasonPhrase,
            message = "Validation failed",
            path = extractPath(request),
            details = fieldErrors
        )
        return ResponseEntity(body, HttpStatus.BAD_REQUEST)
    }

    // ── Unknown route / no handler found ─────────────────────────────

    @ExceptionHandler(NoResourceFoundException::class)
    fun handleNoResourceFound(ex: NoResourceFoundException, request: WebRequest): ResponseEntity<ErrorResponse> {
        logger.warn { "No endpoint found [${extractPath(request)}]: ${ex.resourcePath}" }
        return buildResponse(HttpStatus.NOT_FOUND, "No endpoint found for '${ex.resourcePath}'", request)
    }

    // ── Spring ResponseStatusException (legacy support) ────────────────

    @ExceptionHandler(ResponseStatusException::class)
    fun handleResponseStatus(ex: ResponseStatusException, request: WebRequest): ResponseEntity<ErrorResponse> {
        val status = HttpStatus.valueOf(ex.statusCode.value())
        return buildResponse(status, ex.reason ?: status.reasonPhrase, request)
    }

    // ── Missing / malformed request body ──────────────────────────────

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleNotReadable(ex: HttpMessageNotReadableException, request: WebRequest): ResponseEntity<ErrorResponse> {
        return buildResponse(HttpStatus.BAD_REQUEST, "Request body is missing or malformed JSON", request)
    }

    // ── Wrong HTTP method ─────────────────────────────────────────────

    @ExceptionHandler(HttpRequestMethodNotSupportedException::class)
    fun handleMethodNotAllowed(ex: HttpRequestMethodNotSupportedException, request: WebRequest): ResponseEntity<ErrorResponse> {
        return buildResponse(HttpStatus.METHOD_NOT_ALLOWED, "HTTP method '${ex.method}' is not supported for this endpoint", request)
    }

    // ── Missing / type-mismatched query parameters ────────────────────

    @ExceptionHandler(MissingServletRequestParameterException::class)
    fun handleMissingParam(ex: MissingServletRequestParameterException, request: WebRequest): ResponseEntity<ErrorResponse> {
        return buildResponse(HttpStatus.BAD_REQUEST, "Required query parameter '${ex.parameterName}' is missing", request)
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun handleTypeMismatch(ex: MethodArgumentTypeMismatchException, request: WebRequest): ResponseEntity<ErrorResponse> {
        return buildResponse(HttpStatus.BAD_REQUEST, "Parameter '${ex.name}' has an invalid value: '${ex.value}'", request)
    }

    // ── IllegalArgument / IllegalState (unmapped service exceptions) ───

    @ExceptionHandler(IllegalArgumentException::class)
    fun handleIllegalArgument(ex: IllegalArgumentException, request: WebRequest): ResponseEntity<ErrorResponse> {
        logger.warn(ex) { "Illegal argument [${extractPath(request)}]: ${ex.message}" }
        return buildResponse(HttpStatus.BAD_REQUEST, ex.message ?: "Invalid argument", request)
    }

    @ExceptionHandler(IllegalStateException::class)
    fun handleIllegalState(ex: IllegalStateException, request: WebRequest): ResponseEntity<ErrorResponse> {
        logger.error(ex) { "Illegal state [${extractPath(request)}]: ${ex.message}" }
        return buildResponse(HttpStatus.CONFLICT, ex.message ?: "Illegal state", request)
    }

    // ── Generic Fallback ───────────────────────────────────────────────

    @ExceptionHandler(Exception::class)
    fun handleGeneric(ex: Exception, request: WebRequest): ResponseEntity<ErrorResponse> {
        logger.error(ex) { "Unhandled exception: ${ex.message}" }
        return buildResponse(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "An unexpected error occurred",
            request
        )
    }

    // ── Helper ─────────────────────────────────────────────────────────

    private fun buildResponse(
        status: HttpStatus,
        message: String,
        request: WebRequest
    ): ResponseEntity<ErrorResponse> {
        val body = ErrorResponse(
            status = status.value(),
            error = status.reasonPhrase,
            message = message,
            path = extractPath(request)
        )
        return ResponseEntity(body, status)
    }

    private fun extractPath(request: WebRequest): String? {
        return request.getDescription(false).removePrefix("uri=")
    }
}
