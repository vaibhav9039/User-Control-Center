package com.assassin.authservice.config

import com.assassin.authservice.identity.entity.Tenant
import com.assassin.authservice.identity.entity.User
import com.assassin.authservice.identity.entity.UserTenant
import com.assassin.authservice.identity.repository.TenantRepository
import com.assassin.authservice.identity.repository.UserRepository
import com.assassin.authservice.identity.repository.UserTenantRepository
import com.assassin.authservice.permission.entity.*
import com.assassin.authservice.permission.repository.*
import com.assassin.authservice.serviceclient.entity.ServiceClient
import com.assassin.authservice.serviceclient.repository.ServiceClientRepository
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.*

@Component
class DatabaseBootstrap(
    private val tenantRepository: TenantRepository,
    private val userRepository: UserRepository,
    private val userTenantRepository: UserTenantRepository,
    private val roleRepository: RoleRepository,
    private val resourceTypeRepository: ResourceTypeRepository,
    private val rolePermissionRepository: RolePermissionRepository,
    private val principalRoleRepository: PrincipalRoleRepository,
    private val serviceClientRepository: ServiceClientRepository,
    private val passwordEncoder: PasswordEncoder,
    @Value("\${app.admin.email:admin@yourcompany.com}")
    private val adminEmail: String = "admin@yourcompany.com",
    @Value("\${app.admin.password:#{null}}")
    private val adminPassword: String? = null
) {
    private val logger = LoggerFactory.getLogger(javaClass)


    @Transactional
    fun initializeWildcardTenant() {
        val wildcard = Tenant(
            id = "*",
            name = "Wildcard",
            displayName = "Cross-Tenant Administration",
            isSystem = true,
            isActive = true
        )
        tenantRepository.save(wildcard)
        logger.info("✅ Created wildcard tenant")
    }

    @Transactional
    fun initializeResourceTypes() {
        logger.info("🔧 Initializing resource types and permissions...")
        
        // Define resources with their scope: "system" for platform-level, "app" for tenant-level
        data class ResourceConfig(val name: String, val description: String, val scope: String, val permissions: List<String>)
        
        val resourceConfigs = listOf(
            ResourceConfig("ROLE", "Roles and role management", "app", listOf("CREATE", "READ", "UPDATE", "DELETE", "ASSIGN", "*")),
            ResourceConfig("GROUP", "Groups and group management", "app", listOf("CREATE", "READ", "UPDATE", "DELETE", "*")),
            ResourceConfig("USER", "User management", "app", listOf("CREATE", "READ", "UPDATE", "DELETE", "INVITE", "DEACTIVATE", "ACTIVATE", "*")),
            ResourceConfig("TENANT", "Tenant management", "system", listOf("CREATE", "READ", "UPDATE", "DELETE", "*")),
            ResourceConfig("PERMISSION", "Permission management", "app", listOf("CREATE", "READ", "UPDATE", "DELETE", "ASSIGN", "*")),
            ResourceConfig("RESOURCE_TYPE", "Resource type management", "system", listOf("CREATE", "READ", "UPDATE", "DELETE", "*")),
            ResourceConfig("SERVICE_CLIENT", "Service client management for M2M authentication", "app", listOf("CREATE", "READ", "UPDATE", "DELETE", "REGENERATE_SECRET", "*"))
        )
        
        resourceConfigs.forEach { config ->
            val existingResourceType = resourceTypeRepository.findResourceTypeByName(config.name)
            if (existingResourceType == null) {
                val resourceType = ResourceType(
                    name = config.name,
                    description = config.description,
                    scope = config.scope
                )
                resourceTypeRepository.save(resourceType)
                
                // Add permissions (slug is auto-generated from scope:resource:action)
                config.permissions.forEach { permName ->
                    val permission = Permission(
                        name = permName,
                        description = if (permName == "*") {
                            "All permissions for ${config.name} (wildcard)"
                        } else {
                            "$permName permission for ${config.name}"
                        },
                        resourceType = resourceType
                    )
                    resourceType.permissions.add(permission)
                }
                
                resourceTypeRepository.save(resourceType)
                logger.info("✅ Created ResourceType: ${config.name} (scope=${config.scope}) with ${config.permissions.size} permissions")
            } else {
                // Ensure all expected permissions exist (idempotent migration for existing resource types)
                val existingPermNames = existingResourceType.permissions.map { it.name }.toSet()
                val missing = config.permissions.filter { it !in existingPermNames }
                if (missing.isNotEmpty()) {
                    missing.forEach { permName ->
                        val permission = Permission(
                            name = permName,
                            description = if (permName == "*") {
                                "All permissions for ${config.name} (wildcard)"
                            } else {
                                "$permName permission for ${config.name}"
                            },
                            resourceType = existingResourceType
                        )
                        existingResourceType.permissions.add(permission)
                    }
                    resourceTypeRepository.save(existingResourceType)
                    logger.info("✅ Added ${missing.size} missing permissions to ResourceType: ${config.name}")
                }
            }
        }
        
        // Create system:*:* wildcard permission (for SUPER_ADMIN)
        if (resourceTypeRepository.findResourceTypeByNameAndScope("*", "system") == null) {
            val systemWildcardResourceType = ResourceType(
                name = "*",
                description = "System wildcard for all resource types",
                scope = "system"
            )
            resourceTypeRepository.save(systemWildcardResourceType)
            
            val systemWildcardPermission = Permission(
                name = "*",
                description = "System wildcard - all permissions on all resources (system-level)",
                resourceType = systemWildcardResourceType
            )
            systemWildcardResourceType.permissions.add(systemWildcardPermission)
            resourceTypeRepository.save(systemWildcardResourceType)
            logger.info("✅ Created system wildcard permission system:*:*")
        }
        
        // Create app:*:* wildcard permission (for TENANT_ADMIN)
        if (resourceTypeRepository.findResourceTypeByNameAndScope("*", "app") == null) {
            val appWildcardResourceType = ResourceType(
                name = "*",
                description = "App wildcard for all tenant-scoped resource types",
                scope = "app"
            )
            resourceTypeRepository.save(appWildcardResourceType)
            
            val appWildcardPermission = Permission(
                name = "*",
                description = "App wildcard - all permissions on all app-scoped resources (tenant-level)",
                resourceType = appWildcardResourceType
            )
            appWildcardResourceType.permissions.add(appWildcardPermission)
            resourceTypeRepository.save(appWildcardResourceType)
            logger.info("✅ Created app wildcard permission app:*:*")
        }
    }

    @Transactional
    fun initializeSuperAdminRole() {
        if (roleRepository.existsByNameAndTenantId("SUPER_ADMIN", "*")) {
            logger.info("⚠️  Super admin role already exists")
            return
        }
        
        val superAdminRole = Role(
            name = "SUPER_ADMIN",
            description = "Super administrator with full system access across all tenants (uses system:*:* wildcard permission)",
            tenantId = "*"
        )
        roleRepository.save(superAdminRole)
        logger.info("✅ Created SUPER_ADMIN role with tenantId='*'")
        
        // Assign global wildcard permission system:*:* for complete system access
        val wildcardResourceType = resourceTypeRepository.findResourceTypeByNameAndScope("*", "system")
            ?: throw IllegalStateException("System wildcard resource type (*, system) must be created before SUPER_ADMIN role")
        
        val globalWildcardPermission = wildcardResourceType.permissions.firstOrNull { it.name == "*" }
            ?: throw IllegalStateException("Global wildcard permission (system:*:*) must exist")
        
        val rolePermission = RolePermission(
            role = superAdminRole,
            permission = globalWildcardPermission,
            scope = "*",
            resource = "*",
            action = "*",
            id = PermissionRoleId(
                roleId = superAdminRole.id,
                permissionId = globalWildcardPermission.id,
                resourceIdentifier = "*"
            )
        )
        rolePermissionRepository.save(rolePermission)
        logger.info("✅ Assigned system:*:* (global wildcard) permission to SUPER_ADMIN - grants all permissions on all resources")
    }

    @Transactional
    fun initializeSuperAdminUser(): UUID {
        val resolvedPassword = adminPassword
            ?: throw IllegalStateException(
                "Super admin password not configured. Set APP_ADMIN_PASSWORD environment variable or app.admin.password property."
            )
        
        val existingUser = userRepository.findByEmail(adminEmail)
        if (existingUser != null) {
            if (userTenantRepository.isUserInTenant(existingUser.id, "*")) {
                logger.info("⚠️  Super admin user already exists in wildcard tenant")
                return existingUser.id
            }
            val userTenant = UserTenant(userId = existingUser.id, tenantId = "*")
            userTenantRepository.save(userTenant)
            logger.info("✅ Added existing admin user to wildcard tenant")
            return existingUser.id
        }
        
        val adminUser = User(
            id = UUID.fromString("00000000-0000-0000-0000-00000000001"),
            email = adminEmail,
            password = passwordEncoder.encode(resolvedPassword)
        )
        val savedUser = userRepository.save(adminUser)
        
        val userTenant = UserTenant(userId = savedUser.id, tenantId = "*")
        userTenantRepository.save(userTenant)
        
        logger.info("✅ Created super admin user (ID: ${savedUser.id}) and assigned to wildcard tenant")
        return savedUser.id
    }
    
    @Transactional
    fun assignSuperAdminRole(adminUserId: UUID) {
        userRepository.findById(adminUserId).orElse(null) ?: return
        
        val superAdminRole = roleRepository.findByNameAndTenantId("SUPER_ADMIN", "*") ?: return
        
        val existingAssignment = principalRoleRepository.findById(
            PrincipalRoleId(
                principal = adminUserId.toString(),
                roleId = superAdminRole.id
            )
        )
        
        if (existingAssignment.isEmpty) {
            val principalRole = PrincipalRole(
                id = PrincipalRoleId(
                    principal = adminUserId.toString(),
                    roleId = superAdminRole.id
                ),
                principalType = PrincipalType.USER,
                role = superAdminRole
            )
            principalRoleRepository.save(principalRole)
            logger.info("✅ Assigned SUPER_ADMIN role to admin user")
        }
        
        logger.warn("""
            ╔════════════════════════════════════════════════════════════╗
            ║  🚨 SUPER ADMIN CREATED                                    ║
            ║                                                            ║
            ║  Email:    $adminEmail                                     ║
            ║                                                            ║
            ║  ⚠️  Credentials loaded from environment config.          ║
            ║  This account has FULL ACCESS to ALL tenants (tenantId=*).║
            ╚════════════════════════════════════════════════════════════╝
        """.trimIndent())
    }

    /**
     * Creates the EXPENSE_SERVICE_ROLE in the wildcard tenant (*).
     * This role should be assigned to the Expense Service M2M client to allow it to:
     * - Register expense resource types globally (system:resource_type:create)
     * - Create tenant-specific roles (app:role:create)
     * - Assign roles to users during org setup (app:role:assign)
     *
     * See README for how to assign this role to the Expense Service service client.
     */
    @Transactional
    fun initializeExpenseServiceRole() {
        initializeServiceRole(
            roleName = "EXPENSE_SERVICE_ROLE",
            description = "Role for Expense Service M2M client. Grants minimal permissions to bootstrap orgs.",
            required = listOf(
                ServicePermissionRef("system", "RESOURCE_TYPE", "CREATE"),
                ServicePermissionRef("app", "ROLE", "CREATE"),
                ServicePermissionRef("app", "ROLE", "ASSIGN"),
                ServicePermissionRef("app", "ROLE", "READ"),
                ServicePermissionRef("app", "USER", "INVITE")
            )
        )
    }

    @Transactional
    fun bootstrapConfiguredServiceClients(properties: ServiceClientBootstrapProperties) {
        if (properties.clients.isEmpty()) {
            logger.info("ℹ️  Service client bootstrap enabled, but no clients are configured")
            return
        }

        properties.clients.forEach { config ->
            if (config.clientId.isBlank() || config.clientSecret.isBlank() || config.tenantId == null) {
                logger.warn("Skipping invalid bootstrap service client config. clientId='{}' tenantId='{}'", config.clientId, config.tenantId)
                return@forEach
            }

            val serviceClient = ensureServiceClient(
                clientId = config.clientId,
                clientSecret = config.clientSecret,
                name = config.name.ifBlank { config.clientId },
                description = config.description,
                tenantId = config.tenantId!!,
                createdBy = properties.createdBy,
                syncSecretOnStartup = properties.syncSecretsOnStartup
            )

            config.roles.forEach { roleName ->
                ensurePrincipalAssignedToRole(
                    principal = serviceClient.id.toString(),
                    principalType = PrincipalType.SERVICE_CLIENT,
                    roleName = roleName,
                    tenantId = "*"
                )
            }

            logger.info("✅ Ensured bootstrap service client '{}' with roles {}", config.clientId, config.roles)
        }
    }

    @Transactional
    fun initializeServiceRole(
        roleName: String,
        description: String,
        required: List<ServicePermissionRef>
    ) {
        if (roleRepository.existsByNameAndTenantId(roleName, "*")) {
            logger.info("⚠️  $roleName already exists")
            return
        }

        val role = Role(
            name = roleName,
            description = description,
            tenantId = "*"
        )
        roleRepository.save(role)

        required.forEach { ref ->
            val rt = resourceTypeRepository.findResourceTypeByNameAndScope(ref.resourceType, ref.scope)
            if (rt == null) {
                logger.warn("ResourceType ${ref.scope}:${ref.resourceType} not found — skipping ${ref.permName}")
                return@forEach
            }
            val perm = rt.permissions.find { it.name == ref.permName }
            if (perm == null) {
                logger.warn("Permission ${ref.permName} not found on ${ref.resourceType} — skipping")
                return@forEach
            }
            val rp = RolePermission(
                role = role,
                permission = perm,
                scope = ref.scope.lowercase(),
                resource = ref.resourceType.lowercase(),
                action = ref.permName.lowercase(),
                id = PermissionRoleId(roleId = role.id, permissionId = perm.id, resourceIdentifier = "*")
            )
            rolePermissionRepository.save(rp)
            logger.info("✅ Added ${ref.scope}:${ref.resourceType.lowercase()}:${ref.permName.lowercase()} to $roleName")
        }

        logger.info("✅ Created $roleName")
    }

    @Transactional
    fun ensureServiceClient(
        clientId: String,
        clientSecret: String,
        name: String,
        description: String?,
        tenantId: String,
        createdBy: String,
        syncSecretOnStartup: Boolean
    ): ServiceClient {
        val existing = serviceClientRepository.findByClientId(clientId)
        if (existing == null) {
            val created = ServiceClient(
                clientId = clientId,
                clientSecretHash = passwordEncoder.encode(clientSecret),
                name = name,
                description = description,
                tenantId = tenantId,
                createdBy = createdBy
            )
            val saved = serviceClientRepository.save(created)
            logger.info("✅ Created bootstrap service client '{}'", clientId)
            return saved
        }

        if (syncSecretOnStartup && !passwordEncoder.matches(clientSecret, existing.clientSecretHash)) {
            val updated = ServiceClient(
                id = existing.id,
                clientId = existing.clientId,
                clientSecretHash = passwordEncoder.encode(clientSecret),
                name = existing.name,
                description = existing.description,
                tenantId = existing.tenantId,
                isActive = existing.isActive,
                createdAt = existing.createdAt,
                createdBy = existing.createdBy,
                lastUsedAt = existing.lastUsedAt,
                expiresAt = existing.expiresAt
            )
            logger.info("✅ Synced bootstrap secret for service client '{}'", clientId)
            return serviceClientRepository.save(updated)
        }

        return existing
    }

    @Transactional
    fun ensurePrincipalAssignedToRole(
        principal: String,
        principalType: PrincipalType,
        roleName: String,
        tenantId: String
    ) {
        val role = roleRepository.findByNameAndTenantId(roleName, tenantId)
            ?: run {
                logger.warn("Role {} in tenant {} not found — skipping assignment", roleName, tenantId)
                return
            }

        val principalRoleId = PrincipalRoleId(principal = principal, roleId = role.id)
        if (principalRoleRepository.findById(principalRoleId).isPresent) {
            return
        }

        principalRoleRepository.save(
            PrincipalRole(
                id = principalRoleId,
                principalType = principalType,
                role = role
            )
        )
        logger.info("✅ Assigned role '{}' to principal '{}'", roleName, principal)
    }

    data class ServicePermissionRef(val scope: String, val resourceType: String, val permName: String)
}
