package com.assassin.authservice.permission.entity

import jakarta.persistence.*
import org.springframework.data.annotation.LastModifiedBy
import org.hibernate.annotations.CreationTimestamp
import org.hibernate.annotations.UpdateTimestamp
import java.time.LocalDateTime
import java.util.*

@Entity
@Table(name = "resource_types",
    uniqueConstraints = [
        UniqueConstraint(columnNames = ["name", "scope"])
    ]
)
class ResourceType (
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    val id: Long= 0 ,

    @Column(nullable = false)
    val name: String,

    @Column()
    var description: String?,

    @Column(nullable = false)
    val scope: String, // "system" or "app" - determines permission boundary
    @OneToMany(mappedBy = "resourceType", cascade = [CascadeType.ALL], orphanRemoval = true)
    val permissions: MutableList<Permission> = mutableListOf(),

    @Column(nullable = false, updatable = false)
    @CreationTimestamp
    val createdAt: LocalDateTime?=null ,

    @Column(nullable = false)
    var isDeleted: Boolean = false,

    @Column(nullable = false)
    @UpdateTimestamp
    val updatedAt: LocalDateTime?=null,
    @Column()
    @LastModifiedBy
    val modifiedBy: String?=null



)