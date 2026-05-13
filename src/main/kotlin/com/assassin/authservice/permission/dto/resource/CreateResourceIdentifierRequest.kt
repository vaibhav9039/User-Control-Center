package com.assassin.authservice.permission.dto.resource

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class CreateResourceIdentifierRequest(
    @field:NotBlank(message = "Identifier cannot be blank")
    @field:Size(min = 2, max = 255, message = "Identifier must be between 2 and 255 characters")
    val identifier: String
)