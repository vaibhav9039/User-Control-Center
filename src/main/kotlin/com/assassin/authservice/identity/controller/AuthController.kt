package com.assassin.authservice.identity.controller

import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.tags.Tag
import mu.KotlinLogging
import jakarta.validation.Valid
import com.assassin.authservice.config.exception.UnauthorizedException
import com.assassin.authservice.identity.dto.*
import com.assassin.authservice.identity.service.AuthService
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

private val logger = KotlinLogging.logger {}

@RestController
@RequestMapping("/auth")
@Tag(name = "Authentication", description = "Public authentication endpoints for user sign-up, login, tenant selection, and token management")
class AuthController(
    private val authService: AuthService,
    private val securityConfig: com.assassin.authservice.config.SecurityConfig,
    private val jwtTokenUtil: com.assassin.authservice.identity.util.JwtTokenUtil
) {

    @PostMapping("/signUp")
    fun registerUser(
        @Valid @RequestBody signUpRequest: UserSignUpLoginDto,
        @RequestParam(required = false) tenantId: String?
    ): ResponseEntity<UserSignUpResponseDto> {
        val response = authService.registerUser(signUpRequest, tenantId)
        return ResponseEntity(response, HttpStatus.CREATED)
    }

    @PostMapping("/tenants-for-email")
    fun getTenantsForEmail(@Valid @RequestBody request: EmailRequest): ResponseEntity<MultiTenantLoginResponse> {
        val tenants = authService.getTenantsForEmail(request.email)
        return ResponseEntity.ok(MultiTenantLoginResponse(
            requiresTenantSelection = tenants.size > 1,
            tenants = tenants
        ))
    }

    @PostMapping("/logIn")
    fun doLogin(
        @Valid @RequestBody loginRequest: UserSignUpLoginDto
    ): ResponseEntity<LoginResponseDTO> {
        val response = authService.logIn(loginRequest)
        return ResponseEntity.ok(response)
    }

    @PostMapping("/switch-tenant")
    fun switchTenant(
        @Valid @RequestBody request: SwitchTenantRequest,
        @Parameter(hidden = true) @RequestHeader("Authorization") authHeader: String
    ): ResponseEntity<LoginResponseDTO> {
        val token = authHeader.removePrefix("Bearer ")
        val userId = try {
            jwtTokenUtil.getUserIdFromToken(token, securityConfig.jwtPrivateKeyPath)
        } catch (e: Exception) {
            logger.error { "Invalid token in switchTenant: ${e.message}" }
            throw UnauthorizedException("Invalid token")
        }
        val response = authService.switchTenant(userId, request.tenantId)
        return ResponseEntity.ok(response)
    }

    @PostMapping("/refresh")
    fun refreshToken(@Valid @RequestBody loginRequest: TokenRefreshRequest): ResponseEntity<TokenRefreshResponse> {
        val response = authService.generateJwtUsingRefreshToken(loginRequest)
        return ResponseEntity.ok(response)
    }
}
