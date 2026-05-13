package com.assassin.authservice.serviceclient.dto

import com.assassin.authservice.serviceclient.entity.ServiceClient
import jakarta.validation.constraints.FutureOrPresent
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.LocalDateTime
import java.util.UUID

data class CreateServiceClientRequest(
    @field:NotBlank(message = "Service client name cannot be blank")
    @field:Size(min = 2, max = 255, message = "Name must be between 2 and 255 characters")
    val name: String,

    @field:Size(max = 500, message = "Description must not exceed 500 characters")
    val description: String? = null,

    @field:Size(max = 255, message = "Client ID must not exceed 255 characters")
    val clientId: String? = null,

    @field:NotBlank(message = "Tenant ID cannot be blank")
    val tenantId: String,

    @field:FutureOrPresent(message = "Expiry date must be in the present or future")
    val expiresAt: LocalDateTime? = null
)

data class CreateServiceClientResponse(
    val id: UUID,
    val clientId: String,
    val clientSecret: String,
    val name: String,
    val description: String?,
    val tenantId: String,
    val isActive: Boolean,
    val createdAt: LocalDateTime,
    val expiresAt: LocalDateTime?
)

data class ServiceClientDto(
    val id: UUID,
    val clientId: String,
    val name: String,
    val description: String?,
    val tenantId: String,
    val isActive: Boolean,
    val createdAt: LocalDateTime,
    val createdBy: String,
    val lastUsedAt: LocalDateTime?,
    val expiresAt: LocalDateTime?
)

data class UpdateServiceClientRequest(
    @field:Size(min = 2, max = 255, message = "Name must be between 2 and 255 characters")
    val name: String?,

    @field:Size(max = 500, message = "Description must not exceed 500 characters")
    val description: String?,

    @field:FutureOrPresent(message = "Expiry date must be in the present or future")
    val expiresAt: LocalDateTime?
)

data class UpdateStatusRequest(
    val isActive: Boolean,
    val reason: String? = null
)

data class RegenerateSecretResponse(
    val clientId: String,
    val clientSecret: String,
    val regeneratedAt: LocalDateTime
)

fun ServiceClient.toDto() = ServiceClientDto(
    id = id,
    clientId = clientId,
    name = name,
    description = description,
    tenantId = tenantId,
    isActive = isActive,
    createdAt = createdAt,
    createdBy = createdBy,
    lastUsedAt = lastUsedAt,
    expiresAt = expiresAt
)
