package com.assassin.authservice.security

import com.assassin.authservice.config.exception.BadRequestException
import com.assassin.authservice.config.exception.PermissionDeniedException
import com.assassin.authservice.config.exception.UnauthorizedException
import com.assassin.authservice.identity.util.JwtTokenUtil
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.web.method.HandlerMethod
import org.springframework.web.servlet.HandlerInterceptor
import org.springframework.web.servlet.HandlerMapping
import java.util.*

@Component
class AuthorizationInterceptor(
    private val jwtTokenUtil: JwtTokenUtil,
    private val authorizationService: AuthorizationService,
    @Value("\${jwt.private-key-path:classpath:user-service-private-key.pem}") private val jwtPrivateKeyPath: String
) : HandlerInterceptor {
    
    private val logger = LoggerFactory.getLogger(javaClass)
    
    override fun preHandle(
        request: HttpServletRequest,
        response: HttpServletResponse,
        handler: Any
    ): Boolean {
        // Let CORS preflight requests through — they carry no Authorization header by design
        if (request.method.equals("OPTIONS", ignoreCase = true)) {
            return true
        }

        if (handler !is HandlerMethod) {
            return true
        }
        
        val authHeader = request.getHeader("Authorization")
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw UnauthorizedException("Missing or invalid Authorization header")
        }
        
        val token = authHeader.substring(7)
        
        val userId = try {
            jwtTokenUtil.getUserIdFromToken(token, jwtPrivateKeyPath)
        } catch (e: Exception) {
            logger.error("Invalid JWT token", e)
            throw UnauthorizedException("Invalid token")
        }
        
        val tenantId = try {
            // Keep missing tenant as null (do not coerce to wildcard '*').
            val claims = jwtTokenUtil.extractAllClaims(token, jwtPrivateKeyPath)
            claims["tenant"] as? String
        } catch (e: Exception) {
            // tenantId may be absent for newly signed-up users who haven't created a tenant yet
            logger.debug("Token has no tenantId (new user without tenant): {}", e.message)
            null
        }
        
        val userEmail = try {
            val claims = jwtTokenUtil.extractAllClaims(token, jwtPrivateKeyPath)
            claims["email"] as? String ?: userId.toString()
        } catch (e: Exception) {
            userId.toString()
        }
        
        request.setAttribute("userId", userId.toString())
        request.setAttribute("userEmail", userEmail)
        if (tenantId != null) {
            request.setAttribute("tenantId", tenantId)
        }
        
        // Populate ThreadLocal context for downstream use
        UserContext.set(UserContextData(
            userId = userId,
            email = userEmail,
            tenantId = tenantId
        ))

        val requiresPermission = handler.getMethodAnnotation(RequiresPermission::class.java)
            ?: return true

        val slugParts = requiresPermission.permissionSlug.split(":")
        if (slugParts.size != 3) {
            throw BadRequestException(
                "Invalid permission slug format: ${requiresPermission.permissionSlug}. Expected scope:resource:action")
        }
        val (scope, resource, action) = slugParts
        
        @Suppress("UNCHECKED_CAST")
        val pathVariables = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) as? Map<String, String>
        val resourceId = if (requiresPermission.resourceIdParam.isNotEmpty()) {
            pathVariables?.get(requiresPermission.resourceIdParam)
                ?: throw BadRequestException("Missing ${requiresPermission.resourceIdParam} in path")
        } else {
            "*"
        }
        
        authorizationService.checkPermission(
            userId = userId,
            tenantId = tenantId ?: throw UnauthorizedException("A tenant context is required to perform this action"),
            scope = scope,
            resource = resource,
            action = action,
            resourceId = resourceId
        )
        logger.debug("✅ Authorization passed: $scope:$resource:$action on $resourceId for user $userId in tenant $tenantId")
        
        return true
    }
    
    override fun afterCompletion(
        request: HttpServletRequest,
        response: HttpServletResponse,
        handler: Any,
        ex: Exception?
    ) {
        UserContext.clear()
    }
}
