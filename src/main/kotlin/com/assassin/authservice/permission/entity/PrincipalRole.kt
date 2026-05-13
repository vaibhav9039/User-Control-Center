package com.assassin.authservice.permission.entity

import jakarta.persistence.*
import jakarta.persistence.CascadeType
import jakarta.persistence.Table
import org.springframework.data.annotation.LastModifiedBy
import org.hibernate.annotations.*

import java.io.Serializable
import java.time.LocalDateTime

@Entity
@Table(name = "principal_Roles")
class PrincipalRole (
    @EmbeddedId
    val id: PrincipalRoleId,

    @Enumerated(EnumType.STRING)
    @Column(name = "principal_type", nullable = false)
    val principalType: PrincipalType,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "role_id", nullable = false)
    @MapsId("roleId")
    val role: Role,

    @Column(nullable = false, updatable = false)
    @CreationTimestamp
    val joinedAt: LocalDateTime?=null ,

    @Column(nullable = false)
    var isDeleted: Boolean = false,

    @Column(nullable = false)
    @UpdateTimestamp
    val updatedAt: LocalDateTime?=null,
    @Column()
    @LastModifiedBy
    val modifiedBy: String?=null

    )

@Embeddable
 data class PrincipalRoleId(
    @Column(nullable = false)
    val principal: String,

    @Column(name = "role_id")
    val roleId: Long
) : Serializable