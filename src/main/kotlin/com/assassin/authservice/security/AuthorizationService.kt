package com.assassin.authservice.security

import com.assassin.authservice.config.exception.PermissionDeniedException
import com.assassin.authservice.permission.service.PrincipalService
import org.springframework.stereotype.Service
import java.util.*

@Service
class AuthorizationService(
    private val principalService: PrincipalService
) {
    
    fun checkPermission(
        userId: UUID,
        tenantId: String,
        scope: String,
        resource: String,
        action: String,
        resourceId: String
    ) {
        val hasPermission = principalService.hasPermission(
            principal = userId.toString(),
            scope = scope,
            resource = resource,
            action = action,
            resourceIdentifier = resourceId,
            tenantId = tenantId
        )
        
        if (!hasPermission) {
            throw PermissionDeniedException(
                scope = scope,
                resource = resource,
                action = action,
                tenantId = tenantId
            )
        }
    }
}
