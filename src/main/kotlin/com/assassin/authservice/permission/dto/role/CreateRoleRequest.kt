package com.assassin.authservice.permission.dto.role

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

/**
 * HTTP request body for creating a role via the REST API.
 * [tenantId] is intentionally absent — it is always taken from the URL path variable
 * by the controller and is never trusted from the body.
 */
data class CreateRoleBody(
    @field:NotBlank(message = "Role name cannot be blank")
    @field:Size(min = 2, max = 100, message = "Role name must be between 2 and 100 characters")
    val name: String,
    @field:Size(max = 500)
    val description: String? = null,
    val permissions: List<ResourcePermissionIdentifierDto>? = null
)

/**
 * Internal command object used by services to create or update a role.
 * Always constructed in code — never deserialized directly from HTTP.
 */
data class CreateRoleRequest(
    val name: String,
    val description: String? = null,
    val permissions: List<ResourcePermissionIdentifierDto>? = null,
    val tenantId: String
)
