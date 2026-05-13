package com.assassin.authservice.permission.service

import jakarta.transaction.Transactional
import com.assassin.authservice.config.exception.*
import com.assassin.authservice.permission.dto.resource.*
import com.assassin.authservice.permission.repository.*
import org.springframework.stereotype.Service

@Service
@Transactional
class ResourceService(
    private val resourceTypeRepository: ResourceTypeRepository,
    private val permissionRepository: PermissionRepository,
    private val rolePermissionRepository: RolePermissionRepository,
) {

    fun createResourceType( resourceType: CreateResourceRequest): ResourceDto {
        resourceTypeRepository.findResourceTypeByNameAndScope(resourceType.name, resourceType.scope)
            ?.let {
                throw ResourceAlreadyExistsException("Resource", "${resourceType.scope}:${resourceType.name}")
            };
        var setOfPermissions= mutableSetOf<String>();
        resourceType.permissions?.map { it.name }?.any { !setOfPermissions.add(it) }
            ?.let { if(it) throw BadRequestException("Duplicate permission exists") }
        val newResource=resourceType.toResourceTypeEntity();

        val createdResource=resourceTypeRepository.save(newResource);
        return createdResource.toResourceDto()
    }
    fun getResourceType(resourceName: String):ResourceDto{
        val foundResource=resourceTypeRepository.findResourceTypeByName(resourceName)
            ?:throw ResourceNotFoundException("Resource", resourceName)
        return foundResource.toResourceDto()
    }
    fun getResourceTypes():List<ResourceDto>{
        val foundResource=resourceTypeRepository.findAll()

        return foundResource.map { it.toResourceDto() }
    }

    fun updateResourceDescription(resourceName: String, updateDescriptionDto: UpdateDescriptionDto): ResourceDto {
        val foundResource=resourceTypeRepository.findResourceTypeByName(resourceName)
            ?:throw ResourceNotFoundException("Resource", resourceName)
        foundResource.description=updateDescriptionDto.description;
        val updatedResource=resourceTypeRepository.save(foundResource);
        return updatedResource.toResourceDto()
    }

    fun addPermissionToResource(resourceName: String, permissionDto: AddPermissionRequest): PermissionDto {
        val foundResource=resourceTypeRepository.findResourceTypeByName(resourceName)
            ?:throw ResourceNotFoundException("Resource", resourceName)
        permissionRepository.findByPermissionNameAndResourceTypeName(permissionDto.name, resourceName)
            ?.let {
                throw ResourceAlreadyExistsException("Permission", "${permissionDto.name} in resource $resourceName")
            }
        
        // Slug is auto-generated in toPermission()
        val permissionToAdd=permissionDto.toPermission(foundResource);
        foundResource.permissions.add(permissionToAdd);
        resourceTypeRepository.save(foundResource)
        return permissionToAdd.toPermissionDto()
    }

    fun updatePermissionDescription( resourceName: String,permissionName: String,updateDescriptionDto: UpdateDescriptionDto): PermissionDto {
       val foundPermission= permissionRepository.findByPermissionNameAndResourceTypeName(permissionName, resourceName)
            ?:throw ResourceNotFoundException("Permission", "$permissionName in resource $resourceName")

        foundPermission.description=updateDescriptionDto.description;
        val updatedPermission=permissionRepository.save(foundPermission);
        return updatedPermission.toPermissionDto()
    }
    fun deletePermission( resourceName: String,permissionName: String) {
        val foundPermission= permissionRepository.findByPermissionNameAndResourceTypeName(permissionName, resourceName)
            ?:throw ResourceNotFoundException("Permission", "$permissionName in resource $resourceName")
        val foundRolePermission=rolePermissionRepository.findRolePermissionByResourceTypeNameAndPermissionName(resourceName,foundPermission.name)
        if(foundRolePermission.isNotEmpty()){
            throw BusinessRuleException("Permission $permissionName is assigned to roles: ${foundRolePermission.joinToString(",")}")
        }

        permissionRepository.delete(foundPermission);
    }
}