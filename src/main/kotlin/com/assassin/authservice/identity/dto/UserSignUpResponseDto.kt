package com.assassin.authservice.identity.dto

import java.util.*

data class UserSignUpResponseDto(
    val userId: UUID,
    val email: String,
    val tenantId: String?   // null when user signs up without a tenant (will create org separately)
)