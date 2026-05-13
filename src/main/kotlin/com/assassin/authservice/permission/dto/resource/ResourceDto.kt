package com.assassin.authservice.permission.dto.resource;

 class ResourceDto (
     val name: String,
     val description: String?,
     val scope: String, // "system" or "app"
     val permissions: MutableList<PermissionDto>?
 )