package com.assassin.authservice.identity.entity

import jakarta.persistence.*
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import org.hibernate.annotations.CreationTimestamp
import org.hibernate.annotations.UpdateTimestamp
import java.time.LocalDateTime


@Entity
@Table(name = "tenants")
class Tenant(
    @Id
    @Column(nullable = false, unique = true, length = 255)
    @NotBlank(message = "Tenant ID cannot be blank")
    @Pattern(
        regexp = "^([a-z0-9-]+|\\*)$",
        message = "Tenant ID must contain only lowercase letters, numbers, hyphens, or be '*' for wildcard"
    )
    @Size(min = 1, max = 255, message = "Tenant ID must be between 1 and 255 characters")
    val id: String,

    @Column(nullable = false, length = 255)
    @NotBlank(message = "Tenant name cannot be blank")
    @Size(min = 2, max = 255, message = "Tenant name must be between 2 and 255 characters")
    val name: String,

    @Column(name = "display_name", length = 255)
    @Size(max = 255, message = "Display name must not exceed 255 characters")
    var displayName: String? = null,

    @Column(name = "is_system", nullable = false)
    val isSystem: Boolean = false,

    @Column(name = "is_active", nullable = false)
    var isActive: Boolean = true,

    @Column(name = "created_at", nullable = false, updatable = false)
    @CreationTimestamp
    val createdAt: LocalDateTime = LocalDateTime.now(),

    @Column(name = "updated_at", nullable = false)
    @UpdateTimestamp
    var updatedAt: LocalDateTime = LocalDateTime.now(),

    @Column(columnDefinition = "TEXT")
    var metadata: String? = null  
) {
    companion object {
        const val WILDCARD_TENANT_ID = "*"
        
       
        fun isValidTenantId(tenantId: String): Boolean {
            return tenantId == "*" || 
                   (tenantId.matches(Regex("^[a-z0-9-]+$")) && tenantId.length in 3..255)
        }
        
       
        fun generateTenantId(name: String): String {
            val sanitized = name.lowercase()
                .replace(Regex("[^a-z0-9]"), "-")
                .replace(Regex("-+"), "-") 
                .trim('-')
                .take(50)  
            val random = (1000..9999).random()
            return "$sanitized-$random"
        }
    }

    
    fun isWildcardTenant(): Boolean = id == WILDCARD_TENANT_ID

   
    fun isModifiable(): Boolean = !isSystem

   
    @PrePersist
    @PreUpdate
    fun validate() {
        require(id.isNotBlank()) { "Tenant ID cannot be blank" }
        require(name.isNotBlank()) { "Tenant name cannot be blank" }
        require(isValidTenantId(id)) { 
            "Tenant ID must contain only lowercase letters, numbers, hyphens, or be '*' for wildcard" 
        }
        
       
        if (isWildcardTenant() && !isActive) {
            throw IllegalStateException("Wildcard tenant cannot be deactivated")
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Tenant) return false
        return id == other.id
    }

    override fun hashCode(): Int = id.hashCode()

    override fun toString(): String {
        return "Tenant(id='$id', name='$name', isSystem=$isSystem, isActive=$isActive)"
    }
}
