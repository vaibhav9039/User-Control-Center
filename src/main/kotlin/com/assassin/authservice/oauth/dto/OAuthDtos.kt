package com.assassin.authservice.oauth.dto

data class TokenRequest(
    val grantType: String,
    val clientId: String? = null,
    val clientSecret: String? = null
)

data class TokenResponse(
    val accessToken: String,
    val tokenType: String = "Bearer",
    val expiresIn: Int
)

data class TokenErrorResponse(
    val error: String,
    val errorDescription: String
)
