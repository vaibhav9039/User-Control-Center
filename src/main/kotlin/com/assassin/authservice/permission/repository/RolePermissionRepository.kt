package com.assassin.authservice.permission.repository

import jakarta.transaction.Transactional
import com.assassin.authservice.permission.entity.PermissionRoleId
import com.assassin.authservice.permission.entity.RolePermission
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface RolePermissionRepository : JpaRepository<RolePermission, PermissionRoleId> {
    @Query("Select r from RolePermission r where r.role.name = :roleName")
    fun findRolePermissionByRoleName( @Param("roleName")  roleName: String): List<RolePermission>
    @Query("Select r.role.name from RolePermission r where r.permission.resourceType.name = :resourceType and r.permission.name=:permissionName")
    fun findRolePermissionByResourceTypeNameAndPermissionName( @Param("resourceType")  resourceType: String, @Param("permissionName")  permissionName: String): List<String>
    @Query("Select r.role.name from RolePermission r where r.permission.resourceType.name = :resourceType and r.id.resourceIdentifier=:resourceIdentifier")
    fun findRolePermissionByResourceTypeNameAndResourceIdentifier( @Param("resourceType")  resourceType: String, @Param("resourceIdentifier")  resourceIdentifier: String): List<String>

    @Query("Select r from RolePermission r where r.permission.resourceType.name = :resourceType and r.role.name=:roleName")
    fun findRolePermissionByResourceTypeNameAndRoleName(@Param("resourceType")  resourceType: String, @Param("roleName")  roleName: String): List<RolePermission>
    @Query("Select r from RolePermission r where r.permission.resourceType.name = :resourceType and r.role.name=:roleName and r.id.resourceIdentifier=:resourceIdentifier")
    fun findRolePermissionByResourceTypeNameAndRoleNameAndResourceIdentifier(@Param("resourceType")  resourceType: String, @Param("roleName")  roleName: String, @Param("resourceIdentifier")  resourceIdentifier: String): List<RolePermission>

    @Modifying
    @Transactional
    @Query("Delete from RolePermission r where r.role.name = :roleName")
    fun deleteRolePermissionByRoleName(@Param("roleName")  roleName: String)
    @Modifying
    @Transactional
    @Query("Delete from RolePermission r where r.role.name = :roleName and r.permission.name= :permission and r.id.resourceIdentifier= :resourceIdentifier and r.permission.resourceType.name=:resourceType")
    fun deleteRolePermissionByRoleNameAndResourceTypeAndPermissionAndResourceIdentifier(
        @Param("roleName") roleName: String,
        @Param("resourceType") resourceType: String,
        @Param("resourceIdentifier") resourceIdentifier: String,
        @Param("permission") permissionIdentifier: String)
    
    @Query("""
        SELECT rp FROM RolePermission rp
        JOIN FETCH rp.permission p
        JOIN FETCH p.resourceType rt
        WHERE rp.role.id IN :roleIds
    """)
    fun findAllByRoleIdsWithPermissions(@Param("roleIds") roleIds: List<Long>): List<RolePermission>
}