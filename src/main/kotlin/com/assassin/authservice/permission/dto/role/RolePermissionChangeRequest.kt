package com.assassin.authservice.permission.dto.role

import jakarta.validation.constraints.NotEmpty

data class RolePermissionChangeRequest(
    @field:NotEmpty(message = "At least one permission must be specified")
    val permission: List<ResourcePermissionIdentifierDto>
)