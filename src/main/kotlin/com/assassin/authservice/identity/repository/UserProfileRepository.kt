package com.assassin.authservice.identity.repository

import com.assassin.authservice.identity.entity.User
import com.assassin.authservice.identity.entity.UserProfile
import org.springframework.data.jpa.repository.JpaRepository
import java.util.*

interface UserProfileRepository : JpaRepository<UserProfile, UUID> {
    fun findUserProfileByUser(user: User): UserProfile?
}