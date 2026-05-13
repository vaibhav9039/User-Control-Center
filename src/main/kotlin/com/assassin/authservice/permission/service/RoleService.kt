package com.assassin.authservice.permission.service

import jakarta.transaction.Transactional
import com.assassin.authservice.config.exception.BadRequestException
import com.assassin.authservice.config.exception.ResourceAlreadyExistsException
import com.assassin.authservice.config.exception.ResourceNotFoundException
import com.assassin.authservice.permission.dto.principal.PrincipalRoleDto
import com.assassin.authservice.permission.dto.role.CreateRoleRequest
import com.assassin.authservice.permission.dto.role.ResourcePermissionIdentifierDto
import com.assassin.authservice.permission.dto.role.RoleDto
import com.assassin.authservice.permission.entity.PermissionRoleId
import com.assassin.authservice.permission.entity.Role
import com.assassin.authservice.permission.entity.RolePermission
import com.assassin.authservice.permission.dto.role.toRole
import com.assassin.authservice.permission.dto.role.toRoleDto
import com.assassin.authservice.permission.repository.PrincipalRoleRepository
import com.assassin.authservice.permission.repository.ResourceTypeRepository
import com.assassin.authservice.permission.repository.RolePermissionRepository
import com.assassin.authservice.permission.repository.RoleRepository
import org.springframework.stereotype.Service

@Service
@Transactional
class RoleService (
    private val roleRepository: RoleRepository,
    private val rolePermissionRepository: RolePermissionRepository,
    private val resourceRepository: ResourceTypeRepository,
    private val principalRoleRepository: PrincipalRoleRepository,
){

    fun createUpdateRole(createRoleRequest: CreateRoleRequest,isPut:Boolean=false):RoleDto {
        lateinit var roleEntity: Role;
        if(isPut){
            roleEntity= roleRepository.findByNameAndTenantId(createRoleRequest.name, createRoleRequest.tenantId)?:throw ResourceNotFoundException("Role", "${createRoleRequest.name} in tenant ${createRoleRequest.tenantId}")
            rolePermissionRepository.deleteRolePermissionByRoleName(createRoleRequest.name)
        }else {
            roleEntity = createRoleRequest.toRole()
            roleRepository.findByNameAndTenantId(createRoleRequest.name, createRoleRequest.tenantId)?.let {
                throw ResourceAlreadyExistsException("Role", "${createRoleRequest.name} in tenant ${createRoleRequest.tenantId}")
            }
            roleEntity = roleRepository.save(roleEntity)
        }
        var rolePermissions:List<RolePermission>?=null;
        if(createRoleRequest.permissions!=null){
            rolePermissions= addPermissionToRole(roleEntity,createRoleRequest.permissions)
        }
        val mappedRole=roleEntity.toRoleDto(rolePermissions)
        return mappedRole;
    }
    fun addPermissionToRole(roleName: String, permissions: List<ResourcePermissionIdentifierDto>, tenantId: String): RoleDto {
        val roleEntity= roleRepository.findByNameAndTenantId(roleName, tenantId)?:throw ResourceNotFoundException("Role", "$roleName in tenant $tenantId")
        addPermissionToRole(roleEntity, permissions)
        val rolePermissions=rolePermissionRepository.findRolePermissionByRoleName(roleName)
        val mappedRole=roleEntity.toRoleDto(rolePermissions)
        return mappedRole;

    }

    fun deletePermissionFromRole(roleName: String, permissionsToRemove: List<ResourcePermissionIdentifierDto>, tenantId: String): RoleDto {
        val roleEntity= roleRepository.findByNameAndTenantId(roleName, tenantId)?:throw ResourceNotFoundException("Role", "$roleName in tenant $tenantId")
        permissionsToRemove.forEach {
            rolePermissionRepository.deleteRolePermissionByRoleNameAndResourceTypeAndPermissionAndResourceIdentifier(
                roleName=roleEntity.name,
                resourceIdentifier = it.resourceIdentifier?:"*",
                resourceType = it.resourceType,
                permissionIdentifier = it.permissionName

            )

        }
        val rolePermissions=rolePermissionRepository.findRolePermissionByRoleName(roleName)
        val mappedRole=roleEntity.toRoleDto(rolePermissions)
        return mappedRole;

    }

    fun getRoleByName(roleName: String, tenantId: String): RoleDto {
        val  roleEntity= roleRepository.findByNameAndTenantId(roleName, tenantId)?:throw ResourceNotFoundException("Role", "$roleName in tenant $tenantId")
        val rolePermission=rolePermissionRepository.findRolePermissionByRoleName(roleName)
        return roleEntity.toRoleDto(rolePermission)
    }
    fun getRoles(): List<RoleDto> {
        val roles = roleRepository.findAll()
        if (roles.isEmpty()) return emptyList()
        
        val roleIds = roles.map { it.id }
        val allPermissions = rolePermissionRepository.findAllByRoleIdsWithPermissions(roleIds)
        val permissionsByRoleId = allPermissions.groupBy { it.role.id }
        
        return roles.map { role ->
            role.toRoleDto(permissionsByRoleId[role.id] ?: emptyList())
        }
    }
    
    fun getRoles(tenantId: String): List<RoleDto> {
        val roles = roleRepository.findAllByTenantId(tenantId)
        if (roles.isEmpty()) return emptyList()
        
        val roleIds = roles.map { it.id }
        val allPermissions = rolePermissionRepository.findAllByRoleIdsWithPermissions(roleIds)
        val permissionsByRoleId = allPermissions.groupBy { it.role.id }
        
        return roles.map { role ->
            role.toRoleDto(permissionsByRoleId[role.id] ?: emptyList())
        }
    }
    fun getPrincipalWithRole(roleName: String): List<PrincipalRoleDto> {
        return principalRoleRepository.findAllByRoleName(roleName)
            .map {
                PrincipalRoleDto(
                    principal = it.id.principal,

                )
            }
    }
    private fun addPermissionToRole(role: Role,rolePermission: List<ResourcePermissionIdentifierDto>): MutableList<RolePermission> {
        val rolePermissionMapped= rolePermission.map { request ->
          
            val resourceType = if (request.scope != null) {
                resourceRepository.findResourceTypeByNameAndScope(request.resourceType, request.scope)
                    ?: throw ResourceNotFoundException(
                        "ResourceType",
                        "${request.scope}:${request.resourceType}"
                    )
            } else {
                val resourceTypeNames = listOf(request.resourceType)
                val resourceTypes = resourceRepository.findResourceTypeByNameIn(resourceTypeNames)
                resourceTypes.find { it.name == request.resourceType }
                    ?: throw ResourceNotFoundException(
                        "ResourceType",
                        request.resourceType
                    )
            }

            val permission = resourceType.permissions.find { it.name == request.permissionName }
                ?: throw BadRequestException("Permission not valid for resource type: ${request.permissionName}")

            val resourceIdentifierStr = request.resourceIdentifier ?: "*"

            RolePermission(
                role = role,
                permission = permission,
                scope = resourceType.scope.lowercase(),
                resource = resourceType.name.lowercase(),
                action = permission.name.lowercase(),
                id = PermissionRoleId(
                    permissionId = permission.id,
                    roleId = role.id,
                    resourceIdentifier = resourceIdentifierStr
                )

            )
        }
        rolePermissionRepository.saveAll(rolePermissionMapped)
        return rolePermissionMapped.toMutableList();
    }


}