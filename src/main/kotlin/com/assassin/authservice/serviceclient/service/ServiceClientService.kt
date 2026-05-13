package com.assassin.authservice.serviceclient.service

import com.assassin.authservice.config.exception.ResourceAlreadyExistsException
import com.assassin.authservice.config.exception.ResourceNotFoundException
import com.assassin.authservice.config.exception.UnauthorizedException
import com.assassin.authservice.identity.entity.Tenant
import com.assassin.authservice.identity.repository.TenantRepository
import com.assassin.authservice.serviceclient.dto.*
import com.assassin.authservice.serviceclient.entity.ServiceClient
import com.assassin.authservice.serviceclient.repository.ServiceClientRepository
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.SecureRandom
import java.time.LocalDateTime
import java.util.Base64
import java.util.UUID

@Service
@Transactional(readOnly = true)
class ServiceClientService(
    private val serviceClientRepository: ServiceClientRepository,
    private val tenantRepository: TenantRepository,
    private val passwordEncoder: PasswordEncoder
) {
    
    @Transactional
    fun createServiceClient(request: CreateServiceClientRequest, createdBy: String): CreateServiceClientResponse {
        val clientId = request.clientId ?: generateClientId()
        validateTenantId(request.tenantId)
        
        if (serviceClientRepository.existsByClientId(clientId)) {
            throw ResourceAlreadyExistsException("ServiceClient", clientId)
        }
        
        val plainSecret = generateClientSecret()
        val hashedSecret = passwordEncoder.encode(plainSecret)
        
        val serviceClient = ServiceClient(
            clientId = clientId,
            clientSecretHash = hashedSecret,
            name = request.name,
            description = request.description,
            tenantId = request.tenantId,
            createdBy = createdBy,
            expiresAt = request.expiresAt
        )
        
        val saved = serviceClientRepository.save(serviceClient)
        
        return CreateServiceClientResponse(
            id = saved.id,
            clientId = saved.clientId,
            clientSecret = plainSecret,
            name = saved.name,
            description = saved.description,
            tenantId = saved.tenantId,
            isActive = saved.isActive,
            createdAt = saved.createdAt,
            expiresAt = saved.expiresAt
        )
    }
    
    fun getById(id: UUID): ServiceClientDto {
        val serviceClient = serviceClientRepository.findById(id)
            .orElseThrow { ResourceNotFoundException("ServiceClient", id.toString()) }
        return serviceClient.toDto()
    }
    
    fun getByClientId(clientId: String): ServiceClientDto {
        val serviceClient = serviceClientRepository.findByClientId(clientId)
            ?: throw ResourceNotFoundException("ServiceClient", clientId)
        return serviceClient.toDto()
    }
    
    fun getAllByTenant(tenantId: String, activeOnly: Boolean? = null): List<ServiceClientDto> {
        val clients = when (activeOnly) {
            null -> serviceClientRepository.findAllByTenantId(tenantId)
            else -> serviceClientRepository.findAllByTenantIdAndIsActive(tenantId, activeOnly)
        }
        return clients.map { it.toDto() }
    }
    
    fun getAll(activeOnly: Boolean? = null): List<ServiceClientDto> {
        val clients = when (activeOnly) {
            null -> serviceClientRepository.findAll()
            else -> serviceClientRepository.findAllByIsActive(activeOnly)
        }
        return clients.map { it.toDto() }
    }
    
    @Transactional
    fun updateServiceClient(id: UUID, request: UpdateServiceClientRequest): ServiceClientDto {
        val existing = serviceClientRepository.findById(id)
            .orElseThrow { ResourceNotFoundException("ServiceClient", id.toString()) }
        
        val updated = ServiceClient(
            id = existing.id,
            clientId = existing.clientId,
            clientSecretHash = existing.clientSecretHash,
            name = request.name ?: existing.name,
            description = request.description ?: existing.description,
            tenantId = existing.tenantId,
            isActive = existing.isActive,
            createdAt = existing.createdAt,
            createdBy = existing.createdBy,
            lastUsedAt = existing.lastUsedAt,
            expiresAt = request.expiresAt ?: existing.expiresAt
        )
        
        val saved = serviceClientRepository.save(updated)
        return saved.toDto()
    }
    
    @Transactional
    fun updateStatus(id: UUID, isActive: Boolean): ServiceClientDto {
        val existing = serviceClientRepository.findById(id)
            .orElseThrow { ResourceNotFoundException("ServiceClient", id.toString()) }
        
        val updated = ServiceClient(
            id = existing.id,
            clientId = existing.clientId,
            clientSecretHash = existing.clientSecretHash,
            name = existing.name,
            description = existing.description,
            tenantId = existing.tenantId,
            isActive = isActive,
            createdAt = existing.createdAt,
            createdBy = existing.createdBy,
            lastUsedAt = existing.lastUsedAt,
            expiresAt = existing.expiresAt
        )
        
        val saved = serviceClientRepository.save(updated)
        return saved.toDto()
    }
    
    @Transactional
    fun regenerateSecret(id: UUID): RegenerateSecretResponse {
        val existing = serviceClientRepository.findById(id)
            .orElseThrow { ResourceNotFoundException("ServiceClient", id.toString()) }
        
        val newPlainSecret = generateClientSecret()
        val newHashedSecret = passwordEncoder.encode(newPlainSecret)
        
        val updated = ServiceClient(
            id = existing.id,
            clientId = existing.clientId,
            clientSecretHash = newHashedSecret,
            name = existing.name,
            description = existing.description,
            tenantId = existing.tenantId,
            isActive = existing.isActive,
            createdAt = existing.createdAt,
            createdBy = existing.createdBy,
            lastUsedAt = existing.lastUsedAt,
            expiresAt = existing.expiresAt
        )
        
        serviceClientRepository.save(updated)
        
        return RegenerateSecretResponse(
            clientId = updated.clientId,
            clientSecret = newPlainSecret,
            regeneratedAt = LocalDateTime.now()
        )
    }
    
    @Transactional
    fun deleteServiceClient(id: UUID) {
        if (!serviceClientRepository.existsById(id)) {
            throw ResourceNotFoundException("ServiceClient", id.toString())
        }
        serviceClientRepository.deleteById(id)
    }
    
    fun validateCredentials(clientId: String, clientSecret: String): ServiceClient {
        val serviceClient = serviceClientRepository.findByClientId(clientId)
            ?: throw UnauthorizedException("Invalid credentials")
        
        if (!serviceClient.isValid()) {
            throw UnauthorizedException("Service client is not active or expired")
        }
        
        if (!passwordEncoder.matches(clientSecret, serviceClient.clientSecretHash)) {
            throw UnauthorizedException("Invalid credentials")
        }
        
        return serviceClient
    }
    
    @Transactional
    fun updateLastUsed(clientId: String) {
        val serviceClient = serviceClientRepository.findByClientId(clientId) ?: return
        serviceClient.updateLastUsed()
        serviceClientRepository.save(serviceClient)
    }
    
    private fun generateClientId(): String {
        val randomPart = SecureRandom().nextInt(100000, 999999)
        return "client_${System.currentTimeMillis()}_$randomPart"
    }
    
    private fun generateClientSecret(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        return "svc_live_$encoded"
    }

    private fun validateTenantId(tenantId: String) {
        if (!Tenant.isValidTenantId(tenantId)) {
            throw IllegalArgumentException("Invalid tenantId for service client: $tenantId")
        }

        if (tenantId != Tenant.WILDCARD_TENANT_ID && !tenantRepository.existsById(tenantId)) {
            throw ResourceNotFoundException("Tenant", tenantId)
        }
    }
}
