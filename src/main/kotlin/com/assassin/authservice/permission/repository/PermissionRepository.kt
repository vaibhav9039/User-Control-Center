package com.assassin.authservice.permission.repository

import com.assassin.authservice.permission.entity.Permission
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface PermissionRepository : JpaRepository<Permission, Long> {
    @Query("SELECT p FROM Permission p WHERE p.id = :permissionId AND p.resourceType.name = :resourceTypeName")
    fun findByIdAndResourceTypeName(
        @Param("permissionId") permissionId: Long,
        @Param("resourceTypeName") resourceTypeName: String
    ): Permission?
    
    @Query("SELECT p FROM Permission p WHERE p.name = :permission AND p.resourceType.name = :resourceTypeName")
    fun findByPermissionNameAndResourceTypeName(
        @Param("permission") permission: String,
        @Param("resourceTypeName") resourceTypeName: String
    ): Permission?
    
    @Query("SELECT p FROM Permission p WHERE p.slug = :slug")
    fun findBySlug(@Param("slug") slug: String): Permission?
    
    
    // For wildcard tenant (*): Check global permissions without tenantId filter
    // Uses indexed columns (scope, resource, action) for efficient matching
    // Matches: exact, resource wildcard (*), scope wildcard (*:*), global wildcard (*:*:*)
    @Query("""
        SELECT CASE WHEN COUNT(rp) > 0 THEN true ELSE false END
        FROM PrincipalRole pr
        JOIN pr.role r
        JOIN RolePermission rp ON rp.role.id = r.id
        WHERE pr.id.principal = :principal
          AND (rp.scope = :scope OR rp.scope = '*')
          AND (rp.resource = :resource OR rp.resource = '*')
          AND (rp.action = :action OR rp.action = '*')
          AND r.tenantId = '*'
          AND rp.id.resourceIdentifier = '*'
    """)
    fun hasPermissionForWildcardTenant(
        @Param("principal") principal: String,
        @Param("scope") scope: String,
        @Param("resource") resource: String,
        @Param("action") action: String
    ): Boolean
    
    // For specific tenant: Check with tenantId and resourceIdentifier filters
    // Uses indexed columns (scope, resource, action) for efficient matching
    @Query("""
        SELECT CASE WHEN COUNT(rp) > 0 THEN true ELSE false END
        FROM PrincipalRole pr
        JOIN pr.role r
        JOIN RolePermission rp ON rp.role.id = r.id
        WHERE pr.id.principal = :principal
          AND (rp.scope = :scope OR rp.scope = '*')
          AND (rp.resource = :resource OR rp.resource = '*')
          AND (rp.action = :action OR rp.action = '*')
          AND (r.tenantId = :tenantId OR r.tenantId = '*')
          AND (rp.id.resourceIdentifier = '*' OR rp.id.resourceIdentifier = :resourceId)
    """)
    fun hasPermissionForSpecificTenant(
        @Param("principal") principal: String,
        @Param("scope") scope: String,
        @Param("resource") resource: String,
        @Param("action") action: String,
        @Param("resourceId") resourceId: String?,
        @Param("tenantId") tenantId: String
    ): Boolean
    
    @Query("""
        SELECT DISTINCT p 
        FROM PrincipalRole pr
        JOIN pr.role r
        JOIN RolePermission rp ON rp.role.id = r.id
        JOIN rp.permission p
        WHERE pr.id.principal = :principal
    """)
    fun findAllByPrincipal(@Param("principal") principal: String): List<Permission>

    /**
     * Returns permission slugs for a principal scoped to a specific tenant.
     * Includes roles in the principal's tenant AND roles in the wildcard tenant (*).
     */
    @Query("""
        SELECT DISTINCT p.slug
        FROM PrincipalRole pr
        JOIN pr.role r
        JOIN RolePermission rp ON rp.role.id = r.id
        JOIN rp.permission p
        WHERE pr.id.principal = :principal
          AND (r.tenantId = :tenantId OR r.tenantId = '*')
    """)
    fun findPermissionSlugsByPrincipalAndTenant(
        @Param("principal") principal: String,
        @Param("tenantId") tenantId: String
    ): List<String>
}

// Extension function for permission checking — accepts decomposed parts  
fun PermissionRepository.hasPermission(
    principal: String,
    scope: String,
    resource: String,
    action: String,
    resourceId: String?,
    tenantId: String
): Boolean {
    return if (tenantId == "*") {
        hasPermissionForWildcardTenant(principal, scope, resource, action)
    } else {
        hasPermissionForSpecificTenant(principal, scope, resource, action, resourceId, tenantId)
    }
}