package com.assassin.authservice.security

import java.util.UUID

/**
 * Thread-safe, request-scoped identity context.
 * Populated by [AuthorizationInterceptor] and cleared in afterCompletion.
 */
data class UserContextData(
    val userId: UUID,
    val email: String,
    val tenantId: String?   // null for users who haven't created/joined a tenant yet
)

object UserContext {
    private val holder = ThreadLocal<UserContextData>()

    fun set(data: UserContextData) = holder.set(data)
    fun get(): UserContextData? = holder.get()
    fun require(): UserContextData = holder.get() ?: throw IllegalStateException("UserContext not initialized — is the request authenticated?")
    fun clear() = holder.remove()
}
