package com.assassin.authservice.permission.dto.resource

import java.time.LocalDateTime


data class PrincipalRolePermissionsDto(
    val roleName: String,
    val roleDescription: String?,
    val tenantId: String,
    val grantedAt: LocalDateTime,
    val permissions: List<PermissionDetailDto>
)


data class PermissionDetailDto(
    val slug: String,
    val scope: String,
    val resourceType: String,
    val action: String,
    val resourceIdentifier: String?,
    val description: String?
)
