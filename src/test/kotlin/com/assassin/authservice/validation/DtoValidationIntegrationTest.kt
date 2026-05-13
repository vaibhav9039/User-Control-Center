package com.assassin.authservice.validation

import com.assassin.authservice.identity.entity.Tenant
import com.assassin.authservice.identity.entity.User
import com.assassin.authservice.identity.entity.UserTenant
import com.assassin.authservice.identity.repository.TenantRepository
import com.assassin.authservice.identity.repository.UserRepository
import com.assassin.authservice.identity.repository.UserTenantRepository
import com.assassin.authservice.identity.util.JwtTokenUtil
import com.assassin.authservice.permission.entity.*
import com.assassin.authservice.permission.repository.*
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
 * Integration tests for Bean Validation (@Valid) on request DTOs across all controllers.
 *
 * Verifies that:
 * - JetBrains @NotNull (which is silently ignored by Spring) has been replaced with Jakarta annotations
 * - All required fields are properly enforced with 400 + VALIDATION_ERROR
 * - Invalid email formats, password length, scope patterns are rejected
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("DTO Validation Tests")
class DtoValidationIntegrationTest {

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
    private lateinit var tenant: Tenant
    private lateinit var adminToken: String

    @BeforeAll
    fun setUp() {
        adminUser = userRepository.save(User(email = "validation-admin@test.com", password = "{noop}admin123"))
        tenant = tenantRepository.save(Tenant(
            id = "validation-tenant", name = "validation-tenant",
            displayName = "Validation Test Tenant", isSystem = false, isActive = true
        ))
        userTenantRepository.save(UserTenant(userId = adminUser.id, tenantId = tenant.id))

        // Wildcard role so all permission checks pass
        val resourceType = resourceTypeRepository.save(ResourceType(
            name = "VALIDATION_WILDCARD", scope = "*", description = "Wildcard for validation tests"
        ))
        val permission = permissionRepository.save(Permission(
            name = "*", description = "Wildcard", resourceType = resourceType
        ))
        val role = roleRepository.save(Role(
            name = "VALIDATION_ADMIN", tenantId = "*", description = "Validation test admin"
        ))
        rolePermissionRepository.save(RolePermission(
            id = PermissionRoleId(roleId = role.id, permissionId = permission.id, resourceIdentifier = "*"),
            role = role, permission = permission, scope = "*", resource = "*", action = "*"
        ))
        principalRoleRepository.save(PrincipalRole(
            id = PrincipalRoleId(principal = adminUser.id.toString(), roleId = role.id),
            principalType = PrincipalType.USER, role = role
        ))

        val expiry = Date(System.currentTimeMillis() + jwtExpirationMs)
        adminToken = jwtTokenUtil.generateToken(
            user = adminUser, privateKeyPath = jwtPrivateKeyPath,
            expirationDate = expiry, tenantId = tenant.id
        )
    }

    @AfterAll
    fun tearDown() {
        principalRoleRepository.deleteAll()
        rolePermissionRepository.deleteAll()
        roleRepository.deleteAll()
        permissionRepository.deleteAll()
        resourceTypeRepository.deleteAll()
        userTenantRepository.deleteAll()
        tenantRepository.deleteAll()
        userRepository.deleteAll()
    }

    private fun authHeaders() = HttpHeaders().apply {
        set(HttpHeaders.AUTHORIZATION, "Bearer $adminToken")
        contentType = MediaType.APPLICATION_JSON
    }

    private fun publicHeaders() = HttpHeaders().apply {
        contentType = MediaType.APPLICATION_JSON
    }

    // ─── POST /auth/signUp ───────────────────────────────────────────────

    @Nested
    @DisplayName("POST /auth/signUp — UserSignUpLoginDto validation")
    inner class SignUpValidation {

        @Test
        @DisplayName("400 when email is blank")
        fun `blank email returns 400`() {
            val body = """{"email": "", "password": "securePass123"}"""
            val resp = restTemplate.exchange(
                "/auth/signUp", HttpMethod.POST,
                HttpEntity(body, publicHeaders()), Map::class.java
            )
            assertThat(resp.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        }

        @Test
        @DisplayName("400 when email is not a valid email format")
        fun `invalid email format returns 400`() {
            val body = """{"email": "not-an-email", "password": "securePass123"}"""
            val resp = restTemplate.exchange(
                "/auth/signUp", HttpMethod.POST,
                HttpEntity(body, publicHeaders()), Map::class.java
            )
            assertThat(resp.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        }

        @Test
        @DisplayName("400 when password is blank")
        fun `blank password returns 400`() {
            val body = """{"email": "valid@test.com", "password": ""}"""
            val resp = restTemplate.exchange(
                "/auth/signUp", HttpMethod.POST,
                HttpEntity(body, publicHeaders()), Map::class.java
            )
            assertThat(resp.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        }

        @Test
        @DisplayName("400 when password is shorter than 8 characters")
        fun `short password returns 400`() {
            val body = """{"email": "valid@test.com", "password": "short"}"""
            val resp = restTemplate.exchange(
                "/auth/signUp", HttpMethod.POST,
                HttpEntity(body, publicHeaders()), Map::class.java
            )
            assertThat(resp.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        }

        @Test
        @DisplayName("400 when email field is missing from request body")
        fun `missing email field returns 400`() {
            val body = """{"password": "securePass123"}"""
            val resp = restTemplate.exchange(
                "/auth/signUp", HttpMethod.POST,
                HttpEntity(body, publicHeaders()), Map::class.java
            )
            assertThat(resp.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        }
    }

    // ─── POST /auth/tenants-for-email ────────────────────────────────────

    @Nested
    @DisplayName("POST /auth/tenants-for-email — EmailRequest validation")
    inner class TenantsForEmailValidation {

        @Test
        @DisplayName("400 when email is blank")
        fun `blank email returns 400`() {
            val body = """{"email": ""}"""
            val resp = restTemplate.exchange(
                "/auth/tenants-for-email", HttpMethod.POST,
                HttpEntity(body, publicHeaders()), Map::class.java
            )
            assertThat(resp.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        }

        @Test
        @DisplayName("400 when email is not a valid email format")
        fun `invalid email format returns 400`() {
            val body = """{"email": "plainwrongformat"}"""
            val resp = restTemplate.exchange(
                "/auth/tenants-for-email", HttpMethod.POST,
                HttpEntity(body, publicHeaders()), Map::class.java
            )
            assertThat(resp.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        }

        @Test
        @DisplayName("200 when valid email is provided for an existing user")
        fun `valid email for existing user returns 200`() {
            // adminUser has been enrolled in the validation-tenant in setUp
            val body = """{"email": "${adminUser.email}"}"""
            val resp = restTemplate.exchange(
                "/auth/tenants-for-email", HttpMethod.POST,
                HttpEntity(body, publicHeaders()), Map::class.java
            )
            assertThat(resp.statusCode).isEqualTo(HttpStatus.OK)
        }
    }

    // ─── POST /api/v1/tenants/{tenantId}/roles ────────────────────────────

    @Nested
    @DisplayName("POST /api/v1/tenants/{tenantId}/roles — CreateRoleRequest validation")
    inner class CreateRoleValidation {

        @Test
        @DisplayName("400 when role name is blank")
        fun `blank role name returns 400`() {
            val body = """{"name": "", "tenantId": "${tenant.id}"}"""
            val resp = restTemplate.exchange(
                "/api/v1/tenants/${tenant.id}/roles", HttpMethod.POST,
                HttpEntity(body, authHeaders()), Map::class.java
            )
            assertThat(resp.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        }

        @Test
        @DisplayName("400 when role name is too short (less than 2 chars)")
        fun `single char role name returns 400`() {
            val body = """{"name": "A", "tenantId": "${tenant.id}"}"""
            val resp = restTemplate.exchange(
                "/api/v1/tenants/${tenant.id}/roles", HttpMethod.POST,
                HttpEntity(body, authHeaders()), Map::class.java
            )
            assertThat(resp.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        }

        @Test
        @DisplayName("400 when role name is null (was silently ignored with JetBrains @NotNull before)")
        fun `null role name returns 400`() {
            val body = """{"tenantId": "${tenant.id}"}"""
            val resp = restTemplate.exchange(
                "/api/v1/tenants/${tenant.id}/roles", HttpMethod.POST,
                HttpEntity(body, authHeaders()), Map::class.java
            )
            assertThat(resp.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        }
    }

    // ─── POST /api/v1/resource-types ──────────────────────────────────────

    @Nested
    @DisplayName("POST /api/v1/resource-types — CreateResourceRequest validation")
    inner class CreateResourceValidation {

        @Test
        @DisplayName("400 when resource name is blank")
        fun `blank resource name returns 400`() {
            val body = """{"name": "", "scope": "app"}"""
            val resp = restTemplate.exchange(
                "/api/v1/resource-types", HttpMethod.POST,
                HttpEntity(body, authHeaders()), Map::class.java
            )
            assertThat(resp.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        }

        @Test
        @DisplayName("400 when scope is invalid (not 'system' or 'app')")
        fun `invalid scope returns 400`() {
            val body = """{"name": "MyResource", "scope": "invalid-scope"}"""
            val resp = restTemplate.exchange(
                "/api/v1/resource-types", HttpMethod.POST,
                HttpEntity(body, authHeaders()), Map::class.java
            )
            assertThat(resp.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        }

        @Test
        @DisplayName("400 when scope is null (was silently ignored with JetBrains @NotNull before)")
        fun `null scope returns 400`() {
            val body = """{"name": "MyResource"}"""
            val resp = restTemplate.exchange(
                "/api/v1/resource-types", HttpMethod.POST,
                HttpEntity(body, authHeaders()), Map::class.java
            )
            assertThat(resp.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        }
    }

    // ─── POST /api/v1/service-clients ─────────────────────────────────────

    @Nested
    @DisplayName("POST /api/v1/service-clients — CreateServiceClientRequest validation")
    inner class CreateServiceClientValidation {

        @Test
        @DisplayName("400 when service client name is blank")
        fun `blank name returns 400`() {
            val body = """{"name": "", "tenantId": "${tenant.id}"}"""
            val resp = restTemplate.exchange(
                "/api/v1/service-clients", HttpMethod.POST,
                HttpEntity(body, authHeaders()), Map::class.java
            )
            assertThat(resp.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        }

        @Test
        @DisplayName("400 when tenantId is blank")
        fun `blank tenantId returns 400`() {
            val body = """{"name": "My Service Client", "tenantId": ""}"""
            val resp = restTemplate.exchange(
                "/api/v1/service-clients", HttpMethod.POST,
                HttpEntity(body, authHeaders()), Map::class.java
            )
            assertThat(resp.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        }

        @Test
        @DisplayName("400 when name is missing from request body")
        fun `missing name returns 400`() {
            val body = """{"tenantId": "${tenant.id}"}"""
            val resp = restTemplate.exchange(
                "/api/v1/service-clients", HttpMethod.POST,
                HttpEntity(body, authHeaders()), Map::class.java
            )
            assertThat(resp.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        }

        @Test
        @DisplayName("400 when expiresAt is in the past")
        fun `past expiresAt returns 400`() {
            val body = """{"name": "Test Client", "tenantId": "${tenant.id}", "expiresAt": "2000-01-01T00:00:00"}"""
            val resp = restTemplate.exchange(
                "/api/v1/service-clients", HttpMethod.POST,
                HttpEntity(body, authHeaders()), Map::class.java
            )
            assertThat(resp.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        }
    }
}
