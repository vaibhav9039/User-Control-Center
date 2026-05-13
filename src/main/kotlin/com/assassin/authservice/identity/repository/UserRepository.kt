package com.assassin.authservice.identity.repository

import com.assassin.authservice.identity.entity.User
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.util.*

@Repository
interface UserRepository : JpaRepository<User, UUID> {
    fun findByEmail(email: String): User?
    fun existsByEmail(email: String): Boolean
    
    @Query("""
        SELECT u FROM User u
        JOIN UserTenant ut ON u.id = ut.userId
        WHERE ut.tenantId = :tenantId AND ut.isActive = true
    """)
    fun findAllByTenantId(@Param("tenantId") tenantId: String): List<User>
    
    @Query("""
        SELECT u FROM User u
        JOIN UserTenant ut ON u.id = ut.userId
        WHERE u.email = :email AND ut.tenantId = :tenantId AND ut.isActive = true
    """)
    fun findByEmailAndTenantId(
        @Param("email") email: String,
        @Param("tenantId") tenantId: String
    ): User?
}
