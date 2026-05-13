package com.assassin.authservice.identity.dto

data class LoginResponseDTO(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String = "Bearer",
    val expiresIn: Long,
    val user: UserProfileDTO,
    val tenantId: String?,
    val requiresTenantSelection: Boolean = false,
    val requiresOrgSetup: Boolean = false,  // true when user has no tenant yet
    val availableTenants: List<TenantSelectionDto> = emptyList()
)

