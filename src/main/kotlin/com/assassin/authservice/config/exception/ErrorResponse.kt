package com.assassin.authservice.config.exception

import com.fasterxml.jackson.annotation.JsonInclude
import java.time.Instant


@JsonInclude(JsonInclude.Include.NON_NULL)
data class ErrorResponse(
    val timestamp: Instant = Instant.now(),
    val status: Int,
    val error: String,
    val message: String,
    val path: String? = null,
    val details: List<FieldError>? = null
)

data class FieldError(
    val field: String,
    val rejectedValue: Any?,
    val message: String?
)
