package com.assassin.authservice.permission.repository

import com.assassin.authservice.permission.entity.Role
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface RoleRepository : JpaRepository<Role, Long> {
    fun findByNameAndTenantId(name: String, tenantId: String): Role?
    fun findAllByTenantId(tenantId: String): List<Role>
    fun existsByNameAndTenantId(name: String, tenantId: String): Boolean
    fun findRoleByNameInAndTenantId(roles: List<String>, tenantId: String): List<Role>
    
    @Deprecated("Use findByNameAndTenantId")
    fun findByName(name: String): Role? = findByNameAndTenantId(name, "platform")
    
    @Deprecated("Use findRoleByNameInAndTenantId")
    fun findRoleByNameIn(roles: List<String>): List<Role> = findRoleByNameInAndTenantId(roles, "platform")
}