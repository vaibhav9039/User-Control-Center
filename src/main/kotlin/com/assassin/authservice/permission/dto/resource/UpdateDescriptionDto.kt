package com.assassin.authservice.permission.dto.resource

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class UpdateDescriptionDto(
    @field:NotBlank(message = "Description cannot be blank")
    @field:Size(max = 500, message = "Description must not exceed 500 characters")
    val description: String
)