package com.assassin.authservice.permission.entity

import com.assassin.authservice.identity.entity.Tenant
import jakarta.persistence.*
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.hibernate.annotations.CreationTimestamp
import org.hibernate.annotations.UpdateTimestamp
import org.springframework.data.annotation.LastModifiedBy
import java.time.LocalDateTime

@Entity
@Table(
    name = "roles",
    uniqueConstraints = [
        UniqueConstraint(name = "roles_name_tenant_unique", columnNames = ["name", "tenant_id"])
    ],
    indexes = [Index(name = "idx_roles_tenant_id", columnList = "tenant_id")]
)
class Role(
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    val id: Long = 0,

    @Column(nullable = false, length = 255)
    @NotBlank(message = "Role name cannot be blank")
    @Size(max = 255, message = "Role name must not exceed 255 characters")
    val name: String,

    @Column(length = 500)
    @Size(max = 500, message = "Description must not exceed 500 characters")
    var description: String? = null,

    @Column(name = "tenant_id", nullable = false, length = 255)
    @NotBlank(message = "Tenant ID cannot be blank")
    val tenantId: String,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", insertable = false, updatable = false)
    val tenant: Tenant? = null,

    @Column(nullable = false, updatable = false)
    @CreationTimestamp
    val createdAt: LocalDateTime = LocalDateTime.now(),

    @Column(nullable = false)
    var isDeprecated: Boolean = false,

    @Column(nullable = false)
    @UpdateTimestamp
    val updatedAt: LocalDateTime = LocalDateTime.now(),

    @Column
    @LastModifiedBy
    val modifiedBy: String? = null
) {
    @PrePersist
    @PreUpdate
    fun validate() {
        require(name.isNotBlank()) { "Role name cannot be blank" }
        require(tenantId.isNotBlank()) { "Tenant ID cannot be blank" }
        require(tenantId == "*" || tenantId.matches(Regex("^[a-z0-9-]+$"))) { 
            "Tenant ID must be '*' or contain only lowercase letters, numbers, and hyphens" 
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Role) return false
        return id == other.id
    }

    override fun hashCode(): Int = id.hashCode()
}