package com.assassin.authservice.identity.repository

import com.assassin.authservice.identity.entity.Tenant
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface TenantRepository : JpaRepository<Tenant, String> {
    fun findByName(name: String): Tenant?
    fun findByIsSystemTrue(): List<Tenant>
    fun findByIsActiveTrue(): List<Tenant>
    fun existsByName(name: String): Boolean
}
