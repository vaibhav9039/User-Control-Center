package com.assassin.authservice.permission.dto.resource

import com.assassin.authservice.permission.entity.Permission
import com.assassin.authservice.permission.entity.ResourceType

fun AddPermissionRequest.toPermission(resourceType: ResourceType): Permission {
    return Permission(
        name = this.name,
        description = this.description,
        resourceType = resourceType,
    )
}

fun Permission.toPermissionDto(): PermissionDto {
    return PermissionDto(
        name = this.name,
        description = this.description,
    )
}

fun CreateResourceRequest.toResourceTypeEntity():ResourceType{
    val resourceType= ResourceType(
        name = this.name,
        description = this.description,
        scope = this.scope
    )
    if(this.permissions!=null){
        resourceType.permissions.addAll(this.permissions.map { 
            it.toPermission(resourceType)  
        })
    }
    return resourceType
}

fun ResourceType.toResourceDto(): ResourceDto {
    return ResourceDto(
        name = this.name,
        description = this.description,
        scope = this.scope,
        permissions = this.permissions.map { it.toPermissionDto() }.toMutableList(),
    )
}

