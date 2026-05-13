package com.assassin.authservice.permission.controller

import io.swagger.v3.oas.annotations.tags.Tag
import com.assassin.authservice.permission.dto.resource.PrincipalRolePermissionsDto
import com.assassin.authservice.permission.dto.role.RoleDto
import com.assassin.authservice.permission.service.PrincipalService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*


@RestController
@RequestMapping(path = ["/api/v1/tenants/{tenantId}/me"])
@Tag(name = "My Tenant Permissions", description = "View current user's roles and permissions within a specific tenant")
class CurrentPrincipalController(
    private val principalService: PrincipalService,
) {
    
    @GetMapping("/roles")
    fun getMyRolesInTenant(
        @PathVariable tenantId: String,
        @RequestAttribute("userId") principal: String
    ): ResponseEntity<Collection<RoleDto>> {
        val roles = principalService.getRoleForPrincipal(principal)
            .filter { it.tenantId == tenantId }
        return ResponseEntity.ok().body(roles)
    }
    
    @GetMapping("/permissions")
    fun getMyPermissionsInTenant(
        @PathVariable tenantId: String,
        @RequestAttribute("userId") principal: String
    ): ResponseEntity<List<PrincipalRolePermissionsDto>> {
        val permissions = principalService.getPrincipalPermissionsGroupedByRole(principal)
            .filter { it.tenantId == tenantId }
        return ResponseEntity.ok(permissions)
    }
    
    @GetMapping("/permissions/resourceType/{resourceType}")
    fun getMyPermissionsForResourceTypeInTenant(
        @PathVariable tenantId: String,
        @PathVariable("resourceType") resourceType: String,
        @RequestAttribute("userId") principal: String
    ): ResponseEntity<List<PrincipalRolePermissionsDto>> {
        val permissions = principalService.getPrincipalPermissionsGroupedByRole(principal, resourceType)
            .filter { it.tenantId == tenantId }
        return ResponseEntity.ok(permissions)
    }
    
    @GetMapping("/permissions/check")
    fun checkMyPermission(
        @PathVariable tenantId: String,
        @RequestParam scope: String,
        @RequestParam resource: String,
        @RequestParam action: String,
        @RequestParam(defaultValue = "*") resourceId: String,
        @RequestAttribute("userId") principal: String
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
}
