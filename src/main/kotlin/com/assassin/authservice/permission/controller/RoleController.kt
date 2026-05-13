package com.assassin.authservice.permission.controller

import io.swagger.v3.oas.annotations.tags.Tag
import com.assassin.authservice.security.RequiresPermission
import jakarta.validation.Valid
import com.assassin.authservice.permission.dto.principal.PrincipalRoleDto
import com.assassin.authservice.permission.dto.role.CreateRoleBody
import com.assassin.authservice.permission.dto.role.CreateRoleRequest
import com.assassin.authservice.permission.dto.role.RoleDto
import com.assassin.authservice.permission.dto.role.RolePermissionChangeRequest
import com.assassin.authservice.permission.service.RoleService
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping(path = ["/api/v1/tenants/{tenantId}/roles"])
@Tag(name = "Role Management", description = "Manage roles and permissions within a specific tenant")
class RoleController (
    private val roleService: RoleService
){

    @GetMapping
    @RequiresPermission(permissionSlug = "app:role:read")
    fun getAllRoles(@PathVariable tenantId: String): ResponseEntity<List<RoleDto>> {
        val roles=roleService.getRoles(tenantId)
        return ResponseEntity.ok(roles)
    }
    
    @GetMapping("/{roleName}")
    @RequiresPermission(permissionSlug = "app:role:read", resourceIdParam = "roleName")
    fun getRole(
        @PathVariable("roleName") roleName: String,
        @PathVariable tenantId: String
    ): ResponseEntity<RoleDto> {
        val roles=roleService.getRoleByName(roleName, tenantId)
        return ResponseEntity.ok(roles)
    }
    
    @GetMapping("/{roleName}/principals")
    @RequiresPermission(permissionSlug = "app:role:read", resourceIdParam = "roleName")
    fun getPrincipalsForRole(
        @PathVariable("roleName") roleName: String,
        @PathVariable tenantId: String
    ): ResponseEntity<List<PrincipalRoleDto>> {
        val roles=roleService.getPrincipalWithRole(roleName)
        return ResponseEntity.ok(roles)
    }
    
    @PostMapping()
    @RequiresPermission(permissionSlug = "app:role:create")
    fun createRole(
        @PathVariable tenantId: String,
        @Valid @RequestBody body: CreateRoleBody
    ): ResponseEntity<RoleDto> {
        val request = CreateRoleRequest(
            name = body.name,
            description = body.description,
            permissions = body.permissions,
            tenantId = tenantId
        )
        val roleCreated = roleService.createUpdateRole(request)
        return ResponseEntity(roleCreated, HttpStatus.CREATED)
    }
    
    @PutMapping("/{roleName}")
    @RequiresPermission(permissionSlug = "app:role:update", resourceIdParam = "roleName")
    fun updateRole(
        @PathVariable("roleName") roleName: String,
        @PathVariable tenantId: String,
        @Valid @RequestBody permissions :RolePermissionChangeRequest
    ):ResponseEntity<RoleDto>{
        val createRequest=CreateRoleRequest(
            name = roleName,
            permissions =permissions.permission,
            tenantId = tenantId
        )
        val roleCreated=roleService.createUpdateRole(createRequest, isPut = true)
        return ResponseEntity(roleCreated, HttpStatus.OK)
    }
    
    @PatchMapping("/{roleName}/permissions:add")
    @RequiresPermission(permissionSlug = "app:permission:assign", resourceIdParam = "roleName")
    fun addPermissionToRole(
        @PathVariable("roleName") roleName: String,
        @PathVariable tenantId: String,
        @Valid @RequestBody permissions :RolePermissionChangeRequest
    ):ResponseEntity<RoleDto>{
        val role=roleService.addPermissionToRole(roleName, permissions.permission, tenantId);
        return ResponseEntity.ok(role)
    }
    
    @PatchMapping("/{roleName}/permissions:delete")
    @RequiresPermission(permissionSlug = "app:permission:assign", resourceIdParam = "roleName")
    fun deletePermissionFromRole(
        @PathVariable("roleName") roleName: String,
        @PathVariable tenantId: String,
        @Valid @RequestBody permissions : RolePermissionChangeRequest
    ):ResponseEntity<RoleDto>{
        val role=roleService.deletePermissionFromRole(roleName, permissions.permission, tenantId);
        return ResponseEntity.ok(role)
    }

}