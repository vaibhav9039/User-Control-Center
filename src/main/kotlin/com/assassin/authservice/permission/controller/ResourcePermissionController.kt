package com.assassin.authservice.permission.controller

import io.swagger.v3.oas.annotations.tags.Tag
import com.assassin.authservice.security.RequiresPermission
import jakarta.validation.Valid
import com.assassin.authservice.permission.dto.resource.*
import com.assassin.authservice.permission.service.ResourceService
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/v1/resource-types")
@Tag(name = "Resource Types", description = "Manage resource types and their available permissions")
class ResourcePermissionController(
    private val resourceService: ResourceService
) {

    @GetMapping()
    @RequiresPermission(permissionSlug = "system:resource_type:read")
    fun getAllResourceTypes(): ResponseEntity<List<ResourceDto>> {
        val resourceTypes = resourceService.getResourceTypes()
        return ResponseEntity.ok(resourceTypes)
    }
    
    @GetMapping("/{resource_type}")
    @RequiresPermission(permissionSlug = "system:resource_type:read")
    fun getResourceType(@PathVariable("resource_type") resourceType: String): ResponseEntity<ResourceDto> {
        val resourceTypeFound = resourceService.getResourceType(resourceType)
        return ResponseEntity.ok(resourceTypeFound)
    }
    
    @PostMapping()
    @RequiresPermission(permissionSlug = "system:resource_type:create")
    fun createResource(@Valid @RequestBody resourceDto: CreateResourceRequest): ResponseEntity<ResourceDto> {
        val createdResource=resourceService.createResourceType(resourceDto);
        return ResponseEntity( createdResource,HttpStatus.CREATED)
    }
    
    @PatchMapping("/{resource_type}")
    @RequiresPermission(permissionSlug = "system:resource_type:update")
    fun updateResourceType(@PathVariable("resource_type") resourceType: String,@Valid @RequestBody updateDescriptionDto: UpdateDescriptionDto): ResponseEntity<ResourceDto> {
        val updatedResourceType=resourceService.updateResourceDescription(resourceType,updateDescriptionDto);
        return ResponseEntity.ok(updatedResourceType)
    }
    
    @PostMapping("/{resource_type}/permissions")
    @RequiresPermission(permissionSlug = "system:resource_type:create")
    fun addPermission(@PathVariable("resource_type") resourceType: String,@Valid  @RequestBody addPermissionRequest: AddPermissionRequest): ResponseEntity<PermissionDto> {
        val createdPermission=resourceService.addPermissionToResource(resourceType,addPermissionRequest);
        return ResponseEntity(createdPermission,HttpStatus.CREATED)
    }
    
    @PatchMapping("/{resource_type}/permissions/{permissionName}")
    @RequiresPermission(permissionSlug = "system:resource_type:update")
    fun updatePermission(
        @PathVariable("resource_type") resourceType: String,
        @PathVariable("permissionName") permissionName: String,
        @Valid @RequestBody updateDescriptionDto: UpdateDescriptionDto
    ): ResponseEntity<PermissionDto> {
        val updatedResourceType=resourceService.updatePermissionDescription(resourceType,permissionName,updateDescriptionDto);
        return ResponseEntity.ok(updatedResourceType)
    }
    
    @DeleteMapping("/{resource_type}/permissions/{permissionName}")
    @RequiresPermission(permissionSlug = "system:resource_type:delete")
    fun deletePermission(
        @PathVariable("resource_type") resourceType: String,
        @PathVariable("permissionName") permissionName: String
    ): ResponseEntity<PermissionDto> {
        resourceService.deletePermission(resourceType,permissionName)
        return ResponseEntity.noContent().build()
    }
}