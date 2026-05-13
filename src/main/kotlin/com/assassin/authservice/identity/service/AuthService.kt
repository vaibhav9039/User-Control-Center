package com.assassin.authservice.identity.service

import mu.KotlinLogging
import com.assassin.authservice.config.SecurityConfig
import com.assassin.authservice.config.exception.*
import com.assassin.authservice.identity.dto.*
import com.assassin.authservice.identity.entity.User
import com.assassin.authservice.identity.entity.UserTenant
import com.assassin.authservice.identity.repository.TenantRepository
import com.assassin.authservice.identity.repository.UserProfileRepository
import com.assassin.authservice.identity.repository.UserRepository
import com.assassin.authservice.identity.repository.UserTenantRepository
import com.assassin.authservice.identity.util.JwtTokenUtil
import com.assassin.authservice.permission.repository.PermissionRepository
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import toUserProfileDto
import java.util.*
import kotlin.jvm.optionals.getOrNull

private val logger = KotlinLogging.logger {}

@Service
class AuthService(
    private val userRepository: UserRepository,
    private val userTenantRepository: UserTenantRepository,
    private val tenantRepository: TenantRepository,
    private val passwordEncoder: PasswordEncoder,
    private val securityConfig: SecurityConfig,
    private val permissionRepository: PermissionRepository,
    private val jwtTokenUtil: JwtTokenUtil
) {

    fun registerUser(user: UserSignUpLoginDto, tenantId: String?): UserSignUpResponseDto {
        // If tenantId is provided, validate it exists
        if (!tenantId.isNullOrBlank()) {
            if (!tenantRepository.existsById(tenantId)) {
                throw ResourceNotFoundException("Tenant", tenantId)
            }
        }
        
        val existingUser = userRepository.findByEmail(user.email)
        
        if (existingUser != null) {
            if (!tenantId.isNullOrBlank()) {
                if (userTenantRepository.isUserInTenant(existingUser.id, tenantId)) {
                    throw ResourceAlreadyExistsException("User", "email=${user.email} in tenant=$tenantId")
                }
                val userTenant = UserTenant(userId = existingUser.id, tenantId = tenantId)
                userTenantRepository.save(userTenant)
            }
            return UserSignUpResponseDto(userId = existingUser.id, email = existingUser.email, tenantId = tenantId)
        }

        val encodedPassword = passwordEncoder.encode(user.password)
        val createdUser = User(password = encodedPassword, email = user.email)
        val savedUser = userRepository.save(createdUser)
        
        if (!tenantId.isNullOrBlank()) {
            val userTenant = UserTenant(userId = savedUser.id, tenantId = tenantId)
            userTenantRepository.save(userTenant)
        }
        
        return UserSignUpResponseDto(userId = savedUser.id, email = savedUser.email, tenantId = tenantId)
    }

    fun getTenantsForEmail(email: String): List<TenantSelectionDto> {
        val user = userRepository.findByEmail(email)
            ?: throw ResourceNotFoundException("User", email)
        
        val userTenants = userTenantRepository.findActiveTenantsForUser(user.id)
        
        if (userTenants.isEmpty()) {
            throw ResourceNotFoundException("Active tenants", email)
        }
        
        return userTenants.map { userTenant ->
            val tenant = tenantRepository.findById(userTenant.tenantId).orElse(null)
            TenantSelectionDto(
                tenantId = userTenant.tenantId,
                tenantName = tenant?.displayName ?: userTenant.tenantId,
                userId = user.id.toString()
            )
        }
    }

    fun logIn(user: UserSignUpLoginDto): LoginResponseDTO {
        val foundUser = userRepository.findByEmail(user.email)
            ?: throw UnauthorizedException("Invalid email or password")
        
        if (!passwordEncoder.matches(user.password, foundUser.password)) {
            throw UnauthorizedException("Invalid email or password")
        }

        val requestedTenantId = user.tenantId

        val allTenants = try { getTenantsForEmail(user.email) } catch (e: ResourceNotFoundException) { emptyList() }

        val actualTenantId: String? = when {
            requestedTenantId != null -> {
                // Validate the requested tenant is accessible
                if (!userTenantRepository.isUserInTenant(foundUser.id, requestedTenantId)) {
                    throw AccessDeniedException("User not authorized for tenant: $requestedTenantId")
                }
                requestedTenantId
            }
            allTenants.size == 1 -> allTenants[0].tenantId
            else -> null  // 0 or multiple tenants — issue tenant-less token
        }

        val requiresTenantSelection = requestedTenantId == null && allTenants.size > 1
        val requiresOrgSetup = allTenants.isEmpty()

        val jwtExpirationDate = Date(System.currentTimeMillis() + securityConfig.jwtExpirationMs)
        val refreshTokenExpirationDate = Date(System.currentTimeMillis() + securityConfig.refreshTokenExpirationMs)
        val permissions = if (actualTenantId != null) {
            permissionRepository.findPermissionSlugsByPrincipalAndTenant(foundUser.id.toString(), actualTenantId)
        } else emptyList()
        val jwt = jwtTokenUtil.generateToken(foundUser, securityConfig.jwtPrivateKeyPath, jwtExpirationDate, actualTenantId, permissions = permissions)
        val refreshToken = jwtTokenUtil.generateToken(foundUser, securityConfig.jwtPrivateKeyPath, refreshTokenExpirationDate, actualTenantId)
        val userProfile = foundUser.profile.toUserProfileDto(user = foundUser)

        return LoginResponseDTO(
            refreshToken = refreshToken,
            accessToken = jwt,
            user = userProfile,
            expiresIn = securityConfig.jwtExpirationMs,
            tenantId = actualTenantId,
            requiresTenantSelection = requiresTenantSelection,
            requiresOrgSetup = requiresOrgSetup,
            availableTenants = allTenants
        )
    }
    
    fun switchTenant(userId: UUID, newTenantId: String): LoginResponseDTO {
        val user = userRepository.findById(userId).getOrNull()
            ?: throw ResourceNotFoundException("User", userId.toString())
        
        if (!userTenantRepository.isUserInTenant(userId, newTenantId)) {
            throw AccessDeniedException("User not authorized for tenant: $newTenantId")
        }
        
        val jwtExpirationDate = Date(System.currentTimeMillis() + securityConfig.jwtExpirationMs)
        val refreshTokenExpirationDate = Date(System.currentTimeMillis() + securityConfig.refreshTokenExpirationMs)
        val permissions = permissionRepository.findPermissionSlugsByPrincipalAndTenant(user.id.toString(), newTenantId)
        val jwt = jwtTokenUtil.generateToken(user, securityConfig.jwtPrivateKeyPath, jwtExpirationDate, newTenantId, permissions = permissions)
        val refreshToken = jwtTokenUtil.generateToken(user, securityConfig.jwtPrivateKeyPath, refreshTokenExpirationDate, newTenantId)
        val userProfile = user.profile.toUserProfileDto(user = user)
        
        return LoginResponseDTO(
            refreshToken = refreshToken,
            accessToken = jwt,
            user = userProfile,
            expiresIn = securityConfig.jwtExpirationMs,
            tenantId = newTenantId
        )
    }
    
    fun generateJwtUsingRefreshToken(tokenRefreshRequest: TokenRefreshRequest): TokenRefreshResponse {
        val refreshToken = tokenRefreshRequest.refreshToken
        val isValid = jwtTokenUtil.validateToken(refreshToken, securityConfig.jwtPrivateKeyPath)
        
        if (isValid) {
            val userId = jwtTokenUtil.getUserIdFromToken(refreshToken, securityConfig.jwtPrivateKeyPath)
            val tenantId = jwtTokenUtil.getTenantFromToken(refreshToken, securityConfig.jwtPrivateKeyPath)
            val userFound = userRepository.findById(userId).getOrNull()
                ?: throw ResourceNotFoundException("User", userId.toString())
            
            val jwtExpirationDate = Date(System.currentTimeMillis() + securityConfig.jwtExpirationMs)
            val refreshTokenExpirationDate = Date(System.currentTimeMillis() + securityConfig.refreshTokenExpirationMs)
            val permissions = if (!tenantId.isNullOrEmpty()) {
                permissionRepository.findPermissionSlugsByPrincipalAndTenant(userFound.id.toString(), tenantId)
            } else emptyList()
            val jwt = jwtTokenUtil.generateToken(userFound, securityConfig.jwtPrivateKeyPath, jwtExpirationDate, tenantId, permissions = permissions)
            val newRefreshToken = jwtTokenUtil.generateToken(userFound, securityConfig.jwtPrivateKeyPath, refreshTokenExpirationDate, tenantId)
            
            return TokenRefreshResponse(
                refreshToken = newRefreshToken,
                accessToken = jwt,
                expiresIn = securityConfig.jwtExpirationMs,
                tenantId = tenantId
            )
        } else {
            throw UnauthorizedException("Invalid or expired refresh token")
        }
    }
}