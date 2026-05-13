package com.assassin.authservice.identity.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.LocalDateTime

data class TenantDto(
    val id: String,
    val name: String,
    val displayName: String?,
    val isSystem: Boolean,
    val isActive: Boolean,
    val createdAt: LocalDateTime,
    val metadata: String? = null
)

data class CreateTenantRequest(
    @field:NotBlank(message = "Tenant name cannot be blank")
    @field:Size(min = 2, max = 255)
    val name: String,
    
    @field:Size(max = 255)
    val displayName: String? = null,
    
    val metadata: String? = null,

    /** Optional: if provided (e.g. from an M2M call), use this userId as the tenant creator
     *  instead of the JWT subject (which may be a service client). */
    val creatorId: String? = null
)

data class TenantSelectionDto(
    val tenantId: String,
    val tenantName: String,
    val userId: String
)

data class MultiTenantLoginResponse(
    val requiresTenantSelection: Boolean,
    val tenants: List<TenantSelectionDto>
)

data class EmailRequest(
    @field:NotBlank(message = "Email cannot be blank")
    @field:jakarta.validation.constraints.Email(message = "Email must be a valid email address")
    val email: String
)

data class SwitchTenantRequest(
    @field:NotBlank(message = "Tenant ID cannot be blank")
    val tenantId: String
)
