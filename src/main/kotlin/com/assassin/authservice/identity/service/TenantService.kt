package com.assassin.authservice.identity.service

import com.assassin.authservice.config.exception.*
import com.assassin.authservice.identity.dto.CreateTenantRequest
import com.assassin.authservice.identity.dto.TenantDto
import com.assassin.authservice.identity.entity.Tenant
import com.assassin.authservice.identity.entity.UserTenant
import com.assassin.authservice.identity.repository.TenantRepository
import com.assassin.authservice.identity.repository.UserRepository
import com.assassin.authservice.identity.repository.UserTenantRepository
import com.assassin.authservice.permission.dto.role.CreateRoleRequest
import com.assassin.authservice.permission.dto.role.ResourcePermissionIdentifierDto
import com.assassin.authservice.permission.service.PrincipalService
import com.assassin.authservice.permission.service.RoleService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class TenantService(
    private val tenantRepository: TenantRepository,
    private val userRepository: UserRepository,
    private val userTenantRepository: UserTenantRepository,
    private val roleService: RoleService,
    private val principalService: PrincipalService
) {
    
    @Transactional
    fun createTenant(request: CreateTenantRequest, creatorId: String): TenantDto {
        val existingByName = tenantRepository.findByName(request.name)
        if (existingByName != null) {
            // Idempotent recovery: tenant already exists (e.g. previous partial failure).
            // Re-try adding the creator to TENANT_ADMIN in case that step failed last time.
            // Also ensure creator is in user_tenant membership
            runCatching {
                val creatorUuid = UUID.fromString(creatorId)
                if (!userTenantRepository.isUserInTenant(creatorUuid, existingByName.id)) {
                    userTenantRepository.save(UserTenant(userId = creatorUuid, tenantId = existingByName.id))
                }
            }
            runCatching { principalService.addPrincipalToRole(creatorId, "TENANT_ADMIN", existingByName.id) }
            return existingByName.toDto()
        }

        val tenant = Tenant(
            id = Tenant.generateTenantId(request.name),
            name = request.name,
            displayName = request.displayName ?: request.name,
            isSystem = false,
            isActive = true,
            metadata = request.metadata
        )
        
        val savedTenant = tenantRepository.save(tenant)
        
        // Create TENANT_ADMIN role with:
        // 1. app:*:* wildcard for all tenant-scoped resources (ROLE, USER, PERMISSION, SERVICE_CLIENT)
        // 2. system:tenant permissions for managing their OWN tenant
        val tenantAdminPermissions = listOf(
            ResourcePermissionIdentifierDto(scope = "app", resourceType = "*", permissionName = "*", resourceIdentifier = null),
            ResourcePermissionIdentifierDto(scope = "system", resourceType = "TENANT", permissionName = "READ", resourceIdentifier = savedTenant.id),
            ResourcePermissionIdentifierDto(scope = "system", resourceType = "TENANT", permissionName = "UPDATE", resourceIdentifier = savedTenant.id),
            ResourcePermissionIdentifierDto(scope = "system", resourceType = "TENANT", permissionName = "DELETE", resourceIdentifier = savedTenant.id)
        )
        
        val createRoleRequest = CreateRoleRequest(
            name = "TENANT_ADMIN",
            description = "Administrator role for tenant ${savedTenant.displayName} with app:*:* permission (all tenant-scoped operations) plus system:tenant permissions for own tenant management",
            permissions = tenantAdminPermissions,
            tenantId = savedTenant.id
        )
        
        roleService.createUpdateRole(createRoleRequest, isPut = false)
        
        // Add creator to tenant membership so they can switch into this tenant
        val creatorUuid = runCatching { UUID.fromString(creatorId) }.getOrNull()
        if (creatorUuid != null && !userTenantRepository.isUserInTenant(creatorUuid, savedTenant.id)) {
            userTenantRepository.save(UserTenant(userId = creatorUuid, tenantId = savedTenant.id))
        }
        
        principalService.addPrincipalToRole(creatorId, createRoleRequest.name, savedTenant.id)
        
        return savedTenant.toDto()
    }
    
    fun getTenant(id: String): TenantDto {
        return tenantRepository.findById(id)
            .orElseThrow { ResourceNotFoundException("Tenant", id) }
            .toDto()
    }
    
    fun getAllTenants(): List<TenantDto> = tenantRepository.findAll().map { it.toDto() }
    
    fun getActiveTenants(): List<TenantDto> = tenantRepository.findByIsActiveTrue().map { it.toDto() }
    
    @Transactional
    fun updateTenant(id: String, displayName: String?, metadata: String?): TenantDto {
        val tenant = tenantRepository.findById(id)
            .orElseThrow { ResourceNotFoundException("Tenant", id) }
        
        displayName?.let { tenant.displayName = it }
        metadata?.let { tenant.metadata = it }
        
        return tenantRepository.save(tenant).toDto()
    }
    
    @Transactional
    fun deactivateTenant(id: String) {
        val tenant = tenantRepository.findById(id)
            .orElseThrow { ResourceNotFoundException("Tenant", id) }
        
        if (tenant.isSystem) {
            throw BusinessRuleException("Cannot deactivate system tenant")
        }
        
        tenant.isActive = false
        tenantRepository.save(tenant)
    }
    
    @Transactional
    fun deleteTenantPermanently(id: String) {
        val tenant = tenantRepository.findById(id)
            .orElseThrow { ResourceNotFoundException("Tenant", id) }
        
        if (tenant.isSystem) {
            throw BusinessRuleException("Cannot delete system tenant")
        }
        
        tenantRepository.delete(tenant)
    }

    @Transactional
    fun addUserToTenant(tenantId: String, userId: UUID) {
        if (!tenantRepository.existsById(tenantId)) {
            throw ResourceNotFoundException("Tenant", tenantId)
        }
        if (!userRepository.existsById(userId)) {
            throw ResourceNotFoundException("User", userId.toString())
        }
        if (!userTenantRepository.isUserInTenant(userId, tenantId)) {
            userTenantRepository.save(UserTenant(userId = userId, tenantId = tenantId))
        }
    }

    fun removeUserFromTenant(tenantId: String, userId: UUID) {
        if (!tenantRepository.existsById(tenantId)) {
            throw ResourceNotFoundException("Tenant", tenantId)
        }
        userTenantRepository.deleteByUserIdAndTenantId(userId, tenantId)
    }
    
    private fun Tenant.toDto() = TenantDto(
        id = this.id,
        name = this.name,
        displayName = this.displayName,
        isSystem = this.isSystem,
        isActive = this.isActive,
        createdAt = this.createdAt,
        metadata = this.metadata
    )
}
