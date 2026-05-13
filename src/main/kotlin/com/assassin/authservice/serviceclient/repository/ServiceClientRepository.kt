package com.assassin.authservice.serviceclient.repository

import com.assassin.authservice.serviceclient.entity.ServiceClient
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
interface ServiceClientRepository : JpaRepository<ServiceClient, UUID> {
    
    fun findByClientId(clientId: String): ServiceClient?
    
    fun existsByClientId(clientId: String): Boolean
    
    fun findAllByTenantId(tenantId: String): List<ServiceClient>
    
    fun findAllByTenantIdAndIsActive(tenantId: String, isActive: Boolean): List<ServiceClient>
    
    fun findAllByIsActive(isActive: Boolean): List<ServiceClient>
    
    fun countByTenantId(tenantId: String): Long
    
    @Query("""
        SELECT sc FROM ServiceClient sc
        WHERE sc.isActive = true
        AND (sc.lastUsedAt IS NULL OR sc.lastUsedAt < CURRENT_TIMESTAMP - :daysInactive DAY)
    """)
    fun findInactiveClients(@Param("daysInactive") daysInactive: Int): List<ServiceClient>
    
    @Query("""
        SELECT sc FROM ServiceClient sc
        WHERE sc.expiresAt IS NOT NULL
        AND sc.expiresAt < CURRENT_TIMESTAMP
        AND sc.isActive = true
    """)
    fun findExpiredClients(): List<ServiceClient>
}
