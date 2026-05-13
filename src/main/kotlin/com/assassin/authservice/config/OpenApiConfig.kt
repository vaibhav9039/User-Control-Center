package com.assassin.authservice.config

import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.info.Contact
import io.swagger.v3.oas.models.info.Info
import io.swagger.v3.oas.models.info.License
import io.swagger.v3.oas.models.security.SecurityRequirement
import io.swagger.v3.oas.models.security.SecurityScheme
import io.swagger.v3.oas.models.servers.Server
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class OpenApiConfig {

    @Value("\${server.port:8080}")
    private val serverPort: String = "8080"

    @Bean
    fun customOpenAPI(): OpenAPI {
        val securitySchemeName = "bearerAuth"
        
        return OpenAPI()
            .info(
                Info()
                    .title("Multi-Tenant User Management API")
                    .description("""
                        ## Multi-Tenant Authentication & Authorization System
                        
                        This API provides comprehensive user management with multi-tenant support,
                        role-based access control (RBAC), and fine-grained permissions.
                        
                        ### Key Features:
                        - One user can belong to multiple tenants (organizations)
                        - JWT-based authentication with tenant context
                        - Tenant switching without re-authentication
                        - Fine-grained permissions (Resource Type + Permission + Resource ID)
                        - Role-based access control
                        
                        ### Getting Started:
                        
                        1. **Register a user** (requires tenantId parameter)
                        2. **Login** to get JWT token (handles multi-tenant users)
                        3. **Use JWT token** in all protected endpoints
                        4. **Switch tenant** if user belongs to multiple tenants
                        
                        ### Authentication:
                        
                        All protected endpoints require a JWT token in the Authorization header:
                        ```
                        Authorization: Bearer <your_jwt_token>
                        ```
                        
                        The JWT token contains:
                        - `userId` - User's unique ID
                        - `email` - User's email
                        - `tenant` - Current tenant context
                        
                        ### Super Admin:
                        Configure via environment variables `APP_ADMIN_EMAIL` and `APP_ADMIN_PASSWORD`.
                        The admin account operates in the wildcard tenant (`*`) with full access.
                    """.trimIndent())
                    .version("1.0.0")
                    .contact(
                        Contact()
                            .name("API Support")
                            .email("support@yourcompany.com")
                    )
                    .license(
                        License()
                            .name("Apache 2.0")
                            .url("https://www.apache.org/licenses/LICENSE-2.0.html")
                    )
            )
            .servers(
                listOf(
                    Server()
                        .url("http://localhost:$serverPort")
                        .description("Local Development Server"),
                    Server()
                        .url("https://staging.yourcompany.com")
                        .description("Staging Server"),
                    Server()
                        .url("https://api.yourcompany.com")
                        .description("Production Server")
                )
            )
            .addSecurityItem(
                SecurityRequirement()
                    .addList(securitySchemeName)
            )
            .components(
                Components()
                    .addSecuritySchemes(
                        securitySchemeName,
                        SecurityScheme()
                            .name(securitySchemeName)
                            .type(SecurityScheme.Type.HTTP)
                            .scheme("bearer")
                            .bearerFormat("JWT")
                            .description("""
                                Enter your JWT token obtained from the `/auth/logIn` endpoint.
                                
                                **Example:**
                                ```
                                eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIiwibmFtZSI6IkpvaG4gRG9lIiwiaWF0IjoxNTE2MjM5MDIyfQ.SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c
                                ```
                                
                                The token will be automatically included in the Authorization header:
                                ```
                                Authorization: Bearer <token>
                                ```
                            """.trimIndent())
                    )
            )
    }
}
