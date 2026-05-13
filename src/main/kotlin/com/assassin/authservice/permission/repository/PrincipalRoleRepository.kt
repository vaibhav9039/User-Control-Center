package com.assassin.authservice.permission.repository

import com.assassin.authservice.permission.entity.PrincipalRole
import com.assassin.authservice.permission.entity.PrincipalRoleId
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface PrincipalRoleRepository : JpaRepository<PrincipalRole, PrincipalRoleId> {
    @Query("Select pr from PrincipalRole pr where pr.id.principal = :principal")
    fun findAllByPrincipal(@Param("principal") principal: String): List<PrincipalRole>
    
    @Query("Select pr from PrincipalRole pr where pr.role.name = :roleName")
    fun findAllByRoleName(@Param("roleName") roleName: String): List<PrincipalRole>
    
    @Query("""
        SELECT pr FROM PrincipalRole pr
        JOIN FETCH pr.role r
        WHERE pr.id.principal = :principal 
        AND pr.isDeleted = false
    """)
    fun findAllByPrincipalWithRole(@Param("principal") principal: String): List<PrincipalRole>
}