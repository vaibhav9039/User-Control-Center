package com.assassin.authservice.permission.dto.role

import org.jetbrains.annotations.NotNull

class ResourcePermissionIdentifierDto (
    val scope: String? = null,  // "system" or "app" - used to disambiguate when resourceType has multiple scopes (e.g., "*")
    @NotNull
    val resourceType: String,
    @NotNull
    val permissionName: String,
    val resourceIdentifier: String?
)