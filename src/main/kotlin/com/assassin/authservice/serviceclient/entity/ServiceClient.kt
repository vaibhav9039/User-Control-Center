package com.assassin.authservice.serviceclient.entity

import jakarta.persistence.*
import java.time.LocalDateTime
import java.util.UUID

@Entity
@Table(name = "service_clients")
class ServiceClient(
    @Id
    val id: UUID = UUID.randomUUID(),
    
    @Column(name = "client_id", unique = true, nullable = false, length = 64)
    val clientId: String,
    
    @Column(name = "client_secret_hash", nullable = false)
    val clientSecretHash: String,
    
    @Column(name = "name", nullable = false)
    val name: String,
    
    @Column(name = "description", length = 500)
    val description: String? = null,
    
    @Column(name = "tenant_id", nullable = false, length = 255)
    val tenantId: String,
    
    @Column(name = "is_active", nullable = false)
    val isActive: Boolean = true,
    
    @Column(name = "created_at", nullable = false)
    val createdAt: LocalDateTime = LocalDateTime.now(),
    
    @Column(name = "created_by", nullable = false)
    val createdBy: String,
    
    @Column(name = "last_used_at")
    var lastUsedAt: LocalDateTime? = null,
    
    @Column(name = "expires_at")
    val expiresAt: LocalDateTime? = null
) {
    fun isValid(): Boolean {
        if (!isActive) return false
        expiresAt?.let { if (LocalDateTime.now().isAfter(it)) return false }
        return true
    }
    
    fun updateLastUsed() {
        lastUsedAt = LocalDateTime.now()
    }
}
