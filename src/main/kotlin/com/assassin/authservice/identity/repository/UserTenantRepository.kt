package com.assassin.authservice.identity.repository

import com.assassin.authservice.identity.entity.UserTenant
import com.assassin.authservice.identity.entity.UserTenantId
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.*

@Repository
interface UserTenantRepository : JpaRepository<UserTenant, UserTenantId> {
    
    @Query("SELECT ut FROM UserTenant ut WHERE ut.userId = :userId AND ut.isActive = true")
    fun findActiveTenantsForUser(@Param("userId") userId: UUID): List<UserTenant>
    
    @Query("SELECT ut FROM UserTenant ut WHERE ut.tenantId = :tenantId AND ut.isActive = true")
    fun findActiveUsersInTenant(@Param("tenantId") tenantId: String): List<UserTenant>
    
    @Query("SELECT ut FROM UserTenant ut WHERE ut.userId = :userId AND ut.tenantId = :tenantId")
    fun findByUserIdAndTenantId(
        @Param("userId") userId: UUID,
        @Param("tenantId") tenantId: String
    ): UserTenant?
    
    @Query("""
        SELECT CASE WHEN COUNT(ut) > 0 THEN true ELSE false END
        FROM UserTenant ut
        WHERE ut.userId = :userId AND ut.tenantId = :tenantId AND ut.isActive = true
    """)
    fun isUserInTenant(
        @Param("userId") userId: UUID,
        @Param("tenantId") tenantId: String
    ): Boolean

    @Transactional
    @Modifying
    @Query("DELETE FROM UserTenant ut WHERE ut.userId = :userId AND ut.tenantId = :tenantId")
    fun deleteByUserIdAndTenantId(
        @Param("userId") userId: UUID,
        @Param("tenantId") tenantId: String
    )
}
