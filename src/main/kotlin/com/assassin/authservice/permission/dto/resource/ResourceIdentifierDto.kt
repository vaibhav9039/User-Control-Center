package com.assassin.authservice.permission.dto.resource

import org.jetbrains.annotations.NotNull

class ResourceIdentifierDto (
    val id:Long,
    @NotNull
    val identifier:String
)