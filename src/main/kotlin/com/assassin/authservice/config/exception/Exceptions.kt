package com.assassin.authservice.config.exception


sealed class AppException(
    override val message: String,
    override val cause: Throwable? = null
) : RuntimeException(message, cause)

class ResourceNotFoundException(
    val resource: String,
    val identifier: String? = null,
    cause: Throwable? = null
) : AppException(
    message = if (identifier != null) "$resource not found: $identifier" else "$resource not found",
    cause = cause
)

class ResourceAlreadyExistsException(
    val resource: String,
    val identifier: String? = null,
    cause: Throwable? = null
) : AppException(
    message = if (identifier != null) "$resource already exists: $identifier" else "$resource already exists",
    cause = cause
)

class BadRequestException(
    override val message: String,
    cause: Throwable? = null
) : AppException(message, cause)

class UnauthorizedException(
    override val message: String = "Authentication required",
    cause: Throwable? = null
) : AppException(message, cause)

class AccessDeniedException(
    override val message: String = "Access denied",
    cause: Throwable? = null
) : AppException(message, cause)

class PermissionDeniedException(
    val scope: String,
    val resource: String,
    val action: String,
    val tenantId: String
) : AppException(
    message = "Access denied: Missing permission $scope:$resource:$action in tenant $tenantId"
)

class BusinessRuleException(
    override val message: String,
    cause: Throwable? = null
) : AppException(message, cause)
