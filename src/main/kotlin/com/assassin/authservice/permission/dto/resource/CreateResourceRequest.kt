package com.assassin.authservice.permission.dto.resource

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

data class CreateResourceRequest(
    @field:NotBlank(message = "Resource name cannot be blank")
    @field:Size(min = 2, max = 255, message = "Resource name must be between 2 and 255 characters")
    val name: String,
    @field:Size(max = 500)
    val description: String? = null,
    @field:NotBlank(message = "Scope cannot be blank")
    @field:Pattern(regexp = "^(system|app)$", message = "Scope must be 'system' or 'app'")
    val scope: String,
    val permissions: List<AddPermissionRequest>? = null
)