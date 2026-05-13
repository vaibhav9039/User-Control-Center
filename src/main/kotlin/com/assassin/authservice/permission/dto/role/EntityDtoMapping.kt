package com.assassin.authservice.permission.dto.role

import com.assassin.authservice.permission.dto.role.CreateRoleRequest
import com.assassin.authservice.permission.dto.role.ResourcePermissionIdentifierDto
import com.assassin.authservice.permission.dto.role.RoleDto
import com.assassin.authservice.permission.entity.Role
import com.assassin.authservice.permission.entity.RolePermission

fun CreateRoleRequest.toRole(): Role {
    return Role(
        description = this.description,
        name = this.name,
        tenantId = this.tenantId
    )
}
fun Role.toRoleDto(rolePermission: List<RolePermission>?): RoleDto {
    return RoleDto(
        description = this.description,
        name = this.name,
        tenantId = this.tenantId,
        isDeprecated = this.isDeprecated,
        permissions = rolePermission?.map { it.toResourcePermissionDto() }
    )
}
fun RolePermission.toResourcePermissionDto(): ResourcePermissionIdentifierDto {
    return ResourcePermissionIdentifierDto(
        resourceIdentifier = this.id.resourceIdentifier,
        resourceType =  this.permission.resourceType.name,
        permissionName = this.permission.name
    )
}
