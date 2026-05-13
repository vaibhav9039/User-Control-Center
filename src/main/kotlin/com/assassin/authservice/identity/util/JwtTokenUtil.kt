package com.assassin.authservice.identity.util

import com.assassin.authservice.permission.entity.PrincipalType
import io.jsonwebtoken.Claims
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.SignatureAlgorithm
import io.jsonwebtoken.io.Decoders
import io.jsonwebtoken.security.Keys
import com.assassin.authservice.identity.entity.User
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.core.io.ResourceLoader
import org.springframework.stereotype.Component
import java.io.InputStream
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import java.util.*
import javax.crypto.SecretKey

@Component
class JwtTokenUtil(private val resourceLoader: ResourceLoader) {

    private val LOGGER: Logger = LoggerFactory.getLogger(JwtTokenUtil::class.java)
    
    companion object {
        const val ISSUER = "user-service"
    }

    private fun loadPrivateKey(path: String): PrivateKey {
        return try {
            val resource = resourceLoader.getResource(path)
            resource.inputStream.use { inputStream ->
                val pem = inputStream.readBytes().decodeToString()
                    .replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "")
                    .replace("\r", "")
                    .replace("\n", "")
                val decoded = Base64.getDecoder().decode(pem)
                val spec = PKCS8EncodedKeySpec(decoded)
                KeyFactory.getInstance("RSA").generatePrivate(spec)
            }
        } catch (e: Exception) {
            throw IllegalStateException("Failed to load RS256 private key from: $path", e)
        }
    }

    fun generateToken(user: User, privateKeyPath: String, expirationDate: Date, tenantId: String?, issuer: String = ISSUER, permissions: List<String> = emptyList()): String {
        val privateKey = loadPrivateKey(privateKeyPath)
        val builder = Jwts.builder()
            .setIssuer(issuer)
            .setSubject(user.id.toString())
            .claim("email", user.email)
            .claim("principal_type", PrincipalType.USER.name)
            .setIssuedAt(Date())
            .setExpiration(expirationDate)
        if (tenantId != null) {
            builder.claim("tenant", tenantId)
        }
        if (permissions.isNotEmpty()) {
            builder.claim("permissions", permissions)
        }
        return builder.signWith(privateKey, SignatureAlgorithm.RS256).compact()
    }
    
    fun generateServiceClientToken(
        serviceClientId: UUID,
        clientId: String,
        tenantId: String,
        privateKeyPath: String,
        expirationDate: Date,
        issuer: String = ISSUER
    ): String {
        val privateKey = loadPrivateKey(privateKeyPath)
        return Jwts.builder()
            .setIssuer(issuer)
            .setSubject(serviceClientId.toString())
            .claim("client_id", clientId)
            .claim("tenant", tenantId)
            .claim("principal_type", PrincipalType.SERVICE_CLIENT.name)
            .setIssuedAt(Date())
            .setExpiration(expirationDate)
            .signWith(privateKey, SignatureAlgorithm.RS256)
            .compact()
    }

    fun getTenantFromToken(token: String, publicKeyPath: String): String {
        val claims = extractAllClaims(token, publicKeyPath)
        return claims["tenant"] as? String ?: "*"
    }
    
    fun getPrincipalType(token: String, publicKeyPath: String): PrincipalType {
        val claims = extractAllClaims(token, publicKeyPath)
        val type = claims["principal_type"] as? String
        return if (type == PrincipalType.SERVICE_CLIENT.name) {
            PrincipalType.SERVICE_CLIENT
        } else {
            PrincipalType.USER
        }
    }

    fun getUserIdFromToken(token: String, publicKeyPath: String): UUID {
        return UUID.fromString(extractClaim(token, publicKeyPath, Claims::getSubject))
    }

    fun validateToken(token: String, publicKeyPath: String): Boolean {
        return try {
            val claims = extractAllClaims(token, publicKeyPath)
            !claims.expiration.before(Date())
        } catch (e: Exception) {
            false
        }
    }

    fun <T> extractClaim(token: String, publicKeyPath: String, claimsResolver: (Claims) -> T): T {
        val claims: Claims = extractAllClaims(token, publicKeyPath)
        return claimsResolver(claims)
    }

    fun extractAllClaims(token: String, keyPath: String): Claims {
        val signingKey = if (keyPath.contains("private") || keyPath.endsWith(".pem")) {
            // Try loading as private key first (for User Service validating its own tokens)
            try {
                extractPublicKeyFromPrivateKey(keyPath)
            } catch (e: Exception) {
                // Fall back to loading as public key (for Expense Service)
                loadPublicKey(keyPath)
            }
        } else {
            loadPublicKey(keyPath)
        }
        
        return Jwts
            .parserBuilder()
            .setSigningKey(signingKey)
            .requireIssuer(ISSUER)
            .build()
            .parseClaimsJws(token)
            .body
    }

    private fun extractPublicKeyFromPrivateKey(privateKeyPath: String): java.security.PublicKey {
        return try {
            val privateKey = loadPrivateKey(privateKeyPath)
            val keyFactory = KeyFactory.getInstance("RSA")
            val keySpec = keyFactory.getKeySpec(privateKey, java.security.spec.RSAPrivateCrtKeySpec::class.java)
            val publicKeySpec = java.security.spec.RSAPublicKeySpec(keySpec.modulus, keySpec.publicExponent)
            keyFactory.generatePublic(publicKeySpec)
        } catch (e: Exception) {
            throw IllegalStateException("Failed to extract public key from private key: ${privateKeyPath}", e)
        }
    }

    private fun loadPublicKey(path: String): java.security.PublicKey {
        return try {
            val resource = resourceLoader.getResource(path)
            resource.inputStream.use { inputStream ->
                val pem = inputStream.readBytes().decodeToString()
                    .replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "")
                    .replace("\r", "")
                    .replace("\n", "")
                val decoded = Base64.getDecoder().decode(pem)
                val spec = java.security.spec.X509EncodedKeySpec(decoded)
                KeyFactory.getInstance("RSA").generatePublic(spec)
            }
        } catch (e: Exception) {
            throw IllegalStateException("Failed to load RS256 public key from: $path", e)
        }
    }
}