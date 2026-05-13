package com.assassin.authservice.identity.controller

import io.swagger.v3.oas.annotations.tags.Tag
import com.assassin.authservice.config.exception.BadRequestException
import com.assassin.authservice.identity.dto.CreateTenantRequest
import com.assassin.authservice.identity.dto.TenantDto
import com.assassin.authservice.identity.service.TenantService
import com.assassin.authservice.permission.service.PrincipalService
import com.assassin.authservice.security.RequiresPermission
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/v1/tenants")
@Tag(name = "Tenant Management", description = "Create, view, update, and delete tenants (organizations)")
class TenantController(
    private val tenantService: TenantService,
    private val principalService: PrincipalService
) {

    @PostMapping
    fun createTenant(
        @Valid @RequestBody request: CreateTenantRequest,
        @RequestAttribute("userId") jwtUserId: String
    ): ResponseEntity<TenantDto> {
        // Prefer creatorId from body (M2M calls pass the actual human user's ID here),
        // fall back to the JWT subject (used when a user calls directly)
        val creatorId = request.creatorId ?: jwtUserId
        val tenant = tenantService.createTenant(request, creatorId)
        return ResponseEntity.status(HttpStatus.CREATED).body(tenant)
    }

    @GetMapping
    @RequiresPermission(permissionSlug = "system:tenant:read")
    fun getAllTenants(
        @RequestAttribute("userId") userId: String
    ): ResponseEntity<List<TenantDto>> {
        val allTenants = tenantService.getAllTenants()
        
        // If user has system:tenant:* (wildcard), return all tenants
        val hasWildcard = principalService.hasPermission(
            principal = userId,
            scope = "system",
            resource = "tenant",
            action = "*",
            resourceIdentifier = "*",
            tenantId = "*"
        )
        
        if (hasWildcard) {
            return ResponseEntity.ok(allTenants)
        }
        
        // Otherwise, filter to tenants the user can read (specific resourceId permissions)
        val manageableTenants = allTenants.filter { tenant ->
            principalService.hasPermission(
                principal = userId,
                scope = "system",
                resource = "tenant",
                action = "read",
                resourceIdentifier = tenant.id,
                tenantId = "*"
            )
        }
        
        return ResponseEntity.ok(manageableTenants)
    }
    
    @GetMapping("/me")
    fun getMyTenant(
        @RequestAttribute(value = "tenantId", required = false) tenantId: String?
    ): ResponseEntity<TenantDto> {
        if (tenantId.isNullOrBlank() || tenantId == "*") {
            throw BadRequestException("No active tenant context. Call POST /auth/switch-tenant first.")
        }
        return ResponseEntity.ok(tenantService.getTenant(tenantId))
    }

    @GetMapping("/{id}")
    @RequiresPermission(permissionSlug = "system:tenant:read", resourceIdParam = "id")
    fun getTenant(@PathVariable id: String): ResponseEntity<TenantDto> {
        return ResponseEntity.ok(tenantService.getTenant(id))
    }

    @GetMapping("/active")
    @RequiresPermission(permissionSlug = "system:tenant:read")
    fun getActiveTenants(): ResponseEntity<List<TenantDto>> {
        return ResponseEntity.ok(tenantService.getActiveTenants())
    }

    @PatchMapping("/{id}")
    @RequiresPermission(permissionSlug = "system:tenant:update", resourceIdParam = "id")
    fun updateTenant(
        @PathVariable id: String,
        @RequestBody update: Map<String, Any>
    ): ResponseEntity<TenantDto> {
        val displayName = update["displayName"] as? String
        val metadata = update["metadata"] as? String
        val updated = tenantService.updateTenant(id, displayName, metadata)
        return ResponseEntity.ok(updated)
    }

    @DeleteMapping("/{id}")
    @RequiresPermission(permissionSlug = "system:tenant:delete", resourceIdParam = "id")
    fun deactivateTenant(@PathVariable id: String): ResponseEntity<Void> {
        tenantService.deactivateTenant(id)
        return ResponseEntity.noContent().build()
    }

    @DeleteMapping("/{id}/permanent")
    @RequiresPermission(permissionSlug = "system:tenant:delete", resourceIdParam = "id")
    fun deleteTenantPermanently(@PathVariable id: String): ResponseEntity<Void> {
        tenantService.deleteTenantPermanently(id)
        return ResponseEntity.noContent().build()
    }

    /**
     * Add an existing user to a tenant. Used by M2M clients (e.g., Expense Service) during invitation flow.
     */
    @RequiresPermission(permissionSlug = "app:user:invite")
    @PostMapping("/{id}/members")
    fun addUserToTenant(
        @PathVariable id: String,
        @RequestBody body: Map<String, String>
    ): ResponseEntity<Void> {
        val userId = body["userId"]
            ?: return ResponseEntity.badRequest().build()
        tenantService.addUserToTenant(id, java.util.UUID.fromString(userId))
        return ResponseEntity.noContent().build()
    }

    /**
     * Remove a user from a tenant. Used as a compensating action if role assignment fails after adding to tenant.
     */
    @RequiresPermission(permissionSlug = "app:user:invite")
    @DeleteMapping("/{id}/members/{userId}")
    fun removeUserFromTenant(
        @PathVariable id: String,
        @PathVariable userId: java.util.UUID
    ): ResponseEntity<Void> {
        tenantService.removeUserFromTenant(id, userId)
        return ResponseEntity.noContent().build()
    }
}

