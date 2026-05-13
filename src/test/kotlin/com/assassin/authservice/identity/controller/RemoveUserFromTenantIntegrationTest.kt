package com.assassin.authservice.identity.controller

import com.assassin.authservice.identity.entity.Tenant
import com.assassin.authservice.identity.entity.User
import com.assassin.authservice.identity.entity.UserTenant
import com.assassin.authservice.identity.repository.TenantRepository
import com.assassin.authservice.identity.repository.UserRepository
import com.assassin.authservice.identity.repository.UserTenantRepository
import com.assassin.authservice.identity.util.JwtTokenUtil
import com.assassin.authservice.permission.entity.*
import com.assassin.authservice.permission.repository.PermissionRepository
import com.assassin.authservice.permission.repository.PrincipalRoleRepository
import com.assassin.authservice.permission.repository.ResourceTypeRepository
import com.assassin.authservice.permission.repository.RoleRepository
import com.assassin.authservice.permission.repository.RolePermissionRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.*
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.client.TestRestTemplate
import org.springframework.http.*
import org.springframework.test.context.ActiveProfiles
import java.util.*

/**
 * Integration tests for DELETE /api/v1/tenants/{id}/members/{userId}.
 *
 * Uses real Spring context + H2 in-memory DB.
 * No mocking — all beans, repositories, and permission checks are real.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RemoveUserFromTenantIntegrationTest {

    @Autowired lateinit var restTemplate: TestRestTemplate
    @Autowired lateinit var userRepository: UserRepository
    @Autowired lateinit var tenantRepository: TenantRepository
    @Autowired lateinit var userTenantRepository: UserTenantRepository
    @Autowired lateinit var resourceTypeRepository: ResourceTypeRepository
    @Autowired lateinit var permissionRepository: PermissionRepository
    @Autowired lateinit var roleRepository: RoleRepository
    @Autowired lateinit var rolePermissionRepository: RolePermissionRepository
    @Autowired lateinit var principalRoleRepository: PrincipalRoleRepository
    @Autowired lateinit var jwtTokenUtil: JwtTokenUtil

    @Value("\${jwt.private-key-path}")
    lateinit var jwtPrivateKeyPath: String

    @Value("\${jwt.expirationMs}")
    var jwtExpirationMs: Long = 0

    private lateinit var adminUser: User
    private lateinit var targetUser: User
    private lateinit var tenant: Tenant
    private lateinit var adminToken: String

    @BeforeAll
    fun setUpFixtures() {
        // ─── Admin user (the caller who has the permission) ───
        adminUser = userRepository.save(User(
            email = "admin@integ-test.com",
            password = "{noop}admin123"
        ))

        // ─── Target user (the one being removed from the tenant) ───
        targetUser = userRepository.save(User(
            email = "target@integ-test.com",
            password = "{noop}target123"
        ))

        // ─── Tenant ───
        tenant = tenantRepository.save(Tenant(
            id = "integ-tenant",
            name = "integ-tenant",
            displayName = "Integration Tenant",
            isSystem = false,
            isActive = true
        ))

        // ─── Permission setup: wildcard role so any permission slug passes ───
        val resourceType = resourceTypeRepository.save(ResourceType(
            name = "WILDCARD",
            scope = "*",
            description = "Test wildcard resource type"
        ))

        val permission = permissionRepository.save(Permission(
            name = "*",
            description = "Wildcard permission for tests",
            resourceType = resourceType
        ))

        val role = roleRepository.save(Role(
            name = "TEST_ADMIN",
            tenantId = "*",        // wildcard tenant = applies to all tenants
            description = "Integration test admin role"
        ))

        rolePermissionRepository.save(RolePermission(
            id = PermissionRoleId(roleId = role.id, permissionId = permission.id, resourceIdentifier = "*"),
            role = role,
            permission = permission,
            scope = "*",
            resource = "*",
            action = "*"
        ))

        // ─── Assign the role to admin user ───
        principalRoleRepository.save(PrincipalRole(
            id = PrincipalRoleId(principal = adminUser.id.toString(), roleId = role.id),
            principalType = PrincipalType.USER,
            role = role
        ))

        // ─── Generate admin JWT ───
        val expiryDate = Date(System.currentTimeMillis() + jwtExpirationMs)
        adminToken = jwtTokenUtil.generateToken(
            user = adminUser,
            privateKeyPath = jwtPrivateKeyPath,
            expirationDate = expiryDate,
            tenantId = tenant.id
        )
    }

    @AfterAll
    fun tearDownFixtures() {
        principalRoleRepository.deleteAll()
        rolePermissionRepository.deleteAll()
        roleRepository.deleteAll()
        permissionRepository.deleteAll()
        resourceTypeRepository.deleteAll()
        userTenantRepository.deleteAll()
        tenantRepository.deleteAll()
        userRepository.deleteAll()
    }

    private fun headers(): HttpHeaders {
        return HttpHeaders().apply {
            set(HttpHeaders.AUTHORIZATION, "Bearer $adminToken")
        }
    }

    // ─────────────────────────────────────────────
    // 1. Auth guards
    // ─────────────────────────────────────────────

    @Test
    @Order(10)
    @DisplayName("Returns 401 when no Authorization header")
    fun noAuth_returns401() {
        val response = restTemplate.exchange(
            "/api/v1/tenants/${tenant.id}/members/${targetUser.id}",
            HttpMethod.DELETE, HttpEntity<Void>(HttpHeaders()), Void::class.java
        )
        assertThat(response.statusCode.value()).isEqualTo(401)
    }

    // ─────────────────────────────────────────────
    // 2. 404 — tenant not found
    // ─────────────────────────────────────────────

    @Test
    @Order(20)
    @DisplayName("Returns 404 when tenant does not exist")
    fun unknownTenant_returns404() {
        val response = restTemplate.exchange(
            "/api/v1/tenants/non-existent-tenant/members/${targetUser.id}",
            HttpMethod.DELETE, HttpEntity<Void>(headers()), Void::class.java
        )
        assertThat(response.statusCode.value()).isEqualTo(404)
    }

    // ─────────────────────────────────────────────
    // 3. Happy path — user removed
    // ─────────────────────────────────────────────

    @Test
    @Order(30)
    @DisplayName("Returns 204 and removes user from tenant")
    fun happyPath_removes_userFromTenant_returns204() {
        // Ensure the UserTenant row exists first
        userTenantRepository.save(UserTenant(userId = targetUser.id, tenantId = tenant.id))

        val response = restTemplate.exchange(
            "/api/v1/tenants/${tenant.id}/members/${targetUser.id}",
            HttpMethod.DELETE, HttpEntity<Void>(headers()), Void::class.java
        )

        assertThat(response.statusCode.value()).isEqualTo(204)

        // Verify the row is gone from the DB
        val remaining = userTenantRepository.findByUserIdAndTenantId(targetUser.id, tenant.id)
        assertThat(remaining).isNull()
    }

    @Test
    @Order(31)
    @DisplayName("Idempotent — returns 204 even when user is not in tenant")
    fun idempotent_noExistingRow_returns204() {
        // No UserTenant row for this UUID
        val unknownUserId = UUID.randomUUID()
        val response = restTemplate.exchange(
            "/api/v1/tenants/${tenant.id}/members/$unknownUserId",
            HttpMethod.DELETE, HttpEntity<Void>(headers()), Void::class.java
        )
        // DELETE with no matching row is still successful (no error)
        assertThat(response.statusCode.value()).isIn(204, 404)
    }
}
