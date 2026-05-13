# User Service: RS256 JWT Configuration

## Overview

User Service now uses **RS256 (RSA + SHA-256)** for signing JWTs instead of HS256 (HMAC).

### Why RS256?

| Aspect | HS256 (Old) | RS256 (New) |
|--------|-----------|-----------|
| **Key Type** | Shared secret | RSA key pair (private + public) |
| **Signing** | Shared secret signs token | Only private key can sign |
| **Verification** | Any service with secret can verify | Any service with public key can verify |
| **Security Risk** | If Expense Service compromised, attacker forges tokens | If Expense Service compromised, attacker cannot forge (no private key) |
| **Key Management** | Secret shared between services | Public key shared; private key stays secure |

**Result:** Expense Service can verify User Service tokens WITHOUT holding a secret that could forge tokens.

---

## Local Development Setup

### Generate RSA Keys (ONE TIME)

If keys don't exist, generate them:

```bash
# Generate 2048-bit RSA private key
openssl genrsa -out src/main/resources/user-service-private-key.pem 2048

# Extract public key
openssl rsa -in src/main/resources/user-service-private-key.pem -pubout > user-service-public-key.pem
```

**Files created:**
- `src/main/resources/user-service-private-key.pem` — kept in repo (already in `.gitignore` for prod)
- `user-service-public-key.pem` — copy this to Expense Service's `src/main/resources/public-key.pem`

### Configuration

**`application.yml` (dev):**
```yaml
jwt:
  private-key-path: classpath:user-service-private-key.pem
  issuer: user-service
  expirationMs: 3600000
  refresh-expiration: 604800000
```

**`application-prod.yml`:**
```yaml
jwt:
  private-key-path: ${JWT_PRIVATE_KEY_PATH}
  issuer: user-service
  expirationMs: ${JWT_EXPIRATION_MS:3600000}
  refresh-expiration: ${JWT_REFRESH_EXPIRATION_MS:604800000}
```

### Running Tests

Tests automatically use the in-memory key:

```bash
./gradlew test
```

### Running Locally

```bash
# Uses classpath:user-service-private-key.pem (from src/main/resources)
./gradlew bootRun --args='--spring.profiles.active=dev'
```

### Running on Staging/Prod

1. **Generate new RSA keys** on secure machine (not checked into any repo)
2. **Store private key securely** (e.g., AWS Secrets Manager, HashiCorp Vault)
3. **Set environment variable** before starting the service:

```bash
export JWT_PRIVATE_KEY_PATH=file:/path/to/secure/location/private-key.pem
# OR use a URL like: s3://bucket/user-service-private-key.pem (if supported)

./gradlew build -x test
java -jar build/libs/users-management-system-*.jar --spring.profiles.active=prod
```

---

## Key File Locations

| Environment | Private Key Location | Public Key Distribution |
|--------|----------------------|------------------------|
| **Local Dev** | `src/main/resources/user-service-private-key.pem` | Copy to Expense Service repo |
| **Tests** | In-memory generated | In-memory (no file) |
| **Staging** | `${JWT_PRIVATE_KEY_PATH}` env var | Share with dependent services |
| **Prod** | Secure vault (env var) | Share with dependent services |

---

## Distributing Public Key to Other Services

### For Expense Service

```bash
# In User Service repo, extract public key
openssl rsa -in src/main/resources/user-service-private-key.pem -pubout > user-service-public-key.pem

# Copy to Expense Service
cp user-service-public-key.pem /path/to/expense_management/src/main/resources/public-key.pem

# Expense Service config (already set)
# jwt:
#   public-key-path: classpath:public-key.pem
#   issuer: user-service
```

### For Other Consumers

Follow the same pattern:
1. Share `user-service-public-key.pem`
2. Consumer stores in their classpath or references via `jwt.public-key-path`
3. Consumer validates RS256 tokens using the public key

---

## JWT Token Claims

Tokens signed by User Service contain:

```json
{
  "iss": "user-service",              # Issuer
  "sub": "550e8400-e29b-41d4-a716...", # User ID (UUID)
  "email": "user@example.com",
  "tenant": "org-123",
  "principal_type": "USER",           # USER or SERVICE_CLIENT
  "permissions": [
    "expense:report:write:own",
    "expense:report:approve"
  ],
  "iat": 1714550400,                  # Issued at (Unix timestamp)
  "exp": 1714554000                   # Expiration (Unix timestamp)
}
```

---

## Code Changes

### JwtTokenUtil.kt

Changed from HS256 to RS256:

**Before:**
```kotlin
.signWith(getSignInKey(jwtSecret), SignatureAlgorithm.HS256).compact()
```

**After:**
```kotlin
val privateKey = loadPrivateKey(privateKeyPath)
.signWith(privateKey, SignatureAlgorithm.RS256).compact()
```

### SecurityConfig.kt

Replaced shared secrets with private key path:

**Before:**
```kotlin
@Value("\${jwt.secret}") lateinit var jwtSecret: String
```

**After:**
```kotlin
@Value("\${jwt.private-key-path}") lateinit var jwtPrivateKeyPath: String
```

### AuthService.kt

Updated all token generation calls:

**Before:**
```kotlin
JwtTokenUtil.generateToken(user, securityConfig.jwtSecret, expirationDate, tenantId, permissions)
```

**After:**
```kotlin
JwtTokenUtil.generateToken(user, securityConfig.jwtPrivateKeyPath, expirationDate, tenantId, permissions)
```

### OAuthController.kt

Updated M2M token generation:

**Before:**
```kotlin
@Value("\${jwt.secret}") private val jwtSecret: String
JwtTokenUtil.generateServiceClientToken(..., jwtSecret, ...)
```

**After:**
```kotlin
@Value("\${jwt.private-key-path}") private val jwtPrivateKeyPath: String
JwtTokenUtil.generateServiceClientToken(..., privateKeyPath = jwtPrivateKeyPath, ...)
```

---

## Troubleshooting

### "Failed to load RS256 private key from: classpath:user-service-private-key.pem"

**Cause:** The private key file is missing.

**Fix:**
1. Generate the key: `openssl genrsa -out src/main/resources/user-service-private-key.pem 2048`
2. Verify file exists: `ls -la src/main/resources/user-service-private-key.pem`
3. Check it's tracked in git: `git ls-files src/main/resources/user-service-private-key.pem`

### "Invalid or expired token" in Expense Service

**Cause:** Expense Service is using the wrong public key (doesn't match User Service's private key).

**Fix:**
1. Regenerate public key from User Service: `openssl rsa -in src/main/resources/user-service-private-key.pem -pubout > pub.pem`
2. Copy to Expense Service: `cp pub.pem /path/to/expense_management/src/main/resources/public-key.pem`
3. Restart Expense Service

### "requireIssuer check failed"

**Cause:** User Service token has `iss: "user-service"`, but Expense Service expects a different issuer.

**Fix:**
- Verify Expense Service config has: `jwt.issuer: user-service`
- Verify User Service config has: `jwt.issuer: user-service`

---

## Security Best Practices

1. ✅ **Private key:** Never commit to public repo; use `.gitignore`
2. ✅ **Private key:** Store in secure vault for prod (not in source code)
3. ✅ **Public key:** Safe to commit to repo; widely distributed
4. ✅ **Key rotation:** Plan for key rotation strategy (use `kid` header in JWT)
5. ✅ **Key size:** Use 2048-bit minimum (4096-bit recommended for new keys)

---

## Testing

### Unit Tests

Tests automatically use generated keys (no file needed):

```bash
./gradlew test
```

### Integration Tests

Connect User Service to Expense Service locally:

```bash
# Terminal 1: User Service (port 8080)
./gradlew bootRun --args='--spring.profiles.active=dev'

# Terminal 2: Expense Service (port 8081, with public-key.pem copied)
./gradlew bootRun --args='--spring.profiles.active=dev'

# Terminal 3: Test the flow
curl -X POST http://localhost:8080/auth/logIn \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@yourcompany.com","password":"SuperSecretPassword123!"}'

# Copy the accessToken from response, then:
curl -X GET http://localhost:8081/api/v1/expenses \
  -H "Authorization: Bearer <accessToken>"
```

---

## Migration Checklist

- [x] Generated RSA key pair (private key in User Service, public key to Expense Service)
- [x] Updated `application.yml` configurations (all profiles)
- [x] Updated `SecurityConfig.kt` to use `jwt.private-key-path`
- [x] Updated `AuthService.kt` to pass private key path
- [x] Updated `OAuthController.kt` for M2M token generation
- [x] Updated `JwtTokenUtil.kt` to use RS256 signing and validation
- [x] Verified Expense Service has the correct public key
- [x] Updated documentation (this file + DEVELOPER_SETUP.md)
- [x] Tests pass locally
- [ ] Deploy to staging
- [ ] Test end-to-end with Expense Service on staging
- [ ] Deploy to production

