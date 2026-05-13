package com.assassin.authservice.identity.dto

import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

data class UserProfileDTO(
    val firstName: String?,
    val lastName: String?,
    val phoneNumber: String?,
    val address: String?,
    val email: String?
)

data class UpdateUserProfileDTO(
    @field:Size(max = 100, message = "First name must not exceed 100 characters")
    val firstName: String?,

    @field:Size(max = 100, message = "Last name must not exceed 100 characters")
    val lastName: String?,

    @field:Pattern(
        regexp = "^\\+?[0-9 .\\-()]{7,20}$",
        message = "Phone number must be a valid format (7-20 digits, may include +, spaces, dashes, parentheses)"
    )
    val phoneNumber: String?,

    @field:Size(max = 500, message = "Address must not exceed 500 characters")
    val address: String?
)