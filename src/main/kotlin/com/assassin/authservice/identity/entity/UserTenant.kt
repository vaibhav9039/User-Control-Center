package com.assassin.authservice.identity.entity

import jakarta.persistence.*
import org.hibernate.annotations.CreationTimestamp
import java.io.Serializable
import java.time.LocalDateTime
import java.util.*

@Entity
@Table(
    name = "user_tenants",
    indexes = [
        Index(name = "idx_user_tenants_user_id", columnList = "user_id"),
        Index(name = "idx_user_tenants_tenant_id", columnList = "tenant_id")
    ]
)
@IdClass(UserTenantId::class)
class UserTenant(
    @Id
    @Column(name = "user_id", nullable = false)
    val userId: UUID,

    @Id
    @Column(name = "tenant_id", nullable = false, length = 255)
    val tenantId: String,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    val user: User? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", insertable = false, updatable = false)
    val tenant: Tenant? = null,

    @Column(name = "is_active", nullable = false)
    var isActive: Boolean = true,

    @Column(name = "joined_at", nullable = false, updatable = false)
    @CreationTimestamp
    val joinedAt: LocalDateTime = LocalDateTime.now()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is UserTenant) return false
        return userId == other.userId && tenantId == other.tenantId
    }

    override fun hashCode(): Int = Objects.hash(userId, tenantId)

    override fun toString(): String {
        return "UserTenant(userId=$userId, tenantId='$tenantId', isActive=$isActive)"
    }
}

data class UserTenantId(
    val userId: UUID = UUID.randomUUID(),
    val tenantId: String = ""
) : Serializable
