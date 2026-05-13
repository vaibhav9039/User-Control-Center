package com.assassin.authservice.identity.dto

import org.jetbrains.annotations.NotNull

class TokenRefreshRequest(
   @NotNull val refreshToken: String
)
 class TokenRefreshResponse(
    val accessToken: String,
    val refreshToken: String?,
    val tokenType: String = "Bearer",
    val expiresIn: Long,    val tenantId: String)