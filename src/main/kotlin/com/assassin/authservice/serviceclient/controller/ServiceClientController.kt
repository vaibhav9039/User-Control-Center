package com.assassin.authservice.serviceclient.controller

import io.swagger.v3.oas.annotations.tags.Tag
import com.assassin.authservice.security.RequiresPermission
import com.assassin.authservice.serviceclient.dto.*
import com.assassin.authservice.serviceclient.service.ServiceClientService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/api/v1/service-clients")
@Tag(name = "Service Clients", description = "Manage service-to-service authentication clients (M2M)")
class ServiceClientController(
    private val serviceClientService: ServiceClientService
) {
    
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequiresPermission(permissionSlug = "app:service_client:create")
    fun createServiceClient(
        @Valid @RequestBody request: CreateServiceClientRequest,
        @RequestAttribute("userEmail") createdBy: String
    ): CreateServiceClientResponse {
        return serviceClientService.createServiceClient(request, createdBy)
    }
    
    @GetMapping("/{id}")
    @RequiresPermission(permissionSlug = "app:service_client:read")
    fun getServiceClient(@PathVariable id: UUID): ServiceClientDto {
        return serviceClientService.getById(id)
    }
    
    @GetMapping
    @RequiresPermission(permissionSlug = "app:service_client:read")
    fun listServiceClients(
        @RequestParam(required = false) tenantId: String?,
        @RequestParam(required = false) activeOnly: Boolean?
    ): List<ServiceClientDto> {
        return if (tenantId != null) {
            serviceClientService.getAllByTenant(tenantId, activeOnly)
        } else {
            serviceClientService.getAll(activeOnly)
        }
    }
    
    @PutMapping("/{id}")
    @RequiresPermission(permissionSlug = "app:service_client:update")
    fun updateServiceClient(
        @PathVariable id: UUID,
        @Valid @RequestBody request: UpdateServiceClientRequest
    ): ServiceClientDto {
        return serviceClientService.updateServiceClient(id, request)
    }
    
    @PatchMapping("/{id}/status")
    @RequiresPermission(permissionSlug = "app:service_client:update")
    fun updateStatus(
        @PathVariable id: UUID,
        @RequestBody request: UpdateStatusRequest
    ): ServiceClientDto {
        return serviceClientService.updateStatus(id, request.isActive)
    }
    
    @PostMapping("/{id}/regenerate-secret")
    @RequiresPermission(permissionSlug = "app:service_client:regenerate_secret")
    fun regenerateSecret(@PathVariable id: UUID): RegenerateSecretResponse {
        return serviceClientService.regenerateSecret(id)
    }
    
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @RequiresPermission(permissionSlug = "app:service_client:delete")
    fun deleteServiceClient(@PathVariable id: UUID) {
        serviceClientService.deleteServiceClient(id)
    }
}
