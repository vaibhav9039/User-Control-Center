package com.assassin.authservice.permission.controller

import io.swagger.v3.oas.annotations.tags.Tag
import com.assassin.authservice.security.RequiresPermission
import com.assassin.authservice.permission.dto.resource.PrincipalRolePermissionsDto
import com.assassin.authservice.permission.dto.role.RoleDto
import com.assassin.authservice.permission.service.PrincipalService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*


@RestController
@RequestMapping(path = ["/api/v1/principals"])
@Tag(name = "Principal Administration (Cross-Tenant)", description = "Admin operations: view any principal's roles and permissions across all tenants")
class GlobalPrincipalAdminController(
    private val principalService: PrincipalService,
) {

    @GetMapping("/{principal}/roles")
    @RequiresPermission(permissionSlug = "app:role:read", resourceIdParam = "principal")
    fun getRolesForPrincipalAcrossAllTenants(
        @PathVariable("principal") principal: String
    ): ResponseEntity<Collection<RoleDto>> {
        val roles = principalService.getRoleForPrincipal(principal)
        return ResponseEntity.ok().body(roles)
    }
    
    @GetMapping("/{principal}/permissions")
    @RequiresPermission(permissionSlug = "app:permission:read", resourceIdParam = "principal")
    fun getPermissionsForPrincipalAcrossAllTenants(
        @PathVariable("principal") principal: String
    ): ResponseEntity<List<PrincipalRolePermissionsDto>> {
        val permissions = principalService.getPrincipalPermissionsGroupedByRole(principal)
        return ResponseEntity.ok(permissions)
    }

}
