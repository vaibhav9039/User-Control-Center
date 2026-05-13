package com.assassin.authservice.permission.entity

import jakarta.persistence.*
import jakarta.persistence.CascadeType
import jakarta.persistence.Table
import org.hibernate.annotations.*
import org.springframework.data.annotation.LastModifiedBy
import java.time.LocalDateTime

@Entity
@Table(name = "permissions",
    uniqueConstraints = [
        UniqueConstraint(columnNames = ["slug"])
    ]
    )
class Permission (
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    val id: Long= 0 ,

    @Column(nullable = false)
    val name: String,

    @Column()
    var description: String?,



    @ManyToOne(fetch = FetchType.LAZY )
    @JoinColumn(name = "resource_type_id", nullable = false,)
    val resourceType: ResourceType,

    @Column(nullable = false, updatable = false)
    @CreationTimestamp
    val createdAt: LocalDateTime?=null ,


    @Column(nullable = false)
    @UpdateTimestamp
    val updatedAt: LocalDateTime?=null,
    @Column()
    @LastModifiedBy
    val modifiedBy: String?=null

){
    @Column(unique = true, nullable = false)
    val slug: String="${resourceType.scope.lowercase()}:${resourceType.name.lowercase()}:${name.lowercase()}"
}