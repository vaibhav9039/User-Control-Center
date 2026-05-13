package com.assassin.authservice.permission.dto.resource

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class PermissionDto(
    @field:NotBlank(message = "Permission name cannot be blank")
    @field:Size(min = 2, max = 255)
    val name: String,
    val description: String? = null
)

data class AddPermissionRequest(
    @field:NotBlank(message = "Permission name cannot be blank")
    @field:Size(min = 2, max = 255)
    val name: String,
    val description: String? = null
)