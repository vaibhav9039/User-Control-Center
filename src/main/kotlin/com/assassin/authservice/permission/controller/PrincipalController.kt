package com.assassin.authservice.permission.controller

import io.swagger.v3.oas.annotations.tags.Tag
import com.assassin.authservice.permission.dto.resource.PrincipalRolePermissionsDto
import com.assassin.authservice.permission.dto.role.RoleDto
import com.assassin.authservice.permission.service.PrincipalService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*


@RestController
@RequestMapping(path = ["/api/v1/me"])
@Tag(name = "My Account (Cross-Tenant)", description = "View current user's roles and permissions across all tenants")
class PrincipalController(
    private val principalService: PrincipalService,
) {
    
    @GetMapping("/roles")
    fun getMyRolesAcrossAllTenants(
        @RequestAttribute("userId") principal: String
    ): ResponseEntity<Collection<RoleDto>> {
        val roles = principalService.getRoleForPrincipal(principal)
        return ResponseEntity.ok().body(roles)
    }
    
    @GetMapping("/permissions")
    fun getMyPermissionsAcrossAllTenants(
        @RequestAttribute("userId") principal: String
    ): ResponseEntity<List<PrincipalRolePermissionsDto>> {
        val permissions = principalService.getPrincipalPermissionsGroupedByRole(principal)
        return ResponseEntity.ok(permissions)
    }
    
    @GetMapping("/permissions/resourceType/{resourceType}")
    fun getMyPermissionsForResourceTypeAcrossAllTenants(
        @PathVariable("resourceType") resourceType: String,
        @RequestAttribute("userId") principal: String
    ): ResponseEntity<List<PrincipalRolePermissionsDto>> {
        val permissions = principalService.getPrincipalPermissionsGroupedByRole(principal, resourceType)
        return ResponseEntity.ok(permissions)
    }

}
