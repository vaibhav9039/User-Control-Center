package com.assassin.authservice.oauth.controller

import io.swagger.v3.oas.annotations.tags.Tag
import com.assassin.authservice.identity.util.JwtTokenUtil
import com.assassin.authservice.oauth.dto.TokenErrorResponse
import com.assassin.authservice.oauth.dto.TokenResponse
import com.assassin.authservice.serviceclient.service.ServiceClientService
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException
import java.util.*

@RestController
@RequestMapping("/oauth")
@Tag(name = "OAuth", description = "OAuth 2.0 client credentials flow for service-to-service authentication")
class OAuthController(
    private val serviceClientService: ServiceClientService,
    @Value("\${jwt.private-key-path:classpath:user-service-private-key.pem}") private val jwtPrivateKeyPath: String,
    @Value("\${jwt.expirationMs:3600000}") private val jwtExpiration: Long,
    private val jwtTokenUtil: JwtTokenUtil
) {
    
    @PostMapping("/token")
    fun getToken(
        @RequestParam("grant_type") grantType: String,
        @RequestParam("client_id", required = false) clientIdParam: String?,
        @RequestParam("client_secret", required = false) clientSecretParam: String?,
        @RequestHeader("Authorization", required = false) authHeader: String?
    ): TokenResponse {
        if (grantType != "client_credentials") {
            throw ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Unsupported grant_type. Only 'client_credentials' is supported"
            )
        }
        
        val (clientId, clientSecret) = extractCredentials(clientIdParam, clientSecretParam, authHeader)
        
        val serviceClient = serviceClientService.validateCredentials(clientId, clientSecret)
        
        serviceClientService.updateLastUsed(clientId)
        
        val expirationDate = Date(System.currentTimeMillis() + jwtExpiration)
        val token = jwtTokenUtil.generateServiceClientToken(
            serviceClientId = serviceClient.id,
            clientId = serviceClient.clientId,
            tenantId = serviceClient.tenantId,
            privateKeyPath = jwtPrivateKeyPath,
            expirationDate = expirationDate
        )
        
        return TokenResponse(
            accessToken = token,
            tokenType = "Bearer",
            expiresIn = (jwtExpiration / 1000).toInt()
        )
    }
    
    private fun extractCredentials(
        clientIdParam: String?,
        clientSecretParam: String?,
        authHeader: String?
    ): Pair<String, String> {
        if (authHeader != null && authHeader.startsWith("Basic ")) {
            val base64Credentials = authHeader.substring(6)
            val credentials = String(Base64.getDecoder().decode(base64Credentials))
            val parts = credentials.split(":", limit = 2)
            if (parts.size == 2) {
                return Pair(parts[0], parts[1])
            }
        }
        
        if (clientIdParam != null && clientSecretParam != null) {
            return Pair(clientIdParam, clientSecretParam)
        }
        
        throw ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Missing credentials. Provide either Basic Auth header or client_id/client_secret parameters"
        )
    }
    
    /**
     * OAuth-specific error handler — RFC 6749 requires { "error", "error_description" } format.
     * Returns the correct HTTP status code (NOT 200).
     */
    @ExceptionHandler(ResponseStatusException::class)
    fun handleOAuthError(ex: ResponseStatusException): org.springframework.http.ResponseEntity<TokenErrorResponse> {
        val errorCode = when (ex.statusCode.value()) {
            401 -> "invalid_client"
            400 -> "invalid_request"
            403 -> "access_denied"
            else -> "server_error"
        }
        return org.springframework.http.ResponseEntity
            .status(ex.statusCode)
            .body(TokenErrorResponse(
                error = errorCode,
                errorDescription = ex.reason ?: "Unknown error"
            ))
    }
}
