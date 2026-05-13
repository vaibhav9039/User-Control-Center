package com.assassin.authservice.permission.entity

import jakarta.persistence.*
import org.springframework.data.annotation.LastModifiedBy
import org.hibernate.annotations.CreationTimestamp
import org.hibernate.annotations.UpdateTimestamp
import java.io.Serializable
import java.time.LocalDateTime

@Entity
@Table(name = "role_permissions",
    indexes = [
        Index(name = "idx_role_perm_scope_resource_action", columnList = "scope, resource, action"),
        Index(name = "idx_role_perm_scope", columnList = "scope")
    ]
)
class RolePermission (
    @EmbeddedId
    val id: PermissionRoleId,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "role_id", nullable = false)
    @MapsId("roleId")
    val role: Role,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "permission_id", nullable = false)
    @MapsId("permissionId")
    val permission: Permission,

    // Decomposed permission columns for indexed querying (replaces slug-based string matching)
    @Column(nullable = false)
    val scope: String,     // e.g. "app", "system", "*"

    @Column(nullable = false)
    val resource: String,  // e.g. "role", "tenant", "*"

    @Column(nullable = false)
    val action: String,    // e.g. "create", "read", "*"

    @Column(nullable = false, updatable = false)
    @CreationTimestamp
    val assignedAt: LocalDateTime?=null,

    @Column(nullable = false)
    @UpdateTimestamp
    val updatedAt: LocalDateTime?=null,
    @Column()
    @LastModifiedBy
    val modifiedBy: String?=null
)

@Embeddable
data class PermissionRoleId(

    @Column(name = "role_id")
    val roleId: Long,
    @Column(name = "permission_id")
    val permissionId: Long,
    @Column(name = "resource_identifier")
    val resourceIdentifier: String

) : Serializable