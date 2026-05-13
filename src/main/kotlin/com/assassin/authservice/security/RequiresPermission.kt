package com.assassin.authservice.security

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class RequiresPermission(
    val permissionSlug: String,
    val resourceIdParam: String = ""
)
