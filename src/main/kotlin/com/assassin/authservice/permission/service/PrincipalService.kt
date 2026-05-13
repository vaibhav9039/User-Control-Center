package com.assassin.authservice.permission.service

import com.assassin.authservice.config.exception.ResourceNotFoundException
import com.assassin.authservice.identity.repository.UserRepository
import com.assassin.authservice.permission.dto.resource.PermissionDetailDto
import com.assassin.authservice.permission.dto.resource.PermissionDto
import com.assassin.authservice.permission.dto.resource.PrincipalRolePermissionsDto
import com.assassin.authservice.permission.dto.role.RoleDto
import com.assassin.authservice.permission.entity.*
import com.assassin.authservice.permission.dto.resource.toPermissionDto
import com.assassin.authservice.permission.repository.*
import com.assassin.authservice.serviceclient.repository.ServiceClientRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.jvm.optionals.getOrNull

@Service
@Transactional(readOnly = true)
class PrincipalService(
    private val principalRoleRepository: PrincipalRoleRepository,
    private val rolePermissionRepository: RolePermissionRepository,
    private val roleRepository: RoleRepository,
    private val roleService: RoleService,
    private val permissionRepository: PermissionRepository,
    private val userRepository: UserRepository,
    private val serviceClientRepository: ServiceClientRepository
){
    @Transactional
    fun addPrincipalToRole(principal:String,roleName:String, tenantId:String){
        val principalType = detectPrincipalType(principal)
        
        val role=roleRepository.findByNameAndTenantId(roleName, tenantId)?:throw ResourceNotFoundException("Role", "$roleName in tenant $tenantId")
        val principalRole= PrincipalRole(
            id = PrincipalRoleId(
                principal = principal,
                roleId = role.id
            ),
            principalType = principalType,
            role = role
        )
        principalRoleRepository.save(principalRole)
    }
    
    private fun detectPrincipalType(principalId: String): PrincipalType {
        val existsAsUser = try {
            userRepository.existsById(UUID.fromString(principalId))
        } catch (e: IllegalArgumentException) {
            false
        }
        
        if (existsAsUser) {
            return PrincipalType.USER
        }
        
        val existsAsServiceClient = try {
            serviceClientRepository.existsById(UUID.fromString(principalId))
        } catch (e: IllegalArgumentException) {
            false
        }
        
        if (existsAsServiceClient) {
            return PrincipalType.SERVICE_CLIENT
        }
        
        throw ResourceNotFoundException(
            "Principal",
            principalId
        )
    }
    
    @Transactional
    fun removePrincipalFromRole(principal:String,roleName:String, tenantId:String){
        val role=roleRepository.findByNameAndTenantId(roleName, tenantId)
            ?:throw ResourceNotFoundException("Role", "$roleName in tenant $tenantId")
        principalRoleRepository.deleteById(PrincipalRoleId(principal, role.id))
    }

    fun getRoleForPrincipal(principal: String): List<RoleDto> {
        val roleForPrincipal=principalRoleRepository.findAllByPrincipal(principal);
        return roleForPrincipal.map {
            // Get tenantId from the role entity itself since a principal can have roles across multiple tenants
            roleService.getRoleByName(it.role.name, it.role.tenantId)
        }
    }
    
    
    fun getPrincipalPermissions(principal: String): List<PermissionDto> {
        return permissionRepository.findAllByPrincipal(principal)
            .map { it.toPermissionDto() }
    }
  
    fun getPermissionForPrincipalAndResourceType(principal: String, resourceType: String): List<PermissionDto> {
        return permissionRepository.findAllByPrincipal(principal)
            .filter { it.resourceType.name == resourceType }
            .map { it.toPermissionDto() }
    }
    
    fun hasPermission(
        principal: String,
        scope: String,
        resource: String,
        action: String,
        resourceIdentifier: String,
        tenantId: String
    ): Boolean {
        return permissionRepository.hasPermission(
            principal, scope.lowercase(), resource.lowercase(), action.lowercase(), resourceIdentifier, tenantId
        )
    }
    
   
    fun getPrincipalPermissionsGroupedByRole(principal: String): List<PrincipalRolePermissionsDto> {
        val principalRoles = principalRoleRepository.findAllByPrincipalWithRole(principal)
        
        if (principalRoles.isEmpty()) {
            return emptyList()
        }
        
        val roleIds = principalRoles.map { it.role.id }
        
        val rolePermissions = rolePermissionRepository.findAllByRoleIdsWithPermissions(roleIds)
        
        val permissionsByRole = rolePermissions.groupBy { it.role.id }
        
        return principalRoles.map { principalRole ->
            val role = principalRole.role
            val permissions = permissionsByRole[role.id]?.map { rp ->
                PermissionDetailDto(
                    slug = rp.permission.slug,
                    scope = rp.scope,
                    resourceType = rp.resource,
                    action = rp.action,
                    resourceIdentifier = rp.id.resourceIdentifier,
                    description = rp.permission.description
                )
            } ?: emptyList()
            
            PrincipalRolePermissionsDto(
                roleName = role.name,
                roleDescription = role.description,
                tenantId = role.tenantId,
                grantedAt = principalRole.joinedAt!!,
                permissions = permissions
            )
        }
    }

    fun getPrincipalPermissionsGroupedByRole(principal: String, resourceType: String): List<PrincipalRolePermissionsDto> {
        return getPrincipalPermissionsGroupedByRole(principal)
            .map { rolePerms ->
                rolePerms.copy(
                    permissions = rolePerms.permissions.filter { it.resourceType == resourceType }
                )
            }
            .filter { it.permissions.isNotEmpty() } 
    }


}