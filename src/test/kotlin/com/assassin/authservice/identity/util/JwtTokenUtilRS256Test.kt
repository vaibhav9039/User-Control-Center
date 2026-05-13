package com.assassin.authservice.identity.util

import com.assassin.authservice.identity.entity.User
import com.assassin.authservice.permission.entity.PrincipalType
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.SignatureAlgorithm
import org.assertj.core.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.core.io.ResourceLoader
import org.springframework.test.context.ActiveProfiles
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.PublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.RSAPrivateCrtKeySpec
import java.security.spec.RSAPublicKeySpec
import java.util.*

/**
 * Unit tests for JwtTokenUtil RS256 implementation.
 *
 * Verifies that:
 * - Private key loading from classpath works
 * - Token generation with RS256 signature works
 * - Token validation and claims extraction works
 * - Public key extraction from private key works (for User Service self-validation)
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("JwtTokenUtil — RS256 Token Generation and Validation")
class JwtTokenUtilRS256Test {

    @Autowired
    private lateinit var jwtTokenUtil: JwtTokenUtil

    @Autowired
    private lateinit var resourceLoader: ResourceLoader

    private val testPrivateKeyPath = "classpath:user-service-private-key.pem"
    private lateinit var testUser: User

    @BeforeEach
    fun setupTest() {
        testUser = User(
            id = UUID.randomUUID(),
            email = "test@example.com",
            password = "hashed-password"
        )
    }

    @Test
    @DisplayName("Should generate valid RS256 JWT token for user")
    fun shouldGenerateValidRS256Token() {
        val expirationDate = Date(System.currentTimeMillis() + 3600000)
        val permissions = listOf("expense:report:write:own", "expense:report:approve")

        val token = jwtTokenUtil.generateToken(
            user = testUser,
            privateKeyPath = testPrivateKeyPath,
            expirationDate = expirationDate,
            tenantId = "tenant-123",
            permissions = permissions
        )

        assertThat(token).isNotBlank()
        assertThat(token.split(".")).hasSize(3) // JWS has 3 parts
    }

    @Test
    @DisplayName("Should extract user ID from valid token")
    fun shouldExtractUserIdFromToken() {
        val expirationDate = Date(System.currentTimeMillis() + 3600000)

        val token = jwtTokenUtil.generateToken(
            user = testUser,
            privateKeyPath = testPrivateKeyPath,
            expirationDate = expirationDate,
            tenantId = "tenant-123"
        )

        val extractedUserId = jwtTokenUtil.getUserIdFromToken(token, testPrivateKeyPath)
        assertThat(extractedUserId).isEqualTo(testUser.id)
    }

    @Test
    @DisplayName("Should extract tenant from token")
    fun shouldExtractTenantFromToken() {
        val tenantId = "tenant-xyz"
        val expirationDate = Date(System.currentTimeMillis() + 3600000)

        val token = jwtTokenUtil.generateToken(
            user = testUser,
            privateKeyPath = testPrivateKeyPath,
            expirationDate = expirationDate,
            tenantId = tenantId
        )

        val extractedTenantId = jwtTokenUtil.getTenantFromToken(token, testPrivateKeyPath)
        assertThat(extractedTenantId).isEqualTo(tenantId)
    }

    @Test
    @DisplayName("Should include permissions in token claims")
    fun shouldIncludePermissionsInToken() {
        val permissions = listOf("expense:org:admin", "expense:settings:write")
        val expirationDate = Date(System.currentTimeMillis() + 3600000)

        val token = jwtTokenUtil.generateToken(
            user = testUser,
            privateKeyPath = testPrivateKeyPath,
            expirationDate = expirationDate,
            tenantId = "tenant-123",
            permissions = permissions
        )

        val claims = jwtTokenUtil.extractAllClaims(token, testPrivateKeyPath)
        @Suppress("UNCHECKED_CAST")
        val extractedPermissions = claims["permissions"] as List<String>?
        assertThat(extractedPermissions).isEqualTo(permissions)
    }

    @Test
    @DisplayName("Should validate non-expired token")
    fun shouldValidateNonExpiredToken() {
        val expirationDate = Date(System.currentTimeMillis() + 3600000)

        val token = jwtTokenUtil.generateToken(
            user = testUser,
            privateKeyPath = testPrivateKeyPath,
            expirationDate = expirationDate,
            tenantId = "tenant-123"
        )

        val isValid = jwtTokenUtil.validateToken(token, testPrivateKeyPath)
        assertThat(isValid).isTrue()
    }

    @Test
    @DisplayName("Should reject expired token")
    fun shouldRejectExpiredToken() {
        val expirationDate = Date(System.currentTimeMillis() - 1000) // Expired 1 second ago

        val token = jwtTokenUtil.generateToken(
            user = testUser,
            privateKeyPath = testPrivateKeyPath,
            expirationDate = expirationDate,
            tenantId = "tenant-123"
        )

        val isValid = jwtTokenUtil.validateToken(token, testPrivateKeyPath)
        assertThat(isValid).isFalse()
    }

    @Test
    @DisplayName("Should set principal type to USER for generated user tokens")
    fun shouldSetPrincipalTypeToUser() {
        val expirationDate = Date(System.currentTimeMillis() + 3600000)

        val token = jwtTokenUtil.generateToken(
            user = testUser,
            privateKeyPath = testPrivateKeyPath,
            expirationDate = expirationDate,
            tenantId = "tenant-123"
        )

        val principalType = jwtTokenUtil.getPrincipalType(token, testPrivateKeyPath)
        assertThat(principalType).isEqualTo(PrincipalType.USER)
    }

    @Test
    @DisplayName("Should extract email from token claims")
    fun shouldExtractEmailFromToken() {
        val expirationDate = Date(System.currentTimeMillis() + 3600000)

        val token = jwtTokenUtil.generateToken(
            user = testUser,
            privateKeyPath = testPrivateKeyPath,
            expirationDate = expirationDate,
            tenantId = "tenant-123"
        )

        val claims = jwtTokenUtil.extractAllClaims(token, testPrivateKeyPath)
        assertThat(claims["email"]).isEqualTo(testUser.email)
    }

    @Test
    @DisplayName("Should generate valid service client token with RS256")
    fun shouldGenerateValidServiceClientToken() {
        val serviceClientId = UUID.randomUUID()
        val clientId = "expense-service"
        val tenantId = "*"
        val expirationDate = Date(System.currentTimeMillis() + 3600000)

        val token = jwtTokenUtil.generateServiceClientToken(
            serviceClientId = serviceClientId,
            clientId = clientId,
            tenantId = tenantId,
            privateKeyPath = testPrivateKeyPath,
            expirationDate = expirationDate
        )

        assertThat(token).isNotBlank()
        
        val extractedId = jwtTokenUtil.getUserIdFromToken(token, testPrivateKeyPath)
        assertThat(extractedId).isEqualTo(serviceClientId)

        val principalType = jwtTokenUtil.getPrincipalType(token, testPrivateKeyPath)
        assertThat(principalType).isEqualTo(PrincipalType.SERVICE_CLIENT)

        val claims = jwtTokenUtil.extractAllClaims(token, testPrivateKeyPath)
        assertThat(claims["client_id"]).isEqualTo(clientId)
        assertThat(claims["tenant"]).isEqualTo(tenantId)
    }

    @Test
    @DisplayName("Should use correct issuer in token")
    fun shouldUseCorrectIssuer() {
        val expirationDate = Date(System.currentTimeMillis() + 3600000)

        val token = jwtTokenUtil.generateToken(
            user = testUser,
            privateKeyPath = testPrivateKeyPath,
            expirationDate = expirationDate,
            tenantId = "tenant-123"
        )

        val claims = jwtTokenUtil.extractAllClaims(token, testPrivateKeyPath)
        assertThat(claims.issuer).isEqualTo("user-service")
    }

    @Test
    @DisplayName("Should handle tokens without tenant (nil tenant)")
    fun shouldHandleTokensWithoutTenant() {
        val expirationDate = Date(System.currentTimeMillis() + 3600000)

        val token = jwtTokenUtil.generateToken(
            user = testUser,
            privateKeyPath = testPrivateKeyPath,
            expirationDate = expirationDate,
            tenantId = null // No tenant
        )

        val tenantFromToken = jwtTokenUtil.getTenantFromToken(token, testPrivateKeyPath)
        assertThat(tenantFromToken).isEqualTo("*") // Default when tenant is missing
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Public Key Extraction & Validation Tests
    // Proves that User Service can derive the public key from the private key
    // and that any token signed with the private key is valid when checked with
    // the extracted public key (same guarantee Expense Service relies on).
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Should extract RSA public key from private key")
    fun shouldExtractPublicKeyFromPrivateKey() {
        val privateKey = loadPrivateKeyFromClasspath(testPrivateKeyPath)
        val publicKey = extractPublicKeyFromPrivate(privateKey)

        assertThat(publicKey).isNotNull()
        assertThat(publicKey.algorithm).isEqualTo("RSA")
        assertThat(publicKey.encoded).isNotEmpty()
    }

    @Test
    @DisplayName("Should validate token signed with private key using extracted public key")
    fun shouldValidateTokenWithExtractedPublicKey() {
        val expirationDate = Date(System.currentTimeMillis() + 3600000)

        // Step 1: Generate token with private key
        val token = jwtTokenUtil.generateToken(
            user = testUser,
            privateKeyPath = testPrivateKeyPath,
            expirationDate = expirationDate,
            tenantId = "tenant-123"
        )

        // Step 2: Load private key and derive its public key
        val privateKey = loadPrivateKeyFromClasspath(testPrivateKeyPath)
        val publicKey = extractPublicKeyFromPrivate(privateKey)

        // Step 3: Validate token using extracted public key (exactly how Expense Service works)
        val claims = Jwts.parserBuilder()
            .setSigningKey(publicKey)
            .requireIssuer("user-service")
            .build()
            .parseClaimsJws(token)
            .body

        assertThat(claims.subject).isEqualTo(testUser.id.toString())
        assertThat(claims["email"]).isEqualTo(testUser.email)
        assertThat(claims["tenant"]).isEqualTo("tenant-123")
        assertThat(claims.issuer).isEqualTo("user-service")
    }

    @Test
    @DisplayName("Should validate all claims with extracted public key")
    fun shouldValidateAllClaimsWithExtractedPublicKey() {
        val permissions = listOf("expense:report:write:own", "expense:report:approve")
        val expirationDate = Date(System.currentTimeMillis() + 3600000)

        // Generate token with private key
        val token = jwtTokenUtil.generateToken(
            user = testUser,
            privateKeyPath = testPrivateKeyPath,
            expirationDate = expirationDate,
            tenantId = "tenant-abc",
            permissions = permissions
        )

        // Derive public key and validate — proves private/public key pair matches
        val privateKey = loadPrivateKeyFromClasspath(testPrivateKeyPath)
        val publicKey = extractPublicKeyFromPrivate(privateKey)

        val claims = Jwts.parserBuilder()
            .setSigningKey(publicKey)
            .requireIssuer("user-service")
            .build()
            .parseClaimsJws(token)
            .body

        assertThat(claims.subject).isEqualTo(testUser.id.toString())
        assertThat(claims["email"]).isEqualTo(testUser.email)
        assertThat(claims["tenant"]).isEqualTo("tenant-abc")
        assertThat(claims["principal_type"]).isEqualTo("USER")
        @Suppress("UNCHECKED_CAST")
        assertThat(claims["permissions"] as List<String>).isEqualTo(permissions)
    }

    @Test
    @DisplayName("Should reject tampered token when validating with extracted public key")
    fun shouldRejectTamperedTokenWithPublicKey() {
        val expirationDate = Date(System.currentTimeMillis() + 3600000)

        val token = jwtTokenUtil.generateToken(
            user = testUser,
            privateKeyPath = testPrivateKeyPath,
            expirationDate = expirationDate,
            tenantId = "tenant-123"
        )

        // Tamper with the payload part of the JWT
        val parts = token.split(".")
        val tamperedToken = "${parts[0]}.tampered-payload.${parts[2]}"

        val privateKey = loadPrivateKeyFromClasspath(testPrivateKeyPath)
        val publicKey = extractPublicKeyFromPrivate(privateKey)

        assertThatThrownBy {
            Jwts.parserBuilder()
                .setSigningKey(publicKey)
                .build()
                .parseClaimsJws(tamperedToken)
        }.isNotNull()
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helper utilities
    // ─────────────────────────────────────────────────────────────────────────

    private fun loadPrivateKeyFromClasspath(path: String): PrivateKey {
        val resource = resourceLoader.getResource(path)
        resource.inputStream.use { inputStream ->
            val pem = inputStream.readBytes().decodeToString()
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replace("\r", "")
                .replace("\n", "")
            val decoded = java.util.Base64.getDecoder().decode(pem)
            return KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(decoded))
        }
    }

    private fun extractPublicKeyFromPrivate(privateKey: PrivateKey): PublicKey {
        val keyFactory = KeyFactory.getInstance("RSA")
        val crtSpec = keyFactory.getKeySpec(privateKey, RSAPrivateCrtKeySpec::class.java)
        val publicKeySpec = RSAPublicKeySpec(crtSpec.modulus, crtSpec.publicExponent)
        return keyFactory.generatePublic(publicKeySpec)
    }
}
