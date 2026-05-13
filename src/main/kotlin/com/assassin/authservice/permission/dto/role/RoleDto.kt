package com.assassin.authservice.permission.dto.role

class RoleDto (
    val name: String,
    val description: String?,
    val tenantId: String,
    val permissions: List<ResourcePermissionIdentifierDto>?,
    val isDeprecated: Boolean=false,
)