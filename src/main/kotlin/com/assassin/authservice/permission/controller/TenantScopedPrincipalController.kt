package com.assassin.authservice.permission.controller

import io.swagger.v3.oas.annotations.tags.Tag
import com.assassin.authservice.security.RequiresPermission
import com.assassin.authservice.permission.dto.resource.PrincipalRolePermissionsDto
import com.assassin.authservice.permission.dto.role.RoleDto
import com.assassin.authservice.permission.service.PrincipalService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*


@RestController
@RequestMapping(path = ["/api/v1/tenants/{tenantId}/principals"])
@Tag(name = "Principal Management", description = "Manage user and service client role assignments and permissions within a tenant")
class TenantScopedPrincipalController(
    private val principalService: PrincipalService,
) {

    @PostMapping("/{principal}/role/{roleName}:add")
    @RequiresPermission(permissionSlug = "app:role:assign", resourceIdParam = "roleName")
    fun addPrincipalToRole(
        @PathVariable("principal") principal: String,
        @PathVariable("roleName") roleName: String,
        @PathVariable tenantId: String
    ): ResponseEntity<Void> {
        principalService.addPrincipalToRole(principal , roleName, tenantId )
        return ResponseEntity.ok().build()
    }
    
    @PostMapping("/{principal}/role/{roleName}:remove")
    @RequiresPermission(permissionSlug = "app:role:assign", resourceIdParam = "roleName")
    fun removePrincipalFromRole(
        @PathVariable("principal") principal: String,
        @PathVariable("roleName") roleName: String,
        @PathVariable tenantId: String
    ): ResponseEntity<Void> {
        principalService.removePrincipalFromRole(principal , roleName, tenantId )
        return ResponseEntity.ok().build()
    }
    
    @GetMapping("/{principal}/roles")
    @RequiresPermission(permissionSlug = "app:role:read", resourceIdParam = "principal")
    fun getRolesForPrincipal(
        @PathVariable("principal") principal: String,
        @PathVariable tenantId: String
    ): ResponseEntity<Collection<RoleDto>> {
        val roles=principalService.getRoleForPrincipal(principal)
        return ResponseEntity.ok().body(roles)
    }
    
    @GetMapping("/{principal}/permissions")
    @RequiresPermission(permissionSlug = "app:permission:read", resourceIdParam = "principal")
    fun getPrincipalPermissions(
        @PathVariable("principal") principal: String,
        @PathVariable tenantId: String
    ): ResponseEntity<List<PrincipalRolePermissionsDto>> {
        val permission=principalService.getPrincipalPermissionsGroupedByRole(principal)
        return ResponseEntity.ok(permission);
    }
    
    @GetMapping("/{principal}/permissions/resourceType/{resourceType}")
    @RequiresPermission(permissionSlug = "app:permission:read", resourceIdParam = "principal")
    fun getPrincipalPermissionForResourceType(
        @PathVariable("principal") principal: String,
        @PathVariable("resourceType") resourceType: String,
        @PathVariable tenantId: String
    ): ResponseEntity<List<PrincipalRolePermissionsDto>> {
        val permission=principalService.getPrincipalPermissionsGroupedByRole(principal, resourceType)
        return ResponseEntity.ok(permission);
    }
    
    /**
     * Check if principal has a specific permission
     * @param principal The principal (user email/ID) to check
     * @param scope Permission scope (e.g., "app", "system")
     * @param resource Resource type (e.g., "role", "tenant")
     * @param action Action (e.g., "create", "read")
     * @param resourceId Resource identifier (defaults to "*")
     * @param tenantId Tenant ID from path
     * @return {"hasPermission": true/false}
     */
    @GetMapping("/{principal}/permissions/check")
    @RequiresPermission(permissionSlug = "app:permission:read", resourceIdParam = "principal")
    fun checkPrincipalPermission(
        @PathVariable("principal") principal: String,
        @RequestParam scope: String,
        @RequestParam resource: String,
        @RequestParam action: String,
        @RequestParam(defaultValue = "*") resourceId: String,
        @PathVariable tenantId: String
    ): ResponseEntity<Map<String, Boolean>> {
        val hasPermission = principalService.hasPermission(
            principal = principal,
            scope = scope,
            resource = resource,
            action = action,
            resourceIdentifier = resourceId,
            tenantId = tenantId
        )
        return ResponseEntity.ok(mapOf("hasPermission" to hasPermission))
    }
    
    /**
     * Query permissions with flexible filters
     * @param principal The principal (user email/ID) to check
     * @param scope Optional scope filter (e.g., "app", "system")
     * @param resourceType Optional resource type filter (e.g., "ROLE", "TENANT")
     * @param action Optional action filter (e.g., "CREATE", "READ")
     * @param resourceId Optional resource identifier filter
     * @param tenantId Tenant ID from path
     * @return List of matching permissions grouped by role
     */
    @GetMapping("/{principal}/permissions/query")
    @RequiresPermission(permissionSlug = "app:permission:read", resourceIdParam = "principal")
    fun queryPrincipalPermissions(
        @PathVariable("principal") principal: String,
        @RequestParam(required = false) scope: String?,
        @RequestParam(required = false) resourceType: String?,
        @RequestParam(required = false) action: String?,
        @RequestParam(required = false) resourceId: String?,
        @PathVariable tenantId: String
    ): ResponseEntity<List<PrincipalRolePermissionsDto>> {
        // Get all permissions for the principal
        val allPermissions = principalService.getPrincipalPermissionsGroupedByRole(principal)
            .filter { it.tenantId == tenantId || it.tenantId == "*" }
        
        // Filter based on query parameters
        val filtered = allPermissions.map { rolePerms ->
            val filteredPerms = rolePerms.permissions.filter { perm ->
                (scope == null || perm.scope == scope) &&
                (resourceType == null || perm.resourceType == resourceType || perm.resourceType == "*") &&
                (action == null || perm.action == action || perm.action == "*") &&
                (resourceId == null || perm.resourceIdentifier == resourceId || perm.resourceIdentifier == "*")
            }
            
            PrincipalRolePermissionsDto(
                roleName = rolePerms.roleName,
                roleDescription = rolePerms.roleDescription,
                tenantId = rolePerms.tenantId,
                grantedAt = rolePerms.grantedAt,
                permissions = filteredPerms
            )
        }.filter { it.permissions.isNotEmpty() }
        
        return ResponseEntity.ok(filtered)
    }

}
