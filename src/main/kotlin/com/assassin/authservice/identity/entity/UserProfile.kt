package com.assassin.authservice.identity.entity

import jakarta.persistence.*
import java.util.UUID

@Entity
@Table(name = "user_profiles")
class UserProfile(
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    var id: UUID = UUID.randomUUID(),

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    val user: User,

    @Column(name = "first_name")
    val firstName: String?,

    @Column(name = "last_name")
    val lastName: String?,

    @Column(name = "phone_number")
    val phoneNumber: String? = null,

    @Column(name = "address")
    val address: String? = null
)
