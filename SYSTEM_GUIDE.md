# System Guide — How the Auth Service Works

This guide explains the full working of the system with concrete examples. It covers:
tenants, users, roles, permissions, the wildcard tenant, service clients, M2M auth,
and how authorization is enforced end-to-end.

---

## Table of Contents

1. [Core Concepts](#1-core-concepts)
2. [Tenants](#2-tenants)
3. [Users & Identity](#3-users--identity)
4. [The Permission Model](#4-the-permission-model)
5. [Default Bootstrap Personas](#5-default-bootstrap-personas)
6. [Step-by-Step: Setting Up a New Tenant](#6-step-by-step-setting-up-a-new-tenant)
7. [Step-by-Step: Assigning Roles to Users](#7-step-by-step-assigning-roles-to-users)
8. [Step-by-Step: Checking Permissions](#8-step-by-step-checking-permissions)
9. [Service Clients (Machine-to-Machine Auth)](#9-service-clients-machine-to-machine-auth)
10. [Multi-Tenant Login Flow](#10-multi-tenant-login-flow)
11. [Permission Slug Reference](#11-permission-slug-reference)
12. [Common Scenarios](#12-common-scenarios)
13. [Troubleshooting](#13-troubleshooting)
14. [Real-World Scenario: Multi-Tenant SaaS Onboarding (Expense Management)](#14-real-world-scenario-multi-tenant-saas-onboarding-expense-management)
15. [Scopes, Permission Model Internals, and Lookup Endpoints](#15-scopes-permission-model-internals-and-lookup-endpoints)

---

## 1. Core Concepts

### Mental Model

```
System
└── Tenant (e.g. "acme-corp-4821")
    ├── Users (members of the tenant)
    ├── Roles (named sets of permissions, scoped to this tenant)
    │   └── Permissions (slug = scope:resource:action)
    └── Service Clients (M2M, also scoped to tenant)
```

A **User** can belong to multiple tenants. When they log in, the JWT token is
**scoped to one tenant at a time**. Switching tenants = getting a new token for the
other tenant (no re-entering password required).

A **Role** belongs to exactly one tenant. The wildcard tenant `*` is special —
roles there are visible across all tenants (enabling global admins).

A **Permission** is always expressed as a slug: `{scope}:{resource}:{action}`.

Authorization is intercepted at every protected HTTP request — the server reads
`userId` and `tenantId` from the JWT, then checks whether the user has the required
permission for that tenant before the controller logic runs.

---

## 2. Tenants

### What is a Tenant?

A tenant represents an isolated organization or workspace. It has:

| Field | Description |
|---|---|
| `id` | URL-safe lowercase string, e.g. `acme-corp-1234` (auto-generated from name) |
| `name` | Human-readable name |
| `displayName` | Optional display label |
| `isSystem` | `true` for the wildcard tenant only |
| `isActive` | Can be deactivated without permanent deletion |

### The Wildcard Tenant `*`

The wildcard tenant with `id = "*"` is a platform-level construct created at first startup.
It is not a real organization — it exists to allow **cross-tenant administration**.

Key rules:
- Roles assigned to `tenantId = "*"` grant permissions **across all tenants**
- Only `SUPER_ADMIN` has a role in the wildcard tenant by default
- A user must be explicitly added to the wildcard tenant to operate under it
- `isSystem = true` prevents modification via the normal API

### Who Can Create a Tenant?

Only a principal with `system:tenant:create` permission. By default, **only `SUPER_ADMIN`**
has this permission (via the `system:*:*` wildcard).

### What Happens When a Tenant Is Created?

When `POST /api/v1/tenants` is called, the service does **three things atomically**:

1. **Creates the `Tenant` record** with an auto-generated `id`
2. **Auto-creates a `TENANT_ADMIN` role** inside the new tenant with the following permissions:
   - `app:*:*` — all app-scoped operations (manage roles, users, service clients, etc.)
   - `system:tenant:read` on **this specific tenant's ID** only
   - `system:tenant:update` on **this specific tenant's ID** only
   - `system:tenant:delete` on **this specific tenant's ID** only
3. **Assigns the `TENANT_ADMIN` role** to the user who created the tenant (the `creatorId`)

This means the SUPER_ADMIN who creates a tenant immediately becomes the TENANT_ADMIN of it.
You don't have to create roles or assign them manually after creation.

```
SUPER_ADMIN calls POST /api/v1/tenants
     │
     ├─ Tenant "acme-corp-4821" created
     ├─ Role "TENANT_ADMIN" created inside "acme-corp-4821"
     │    └─ Permissions: app:*:*, system:tenant:read/update/delete (for acme-corp-4821 only)
     └─ SUPER_ADMIN's userId assigned to TENANT_ADMIN in acme-corp-4821
```

### Creating a Tenant

```bash
# Requires: system:tenant:create (SUPER_ADMIN has this)
curl -X POST http://localhost:8080/api/v1/tenants \
  -H "Authorization: Bearer $SUPER_ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Acme Corp",
    "displayName": "Acme Corporation"
  }'
```

Response:
```json
{
  "id": "acme-corp-4821",
  "name": "Acme Corp",
  "displayName": "Acme Corporation",
  "isSystem": false,
  "isActive": true,
  "createdAt": "2026-04-15T10:00:00"
}
```

The `id` is auto-generated from the name (lowercased, hyphens) plus a random 4-digit suffix.
After this call, the `TENANT_ADMIN` role exists in `acme-corp-4821` and the creator has it.

---

## 3. Users & Identity

### Sign Up

A user registers inside a specific tenant. The same email can be registered across
multiple tenants — the service reuses the existing user record and simply creates a
new `user_tenants` membership entry.

```bash
curl -X POST "http://localhost:8080/auth/signUp?tenantId=acme-corp-4821" \
  -H "Content-Type: application/json" \
  -d '{
    "email": "alice@acme.com",
    "password": "SecurePass123!"
  }'
```

Response:
```json
{
  "userId": "550e8400-e29b-41d4-a716-446655440000",
  "email": "alice@acme.com",
  "tenantId": "acme-corp-4821"
}
```

### Login

```bash
curl -X POST "http://localhost:8080/auth/logIn?tenantId=acme-corp-4821" \
  -H "Content-Type: application/json" \
  -d '{ "email": "alice@acme.com", "password": "SecurePass123!" }'
```

Response:
```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
  "refreshToken": "eyJhbGciOiJIUzI1NiJ9...",
  "tokenType": "Bearer",
  "expiresIn": 3600000,
  "tenantId": "acme-corp-4821",
  "requiresTenantSelection": false,
  "user": {
    "email": "alice@acme.com",
    "firstName": null,
    "lastName": null
  }
}
```

The JWT `accessToken` contains `userId`, `email`, and `tenantId` as claims.
Every subsequent protected request uses `Authorization: Bearer <accessToken>`.

### Refresh Token

Access tokens expire in 1 hour (configurable). Use the refresh token (valid 7 days)
to get a new access token silently:

```bash
curl -X POST http://localhost:8080/auth/refresh \
  -H "Content-Type: application/json" \
  -d '{ "refreshToken": "eyJhbGciOiJIUzI1NiJ9..." }'
```

### Update User Profile

```bash
# Requires: authenticated (any user can update their own profile)
curl -X PUT http://localhost:8080/api/v1/profile \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "firstName": "Alice", "lastName": "Smith" }'
```

---

## 4. The Permission Model

### Permission Slug Format

```
{scope}:{resource}:{action}
```

**Scope** controls the blast radius:
- `app` — tenant-level operations (roles, users, permissions within a tenant)
- `system` — platform-level operations (creating tenants, managing resource types)
- `*` — wildcard (matches any scope)

**Resource** is the type of thing being accessed (always lowercase in slugs):
`role`, `user`, `tenant`, `permission`, `resource_type`, `service_client`, `*`

**Action** is what is being done:
`create`, `read`, `update`, `delete`, `assign`, `invite`, `regenerate_secret`, `*`

### Permission Slug Examples

| Slug | Meaning |
|---|---|
| `app:role:create` | Can create roles within the current tenant |
| `app:role:assign` | Can assign roles to users within the current tenant |
| `system:tenant:read` | Can read tenant information (platform-wide) |
| `system:tenant:create` | Can create new tenants |
| `app:user:invite` | Can invite users to the tenant |
| `app:service_client:regenerate_secret` | Can rotate M2M client secrets |
| `system:*:*` | Everything — full system admin (`SUPER_ADMIN`) |
| `app:*:*` | All app-scoped operations for the current tenant (`TENANT_ADMIN` pattern) |

### Roles

A role is a named collection of permissions scoped to a tenant.

```
Role "editor" in tenant "acme-corp-4821"
  ├── app:role:read
  ├── app:user:read
  └── app:user:update
```

You create a role, assign permissions to it, then assign users to the role.

### Resource Identifier (Instance-Level Permissions)

`RolePermission` has a `resourceIdentifier` field. Set it to `*` for broad access,
or to a specific ID for instance-level control.

| `resourceIdentifier` | Meaning |
|---|---|
| `*` | Permission applies to all instances |
| `acme-corp-4821` | Permission applies only to that specific tenant |
| `editor` | Permission applies only to the role named `editor` |

### Authorization Enforcement (How `@RequiresPermission` Works)

Every protected controller method is annotated with:

```kotlin
@RequiresPermission(permissionSlug = "app:role:create")
```

The `AuthorizationInterceptor` runs **before** every request:

```
HTTP Request: GET /api/v1/tenants/acme-corp-4821/roles
              Authorization: Bearer <token>
                          │
              ┌───────────▼────────────────┐
              │  AuthorizationInterceptor  │
              │  1. Extract JWT            │
              │     userId = "550e8400..."  │
              │     tenantId = "acme-corp" │
              │  2. Set UserContext         │
              │  3. Read @RequiresPermission│
              │     slug = "app:role:read" │
              │  4. resourceIdParam = ""   │
              │     → resourceId = "*"     │
              └───────────┬────────────────┘
                          │
              ┌───────────▼────────────────┐
              │  PrincipalService          │
              │  hasPermission(            │
              │    principal=userId,       │
              │    scope="app",            │
              │    resource="role",        │
              │    action="read",          │
              │    resourceIdentifier="*", │
              │    tenantId="acme-corp"    │
              │  )                         │
              │  → SQL JOIN query          │
              └───────────┬────────────────┘
                   true   │   false
              ┌────────────┐  ┌──────────────┐
              │ Continue   │  │ HTTP 403     │
              └────────────┘  └──────────────┘
```

The SQL checks all of these in one query (no N+1):
- User has this role (via `principal_roles`)
- Role belongs to `tenantId` OR `tenantId = "*"` (wildcard tenant covers all)
- Role has a permission where:
  - `scope` matches OR is `*`
  - `resource` matches OR is `*`
  - `action` matches OR is `*`
  - `resourceIdentifier` matches OR is `*`

---

## 5. Default Bootstrap Personas

On the **first startup** (when wildcard tenant `*` does not exist), this is auto-seeded:

### The System Wildcard Tenant

| Field | Value |
|---|---|
| `id` | `*` |
| `name` | `Wildcard` |
| `displayName` | `Cross-Tenant Administration` |
| `isSystem` | `true` |

### SUPER_ADMIN Role

| Property | Value |
|---|---|
| Role name | `SUPER_ADMIN` |
| Tenant | `*` (wildcard — cross-tenant) |
| Permission | `system:*:*` (all permissions, all resources, any scope) |

### Admin User

| Property | Configured via |
|---|---|
| Email | `APP_ADMIN_EMAIL` env var (default: `admin@yourcompany.com`) |
| Password | `APP_ADMIN_PASSWORD` env var (**required** — startup fails if unset) |
| UUID | Fixed: `00000000-0000-0000-0000-000000000001` |

The admin user is placed in the wildcard tenant and assigned `SUPER_ADMIN`.

### Login as SUPER_ADMIN

```bash
# tenantId=* to log into the wildcard tenant
curl -X POST "http://localhost:8080/auth/logIn?tenantId=*" \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@yourcompany.com","password":"YourPassword"}'
```

---

## 6. Step-by-Step: Setting Up a New Tenant

Full walkthrough — from zero to a working tenant with users and roles.

### Step 1: Get a SUPER_ADMIN Token

```bash
SUPER_TOKEN=$(curl -s -X POST "http://localhost:8080/auth/logIn?tenantId=*" \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@yourcompany.com","password":"YourAdminPassword"}' \
  | jq -r '.accessToken')
```

### Step 2: Create the Tenant

```bash
TENANT=$(curl -s -X POST http://localhost:8080/api/v1/tenants \
  -H "Authorization: Bearer $SUPER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name": "Beta Corp", "displayName": "Beta Corporation"}')

TENANT_ID=$(echo $TENANT | jq -r '.id')
echo "Created tenant: $TENANT_ID"    # e.g. beta-corp-3910
```

### Step 3: Verify Auto-Created TENANT_ADMIN Role

When the tenant was created in Step 2, the `TENANT_ADMIN` role was **automatically
created and assigned** to the SUPER_ADMIN who called the endpoint. You can verify it:

```bash
# Check that TENANT_ADMIN role exists in the new tenant
curl "http://localhost:8080/api/v1/tenants/$TENANT_ID/roles" \
  -H "Authorization: Bearer $SUPER_TOKEN"
# → [{"name":"TENANT_ADMIN", "description":"Administrator role for tenant Beta Corp...", ...}]

# Check SUPER_ADMIN's roles inside this tenant (they are assigned TENANT_ADMIN)
SUPER_USER_ID="00000000-0000-0000-0000-000000000001"  # fixed UUID from bootstrap
curl "http://localhost:8080/api/v1/tenants/$TENANT_ID/principals/$SUPER_USER_ID/roles" \
  -H "Authorization: Bearer $SUPER_TOKEN"
```

### Step 4: Create Additional Roles for the Tenant (Optional)

`TENANT_ADMIN` is auto-created with full app access. You can add more roles as needed:

```bash
# Create a MEMBER role (read-only)
curl -X POST "http://localhost:8080/api/v1/tenants/$TENANT_ID/roles" \
  -H "Authorization: Bearer $SUPER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "MEMBER",
    "description": "Regular member — read only",
    "permissions": [
      {"scope": "app", "resourceType": "ROLE", "permissionName": "READ"},
      {"scope": "app", "resourceType": "USER", "permissionName": "READ"}
    ]
  }'
```

### Step 5: Register Users in the Tenant

```bash
# Register the tenant admin
curl -X POST "http://localhost:8080/auth/signUp?tenantId=$TENANT_ID" \
  -H "Content-Type: application/json" \
  -d '{"email": "admin@beta.com", "password": "AdminPass123!"}'

# Register a regular member
curl -X POST "http://localhost:8080/auth/signUp?tenantId=$TENANT_ID" \
  -H "Content-Type: application/json" \
  -d '{"email": "bob@beta.com", "password": "BobPass123!"}'
```

### Step 6: Get User UUIDs

```bash
ADMIN_LOGIN=$(curl -s -X POST "http://localhost:8080/auth/logIn?tenantId=$TENANT_ID" \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@beta.com","password":"AdminPass123!"}')
ADMIN_USER_ID=$(echo $ADMIN_LOGIN | jq -r '.user.id')

BOB_LOGIN=$(curl -s -X POST "http://localhost:8080/auth/logIn?tenantId=$TENANT_ID" \
  -H "Content-Type: application/json" \
  -d '{"email":"bob@beta.com","password":"BobPass123!"}')
BOB_USER_ID=$(echo $BOB_LOGIN | jq -r '.user.id')
```

### Step 7: Assign Roles

```bash
# Assign TENANT_ADMIN to admin@beta.com
curl -X POST "http://localhost:8080/api/v1/tenants/$TENANT_ID/principals/$ADMIN_USER_ID/role/TENANT_ADMIN:add" \
  -H "Authorization: Bearer $SUPER_TOKEN"

# Assign MEMBER to bob@beta.com
curl -X POST "http://localhost:8080/api/v1/tenants/$TENANT_ID/principals/$BOB_USER_ID/role/MEMBER:add" \
  -H "Authorization: Bearer $SUPER_TOKEN"
```

### Step 8: Verify

```bash
ADMIN_TENANT_TOKEN=$(echo $ADMIN_LOGIN | jq -r '.accessToken')

# Admin can see their own roles in this tenant
curl "http://localhost:8080/api/v1/tenants/$TENANT_ID/me/roles" \
  -H "Authorization: Bearer $ADMIN_TENANT_TOKEN"
```

Expected response:
```json
[
  {
    "id": 1,
    "name": "TENANT_ADMIN",
    "description": "Full admin within this tenant",
    "tenantId": "beta-corp-3910"
  }
]
```

---

## 7. Step-by-Step: Assigning Roles to Users

### Via SUPER_ADMIN (Cross-Tenant Authority)

```bash
# Add role to a user
curl -X POST "http://localhost:8080/api/v1/tenants/{tenantId}/principals/{userId}/role/{roleName}:add" \
  -H "Authorization: Bearer $SUPER_TOKEN"

# Remove role from a user
curl -X POST "http://localhost:8080/api/v1/tenants/{tenantId}/principals/{userId}/role/{roleName}:remove" \
  -H "Authorization: Bearer $SUPER_TOKEN"
```

### Via TENANT_ADMIN (Within Their Tenant)

A TENANT_ADMIN has `app:role:assign` — they can assign/remove roles within their own tenant:

```bash
# First: TENANT_ADMIN logs in to their tenant
TENANT_ADMIN_TOKEN=$(curl -s -X POST "http://localhost:8080/auth/logIn?tenantId=$TENANT_ID" \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@beta.com","password":"AdminPass123!"}' \
  | jq -r '.accessToken')

# Then: they assign a role to another user
curl -X POST "http://localhost:8080/api/v1/tenants/$TENANT_ID/principals/$SOME_USER_ID/role/MEMBER:add" \
  -H "Authorization: Bearer $TENANT_ADMIN_TOKEN"
```

### Viewing a User's Current Roles

```bash
# Admin views roles for a specific user in a tenant
curl "http://localhost:8080/api/v1/tenants/$TENANT_ID/principals/$USER_ID/roles" \
  -H "Authorization: Bearer $TENANT_ADMIN_TOKEN"

# A user views their own roles across ALL tenants
curl "http://localhost:8080/api/v1/me/roles" \
  -H "Authorization: Bearer $MY_TOKEN"

# A user views their roles in one specific tenant
curl "http://localhost:8080/api/v1/tenants/$TENANT_ID/me/roles" \
  -H "Authorization: Bearer $MY_TOKEN"
```

### Viewing Who Has a Specific Role

```bash
curl "http://localhost:8080/api/v1/tenants/$TENANT_ID/roles/TENANT_ADMIN/principals" \
  -H "Authorization: Bearer $TENANT_ADMIN_TOKEN"
```

---

## 8. Step-by-Step: Checking Permissions

### Check a Specific Permission (Boolean Answer)

```bash
curl "http://localhost:8080/api/v1/tenants/$TENANT_ID/principals/$USER_ID/permissions/check?scope=app&resource=role&action=create" \
  -H "Authorization: Bearer $TOKEN"
```

Response:
```json
{ "hasPermission": true }
```

### Check Your Own Permission

```bash
# Do I have app:role:create in this tenant?
curl "http://localhost:8080/api/v1/tenants/$TENANT_ID/me/permissions/check?scope=app&resource=role&action=create" \
  -H "Authorization: Bearer $MY_TOKEN"
```

### Query Permissions with Filters

```bash
# All permissions this user has for 'role' resource type in this tenant
curl "http://localhost:8080/api/v1/tenants/$TENANT_ID/principals/$USER_ID/permissions/query?scope=app&resourceType=role" \
  -H "Authorization: Bearer $TOKEN"
```

Response:
```json
[
  {
    "roleName": "TENANT_ADMIN",
    "roleDescription": "Full admin within this tenant",
    "tenantId": "beta-corp-3910",
    "grantedAt": "2026-04-15T10:30:00",
    "permissions": [
      {
        "slug": "app:role:create",
        "scope": "app",
        "resourceType": "ROLE",
        "action": "create",
        "resourceIdentifier": "*",
        "description": "create permission for ROLE"
      },
      {
        "slug": "app:role:read",
        "scope": "app",
        "resourceType": "ROLE",
        "action": "read",
        "resourceIdentifier": "*",
        "description": "read permission for ROLE"
      }
    ]
  }
]
```

### Get All Your Permissions (Self-Service)

These `/me` endpoints require only a valid JWT — no special permission needed:

```bash
# All my permissions across all tenants
curl "http://localhost:8080/api/v1/me/permissions" \
  -H "Authorization: Bearer $MY_TOKEN"

# My permissions filtered to 'role' resource type
curl "http://localhost:8080/api/v1/me/permissions/resourceType/role" \
  -H "Authorization: Bearer $MY_TOKEN"

# My permissions within a specific tenant
curl "http://localhost:8080/api/v1/tenants/$TENANT_ID/me/permissions" \
  -H "Authorization: Bearer $MY_TOKEN"
```

---

## 9. Service Clients (Machine-to-Machine Auth)

Service clients allow microservices or background jobs to authenticate without a human user.
They use the OAuth 2.0 **client credentials grant** and are subjects of the same RBAC system.

### Create a Service Client

```bash
# Requires: app:service_client:create
curl -X POST http://localhost:8080/api/v1/service-clients \
  -H "Authorization: Bearer $TENANT_ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Reporting Service",
    "description": "Background job for generating nightly reports",
    "tenantId": "beta-corp-3910"
  }'
```

Response (the `clientSecret` is shown **once** — save it securely):
```json
{
  "id": "7a8b9c00-1234-5678-abcd-000000000001",
  "clientId": "svc-reporting-abc123",
  "clientSecret": "cs_xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx",
  "name": "Reporting Service",
  "tenantId": "beta-corp-3910",
  "isActive": true,
  "createdAt": "2026-04-15T10:00:00"
}
```

### Assign a Role to the Service Client

Service clients are principals exactly like users — assign roles using their UUID `id`:

```bash
# Assign MEMBER role to the service client
curl -X POST "http://localhost:8080/api/v1/tenants/$TENANT_ID/principals/$SERVICE_CLIENT_ID/role/MEMBER:add" \
  -H "Authorization: Bearer $TENANT_ADMIN_TOKEN"
```

### Get an Access Token (OAuth client_credentials)

```bash
# Option A: Using form parameters
curl -X POST http://localhost:8080/oauth/token \
  -d "grant_type=client_credentials&client_id=svc-reporting-abc123&client_secret=cs_xxx..."

# Option B: Using HTTP Basic Auth (RFC 6749 compliant)
curl -X POST http://localhost:8080/oauth/token \
  -u "svc-reporting-abc123:cs_xxx..." \
  -d "grant_type=client_credentials"
```

Response:
```json
{
  "access_token": "eyJhbGciOiJIUzI1NiJ9...",
  "token_type": "Bearer",
  "expires_in": 3600
}
```

### Use the Token Like Any User Token

```bash
curl "http://localhost:8080/api/v1/tenants/$TENANT_ID/me/permissions" \
  -H "Authorization: Bearer $SERVICE_TOKEN"
```

The JWT contains the service client's UUID as `sub`, plus `clientId` and `tenantId`.
Authorization checks enforce the same RBAC rules as for human users.

### Rotate the Secret

```bash
# Requires: app:service_client:regenerate_secret
curl -X POST "http://localhost:8080/api/v1/service-clients/$SERVICE_CLIENT_ID/regenerate-secret" \
  -H "Authorization: Bearer $TENANT_ADMIN_TOKEN"
```

This invalidates the old secret immediately. Update the service client's configuration
before rotating in production.

### Platform-Level Service Clients (Cross-Tenant Authority)

A regular service client lives inside a specific tenant. For platform-level operations
(e.g., automated tenant provisioning), you need a service client whose permissions come
from the **wildcard tenant** (`*`), not a specific tenant.

The mechanism works because the RBAC permission query always checks:

```
role.tenantId = callerTenantId  OR  role.tenantId = '*'
```

So a role created with `tenantId = *` **applies to every permission check**, regardless
of what tenant the service client is scoped to.

**Pattern:**

```
1. Create service client (any tenantId UUID)
2. Create a role in the wildcard tenant (*) with the required system permissions
3. Assign that wildcard-tenant role to the service client UUID
4. Service client now has those permissions everywhere
```

**When to use**: tenant provisioning, cross-tenant audit, platform-level background jobs.

**When NOT to use**: tenant-specific workers (use a normal tenant role for those — least
privilege is safer).

See **Section 14** for the full step-by-step walkthrough of setting up a TENANT_PROVISIONER
service client.

---

## 10. Multi-Tenant Login Flow

A user can be a member of multiple tenants. Login behavior depends on how many tenants
they belong to.

### Case 1 — User in Exactly One Tenant

The system auto-selects it. No tenant selection required.

```bash
curl -X POST http://localhost:8080/auth/logIn \
  -H "Content-Type: application/json" \
  -d '{"email": "alice@example.com", "password": "pass"}'
# → JWT scoped to their single tenant
```

### Case 2 — User in Multiple Tenants, No tenantId Specified

```bash
curl -X POST http://localhost:8080/auth/logIn \
  -H "Content-Type: application/json" \
  -d '{"email": "alice@example.com", "password": "pass"}'
```

Response:
```json
{
  "requiresTenantSelection": true,
  "accessToken": "",
  "availableTenants": [
    {"tenantId": "acme-corp-4821", "tenantName": "Acme Corporation"},
    {"tenantId": "beta-corp-3910", "tenantName": "Beta Corporation"}
  ]
}
```

Your frontend should prompt the user to pick a tenant, then login again with that tenant:

```bash
curl -X POST "http://localhost:8080/auth/logIn?tenantId=beta-corp-3910" \
  -H "Content-Type: application/json" \
  -d '{"email": "alice@example.com", "password": "pass"}'
# → JWT scoped to beta-corp-3910
```

### Case 3 — Discover Tenants Without Logging In

```bash
curl -X POST http://localhost:8080/auth/tenants-for-email \
  -H "Content-Type: application/json" \
  -d '{"email": "alice@example.com"}'
```

Response:
```json
{
  "requiresTenantSelection": true,
  "tenants": [
    {"tenantId": "acme-corp-4821", "tenantName": "Acme Corporation", "userId": "550e..."},
    {"tenantId": "beta-corp-3910", "tenantName": "Beta Corporation", "userId": "550e..."}
  ]
}
```

### Case 4 — Switch Tenant Without Re-Entering Password

If the user is already authenticated and wants to switch to another of their tenants:

```bash
curl -X POST http://localhost:8080/auth/switch-tenant \
  -H "Authorization: Bearer $CURRENT_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"tenantId": "acme-corp-4821"}'
# → New JWT scoped to acme-corp-4821
```

The user must already be a member of the target tenant (via `user_tenants` table).

---

## 11. Permission Slug Reference

### `ROLE` (scope: `app`)

| Slug | What it allows |
|---|---|
| `app:role:create` | Create a new role in the tenant |
| `app:role:read` | List and view roles and their permissions |
| `app:role:update` | Modify role details or replace its permissions (PUT) |
| `app:role:delete` | Delete (deprecate) a role |
| `app:role:assign` | Assign or remove a role to/from a principal |
| `app:role:*` | All role operations |

### `USER` (scope: `app`)

| Slug | What it allows |
|---|---|
| `app:user:create` | Register users into the tenant |
| `app:user:read` | View user information |
| `app:user:update` | Update user profile |
| `app:user:delete` | Remove user from tenant |
| `app:user:invite` | Invite users (invite flow) |
| `app:user:*` | All user operations |

### `PERMISSION` (scope: `app`)

| Slug | What it allows |
|---|---|
| `app:permission:read` | View permissions, query principal permissions |
| `app:permission:assign` | Add/remove permissions on a role |
| `app:permission:*` | All permission operations |

### `SERVICE_CLIENT` (scope: `app`)

| Slug | What it allows |
|---|---|
| `app:service_client:create` | Create a new M2M client |
| `app:service_client:read` | View M2M clients |
| `app:service_client:update` | Update client name / description / status |
| `app:service_client:delete` | Delete a client |
| `app:service_client:regenerate_secret` | Rotate the client secret |
| `app:service_client:*` | All service client operations |

### `TENANT` (scope: `system`)

| Slug | What it allows |
|---|---|
| `system:tenant:create` | Create new tenants |
| `system:tenant:read` | Read tenant information |
| `system:tenant:update` | Update tenant display name / metadata |
| `system:tenant:delete` | Deactivate or permanently delete tenants |
| `system:tenant:*` | All tenant operations |

### `RESOURCE_TYPE` (scope: `system`)

| Slug | What it allows |
|---|---|
| `system:resource_type:create` | Create new resource types and add permissions to them |
| `system:resource_type:read` | List resource types |
| `system:resource_type:update` | Update descriptions |
| `system:resource_type:delete` | Delete permissions |
| `system:resource_type:*` | All resource type operations |

### Wildcard Slugs

| Slug | Used by |
|---|---|
| `system:*:*` | `SUPER_ADMIN` — full platform access, every permission everywhere |
| `app:*:*` | Effective "TENANT_ADMIN" — all app-level access within the tenant |

---

## 12. Common Scenarios

### Scenario A: SaaS Product with Multiple Customers

Each customer is a tenant. You create `acme-corp-xxxx`, `beta-corp-yyyy`, etc.
Each customer gets their own `TENANT_ADMIN` and `MEMBER` roles.
Users in one tenant cannot access another tenant's data.

### Scenario B: Single Company, Multiple Departments

One tenant, multiple department roles:

```
Tenant: "my-company-1234"
  Role: FINANCE_ADMIN   → app:user:*, app:role:read
  Role: HR_ADMIN        → app:user:*, app:user:invite
  Role: DEVELOPER       → app:role:read, app:service_client:create
  Role: READ_ONLY       → app:user:read, app:role:read
```

### Scenario C: Background Job Accessing Protected APIs

```bash
# 1. Create service client for the job
CLIENT=$(curl -s -X POST http://localhost:8080/api/v1/service-clients \
  -H "Authorization: Bearer $TENANT_ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"nightly-report-job","tenantId":"'$TENANT_ID'"}')

CLIENT_ID=$(echo $CLIENT | jq -r '.clientId')
CLIENT_SECRET=$(echo $CLIENT | jq -r '.clientSecret')
SVC_UUID=$(echo $CLIENT | jq -r '.id')

# 2. Assign minimum necessary role
curl -X POST "http://localhost:8080/api/v1/tenants/$TENANT_ID/principals/$SVC_UUID/role/MEMBER:add" \
  -H "Authorization: Bearer $TENANT_ADMIN_TOKEN"

# 3. In the background job: get a token every hour
TOKEN=$(curl -s -X POST http://localhost:8080/oauth/token \
  -d "grant_type=client_credentials&client_id=$CLIENT_ID&client_secret=$CLIENT_SECRET" \
  | jq -r '.access_token')

# 4. Use it
curl "http://localhost:8080/api/v1/tenants/$TENANT_ID/me/permissions" \
  -H "Authorization: Bearer $TOKEN"
```

### Scenario D: Checking Permissions from a Downstream Service

Your application service can call the auth service to verify permissions before performing
sensitive operations:

```bash
curl "http://localhost:8080/api/v1/tenants/$TENANT_ID/principals/$USER_ID/permissions/check?scope=app&resource=user&action=delete" \
  -H "Authorization: Bearer $SERVICE_CLIENT_TOKEN"
# → { "hasPermission": false }
```

### Scenario E: Promoting a User to Tenant Admin

```bash
# Assign the TENANT_ADMIN role (using SUPER_ADMIN or existing TENANT_ADMIN)
curl -X POST "http://localhost:8080/api/v1/tenants/$TENANT_ID/principals/$USER_UUID/role/TENANT_ADMIN:add" \
  -H "Authorization: Bearer $SUPER_TOKEN"

# Verify
curl "http://localhost:8080/api/v1/tenants/$TENANT_ID/principals/$USER_UUID/roles" \
  -H "Authorization: Bearer $SUPER_TOKEN"
```

### Scenario F: Adding a Custom Resource Type for Your Domain

The system resource types (ROLE, USER, TENANT, etc.) are platform concerns.
Your application can define its own domain resource types:

```bash
# Create INVOICE resource type with domain-specific actions
curl -X POST http://localhost:8080/api/v1/resource-types \
  -H "Authorization: Bearer $SUPER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "INVOICE",
    "description": "Invoice management",
    "scope": "app"
  }'

# Add domain-specific permissions to it
curl -X POST http://localhost:8080/api/v1/resource-types/INVOICE/permissions \
  -H "Authorization: Bearer $SUPER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name": "approve", "description": "Approve invoices"}'

curl -X POST http://localhost:8080/api/v1/resource-types/INVOICE/permissions \
  -H "Authorization: Bearer $SUPER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name": "void", "description": "Void invoices"}'
```

Now `app:invoice:approve` is a valid slug:

```bash
# Add it to the FINANCE_ADMIN role
curl -X PATCH "http://localhost:8080/api/v1/tenants/$TENANT_ID/roles/FINANCE_ADMIN/permissions:add" \
  -H "Authorization: Bearer $TENANT_ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"permission": ["app:invoice:approve", "app:invoice:void"]}'

# Check if user has it
curl "http://localhost:8080/api/v1/tenants/$TENANT_ID/me/permissions/check?scope=app&resource=invoice&action=approve" \
  -H "Authorization: Bearer $FINANCE_USER_TOKEN"
# → { "hasPermission": true }
```

---

## 13. Troubleshooting

| Problem | Likely Cause | Fix |
|---|---|---|
| `401 Unauthorized` | Missing, expired, or malformed JWT | Log in again and use the fresh `accessToken` |
| `403 Forbidden` on protected endpoint | Token is valid but user lacks the required permission | Assign the correct role to the user in the correct tenant |
| Token has wrong tenant | User logged in under a different tenant | Log in again with `?tenantId=...` the correct tenant |
| `404` on `signUp?tenantId=...` | Tenant does not exist | Create the tenant first via `POST /api/v1/tenants` |
| `409 Conflict` on role create | Role name already exists in that tenant | Use a distinct name |
| Login returns `requiresTenantSelection: true` | User belongs to multiple tenants | Pass `?tenantId=...` to `/auth/logIn` |
| Service start fails with "password not configured" | `APP_ADMIN_PASSWORD` env var not set | Set it before starting the application |
| `app:*:*` not working | Wildcard assignment must target correct scope | Use `system:*:*` for system scope, `app:*:*` for app scope |

---

## 14. Real-World Scenario: Multi-Tenant SaaS Onboarding (Expense Management)

This section walks through a complete, realistic scenario: **ExpenseFlow**, a multi-tenant
expense management SaaS where organizations sign up, get their own isolated workspace
(tenant), and manage employees, approvers, and finance admins.

### Architecture Overview

```
Platform Layer (wildcard tenant *)
  └── SUPER_ADMIN user                  (human — bootstrap admin)
  └── TENANT_PROVISIONER svc client     (M2M — creates new tenants on org signup)

Tenant Layer (one per organization)
  Tenant: "acme-corporation-4821"
    Platform-defined roles (provisioner-owned, PLATFORM_ prefix, locked by convention):
      PLATFORM_FINANCE_ADMIN  → manage invoices, view reports
      PLATFORM_APPROVER       → approve expense requests
      PLATFORM_EMPLOYEE       → submit and view own expenses
    Org-admin defined roles (org admin owns and manages these):
      ORG_ADMIN               → full user + role management (created by provisioner on signup)
      REGIONAL_MANAGER        → custom role created by Alice later
    Users:
      alice@acme.com  → ORG_ADMIN, PLATFORM_FINANCE_ADMIN
      bob@acme.com    → PLATFORM_APPROVER
      carol@acme.com  → PLATFORM_EMPLOYEE
    Service Clients:
      expense-processor → PLATFORM_FINANCE_ADMIN
```

### Phase 0: System Bootstrap (Automatic)

On first startup, `DatabaseBootstrap` seeds:

| Created | Detail |
|---------|--------|
| Wildcard tenant `*` | Platform-level namespace |
| `SUPER_ADMIN` role | `tenantId = *`, permission = `system:*:*` |
| Admin user | UUID `00000000-0000-0000-0000-000000000001`, email = `$APP_ADMIN_EMAIL` |
| SUPER_ADMIN role assigned to admin | Admin can now do everything |
| All resource types | `ROLE`, `USER`, `PERMISSION`, `TENANT`, `SERVICE_CLIENT`, `RESOURCE_TYPE` |

Nothing to do here — happens automatically.

---

### Phase 1: Create the TENANT_PROVISIONER Service Client

> **Goal**: An M2M service client that can call `POST /api/v1/tenants` without a human user.

#### Step 1.1 — Log in as SUPER_ADMIN

```bash
SUPER_TOKEN=$(curl -s -X POST "http://localhost:8080/auth/logIn?tenantId=*" \
  -H "Content-Type: application/json" \
  -d "{\"email\": \"$APP_ADMIN_EMAIL\", \"password\": \"$APP_ADMIN_PASSWORD\"}" \
  | jq -r '.accessToken')
```

The JWT is scoped to tenant `*` — the only context where `system:tenant:create` can be exercised.

#### Step 1.2 — Create the Service Client

```bash
PROVISIONER_TENANT_UUID="00000000-0000-0000-0000-000000000002"  # stable UUID for this client

PROVISIONER=$(curl -s -X POST http://localhost:8080/api/v1/service-clients \
  -H "Authorization: Bearer $SUPER_TOKEN" \
  -H "Content-Type: application/json" \
  -d "{
    \"name\": \"Tenant Provisioner\",
    \"description\": \"Creates tenants on org signup\",
    \"tenantId\": \"$PROVISIONER_TENANT_UUID\"
  }")

PROVISIONER_CLIENT_ID=$(echo $PROVISIONER | jq -r '.clientId')
PROVISIONER_SECRET=$(echo $PROVISIONER | jq -r '.clientSecret')   # shown ONCE — save it
PROVISIONER_UUID=$(echo $PROVISIONER | jq -r '.id')
```

#### Step 1.3 — Create a TENANT_PROVISIONER Role in the Wildcard Tenant

Roles with `tenantId = *` apply in every permission check across all tenants:

```bash
curl -X POST "http://localhost:8080/api/v1/tenants/*/roles" \
  -H "Authorization: Bearer $SUPER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "TENANT_PROVISIONER",
    "tenantId": "*",
    "description": "Can create tenants — used by signup automation",
    "permissions": [
      {"scope": "system", "resourceType": "TENANT", "permissionName": "CREATE"}
    ]
  }'
```

#### Step 1.4 — Assign the Role to the Service Client

```bash
curl -X POST "http://localhost:8080/api/v1/tenants/*/principals/$PROVISIONER_UUID/role/TENANT_PROVISIONER:add" \
  -H "Authorization: Bearer $SUPER_TOKEN"
```

#### Step 1.5 — Verify

```bash
curl "http://localhost:8080/api/v1/tenants/*/principals/$PROVISIONER_UUID/permissions/check?scope=system&resource=tenant&action=create" \
  -H "Authorization: Bearer $SUPER_TOKEN"
# → { "hasPermission": true }
```

Why this works: the RBAC query matches `role.tenantId = callerTenantUUID OR role.tenantId = '*'`.
Since TENANT_PROVISIONER role has `tenantId = '*'`, it matches any permission check.

---

### Phase 2: Automate Tenant Onboarding (Org Signs Up)

Your backend runs this flow when a new organization completes signup.

#### Step 2.1 — Get an M2M Token

```bash
PROV_TOKEN=$(curl -s -X POST http://localhost:8080/oauth/token \
  -u "$PROVISIONER_CLIENT_ID:$PROVISIONER_SECRET" \
  -d "grant_type=client_credentials" \
  | jq -r '.access_token')
```

Tokens expire after 1 hour. Re-authenticate before each tenant creation call.

#### Step 2.2 — Create the Tenant

```bash
NEW_TENANT=$(curl -s -X POST http://localhost:8080/api/v1/tenants \
  -H "Authorization: Bearer $PROV_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name": "Acme Corporation", "displayName": "Acme Corp"}')

TENANT_ID=$(echo $NEW_TENANT | jq -r '.id')   # e.g. "acme-corporation-4821"
```

**What happens atomically inside `createTenant()`:**

```
TENANT_PROVISIONER calls POST /api/v1/tenants   (creatorId = PROVISIONER_UUID)
     │
     ├─ Tenant "acme-corporation-4821" created
     ├─ Role "TENANT_ADMIN" auto-created inside this tenant
     │    └─ Permissions: app:*:*, system:tenant:read/update/delete (this tenant only)
     └─ PROVISIONER_UUID assigned TENANT_ADMIN in "acme-corporation-4821"
```

The provisioner service client is now the initial TENANT_ADMIN of the new tenant.

---

### Phase 3: Set Up Domain Roles

There are two categories of roles in an ExpenseFlow tenant:

1. **Platform-defined roles** — created by the provisioner, locked from org-admin modification.
   These define the core permission sets your SaaS product ships with.
2. **Org-defined roles** — created by the org admin at runtime. They own and manage these freely.

#### How "locking" works

The current auth service does not have a native "protected role" flag. Protection is
enforced by **convention + code**: platform-defined roles use a reserved naming prefix
(e.g. `PLATFORM_`), and your middleware prevents human org admins from calling
`PUT/DELETE /roles/{roleName}` on roles matching that prefix.

The org admin's role is designed with full `app:role:*` for their own custom roles but
your edge layer guards the platform-prefixed names.

#### Step 3.1 — Provisioner creates platform-defined roles

```bash
# PLATFORM_FINANCE_ADMIN
curl -X POST "http://localhost:8080/api/v1/tenants/$TENANT_ID/roles" \
  -H "Authorization: Bearer $PROV_TOKEN" \
  -H "Content-Type: application/json" \
  -d "{\"name\":\"PLATFORM_FINANCE_ADMIN\",\"tenantId\":\"$TENANT_ID\",
       \"description\":\"[PLATFORM] Finance administrator — do not modify\",
       \"permissions\":[
         {\"scope\":\"app\",\"resourceType\":\"INVOICE\",\"permissionName\":\"READ\"},
         {\"scope\":\"app\",\"resourceType\":\"INVOICE\",\"permissionName\":\"CREATE\"},
         {\"scope\":\"app\",\"resourceType\":\"INVOICE\",\"permissionName\":\"APPROVE\"},
         {\"scope\":\"app\",\"resourceType\":\"REPORT\",\"permissionName\":\"READ\"}
       ]}"

# PLATFORM_APPROVER
curl -X POST "http://localhost:8080/api/v1/tenants/$TENANT_ID/roles" \
  -H "Authorization: Bearer $PROV_TOKEN" \
  -H "Content-Type: application/json" \
  -d "{\"name\":\"PLATFORM_APPROVER\",\"tenantId\":\"$TENANT_ID\",
       \"description\":\"[PLATFORM] Expense approver — do not modify\",
       \"permissions\":[
         {\"scope\":\"app\",\"resourceType\":\"EXPENSE\",\"permissionName\":\"READ\"},
         {\"scope\":\"app\",\"resourceType\":\"EXPENSE\",\"permissionName\":\"APPROVE\"},
         {\"scope\":\"app\",\"resourceType\":\"EXPENSE\",\"permissionName\":\"REJECT\"}
       ]}"

# PLATFORM_EMPLOYEE
curl -X POST "http://localhost:8080/api/v1/tenants/$TENANT_ID/roles" \
  -H "Authorization: Bearer $PROV_TOKEN" \
  -H "Content-Type: application/json" \
  -d "{\"name\":\"PLATFORM_EMPLOYEE\",\"tenantId\":\"$TENANT_ID\",
       \"description\":\"[PLATFORM] Regular employee — do not modify\",
       \"permissions\":[
         {\"scope\":\"app\",\"resourceType\":\"EXPENSE\",\"permissionName\":\"CREATE\"},
         {\"scope\":\"app\",\"resourceType\":\"EXPENSE\",\"permissionName\":\"READ\"},
         {\"scope\":\"app\",\"resourceType\":\"EXPENSE\",\"permissionName\":\"UPDATE\"}
       ]}"
```

#### Step 3.2 — Provisioner creates the ORG_ADMIN role

`ORG_ADMIN` has full role management so the human admin can create and manage their own
custom roles freely. The `PLATFORM_` convention is what keeps platform roles safe:

```bash
curl -X POST "http://localhost:8080/api/v1/tenants/$TENANT_ID/roles" \
  -H "Authorization: Bearer $PROV_TOKEN" \
  -H "Content-Type: application/json" \
  -d "{\"name\":\"ORG_ADMIN\",\"tenantId\":\"$TENANT_ID\",
       \"description\":\"Human organization admin — can manage users and create/manage custom roles\",
       \"permissions\":[
         {\"scope\":\"app\",\"resourceType\":\"USER\",\"permissionName\":\"CREATE\"},
         {\"scope\":\"app\",\"resourceType\":\"USER\",\"permissionName\":\"READ\"},
         {\"scope\":\"app\",\"resourceType\":\"USER\",\"permissionName\":\"UPDATE\"},
         {\"scope\":\"app\",\"resourceType\":\"USER\",\"permissionName\":\"DELETE\"},
         {\"scope\":\"app\",\"resourceType\":\"USER\",\"permissionName\":\"INVITE\"},
         {\"scope\":\"app\",\"resourceType\":\"ROLE\",\"permissionName\":\"CREATE\"},
         {\"scope\":\"app\",\"resourceType\":\"ROLE\",\"permissionName\":\"READ\"},
         {\"scope\":\"app\",\"resourceType\":\"ROLE\",\"permissionName\":\"UPDATE\"},
         {\"scope\":\"app\",\"resourceType\":\"ROLE\",\"permissionName\":\"DELETE\"},
         {\"scope\":\"app\",\"resourceType\":\"ROLE\",\"permissionName\":\"ASSIGN\"}
       ]}"
```

With this setup:
- ORG_ADMIN can create/update/delete their own custom roles (e.g. `REGIONAL_MANAGER`, `CONTRACTOR`)
- ORG_ADMIN can assign any role (including `PLATFORM_*`) to users
- ORG_ADMIN CANNOT bypass the `PLATFORM_` protection because your middleware enforces it

> **Prerequisite**: `INVOICE`, `EXPENSE`, and `REPORT` resource types must be created by
> SUPER_ADMIN via `POST /api/v1/resource-types` before these role definitions are valid.

---

### Phase 4: Register Human Users and Assign Roles

```bash
# Register Alice (org admin) and get her userId
curl -X POST "http://localhost:8080/auth/signUp?tenantId=$TENANT_ID" \
  -H "Content-Type: application/json" \
  -d '{"email":"alice@acme.com","password":"AliceSecurePass123!"}'
ALICE_ID=$(curl -s -X POST "http://localhost:8080/auth/logIn?tenantId=$TENANT_ID" \
  -H "Content-Type: application/json" \
  -d '{"email":"alice@acme.com","password":"AliceSecurePass123!"}' | jq -r '.user.id')

# Alice gets ORG_ADMIN (not TENANT_ADMIN — keeps her from bypassing platform role protection)
# and the finance domain role
curl -X POST "http://localhost:8080/api/v1/tenants/$TENANT_ID/principals/$ALICE_ID/role/ORG_ADMIN:add" \
  -H "Authorization: Bearer $PROV_TOKEN"
curl -X POST "http://localhost:8080/api/v1/tenants/$TENANT_ID/principals/$ALICE_ID/role/PLATFORM_FINANCE_ADMIN:add" \
  -H "Authorization: Bearer $PROV_TOKEN"

# Register Bob (approver)
curl -X POST "http://localhost:8080/auth/signUp?tenantId=$TENANT_ID" \
  -H "Content-Type: application/json" \
  -d '{"email":"bob@acme.com","password":"BobPass123!"}'
BOB_ID=$(curl -s -X POST "http://localhost:8080/auth/logIn?tenantId=$TENANT_ID" \
  -H "Content-Type: application/json" \
  -d '{"email":"bob@acme.com","password":"BobPass123!"}' | jq -r '.user.id')
curl -X POST "http://localhost:8080/api/v1/tenants/$TENANT_ID/principals/$BOB_ID/role/PLATFORM_APPROVER:add" \
  -H "Authorization: Bearer $PROV_TOKEN"

# Register Carol (employee)
curl -X POST "http://localhost:8080/auth/signUp?tenantId=$TENANT_ID" \
  -H "Content-Type: application/json" \
  -d '{"email":"carol@acme.com","password":"CarolPass123!"}'
CAROL_ID=$(curl -s -X POST "http://localhost:8080/auth/logIn?tenantId=$TENANT_ID" \
  -H "Content-Type: application/json" \
  -d '{"email":"carol@acme.com","password":"CarolPass123!"}' | jq -r '.user.id')
curl -X POST "http://localhost:8080/api/v1/tenants/$TENANT_ID/principals/$CAROL_ID/role/PLATFORM_EMPLOYEE:add" \
  -H "Authorization: Bearer $PROV_TOKEN"
```

#### Alice creates a custom org role (as ORG_ADMIN)

```bash
ALICE_TOKEN=$(curl -s -X POST "http://localhost:8080/auth/logIn?tenantId=$TENANT_ID" \
  -H "Content-Type: application/json" \
  -d '{"email":"alice@acme.com","password":"AliceSecurePass123!"}' | jq -r '.accessToken')

# Alice creates her own REGIONAL_MANAGER role (she owns this one)
curl -X POST "http://localhost:8080/api/v1/tenants/$TENANT_ID/roles" \
  -H "Authorization: Bearer $ALICE_TOKEN" \
  -H "Content-Type: application/json" \
  -d "{\"name\":\"REGIONAL_MANAGER\",\"tenantId\":\"$TENANT_ID\",
       \"description\":\"Regional manager — can approve large expenses and view reports\",
       \"permissions\":[
         {\"scope\":\"app\",\"resourceType\":\"EXPENSE\",\"permissionName\":\"READ\"},
         {\"scope\":\"app\",\"resourceType\":\"EXPENSE\",\"permissionName\":\"APPROVE\"},
         {\"scope\":\"app\",\"resourceType\":\"REPORT\",\"permissionName\":\"READ\"}
       ]}"

# Alice can also update or delete REGIONAL_MANAGER later — she owns it
# But your middleware blocks her from touching PLATFORM_* roles
```

---

### Phase 5: Create a Domain Service Client (Expense Processor)

```bash
ALICE_TOKEN=$(curl -s -X POST "http://localhost:8080/auth/logIn?tenantId=$TENANT_ID" \
  -H "Content-Type: application/json" \
  -d '{"email":"alice@acme.com","password":"AliceSecurePass123!"}' | jq -r '.accessToken')

EXPENSE_SVC=$(curl -s -X POST http://localhost:8080/api/v1/service-clients \
  -H "Authorization: Bearer $ALICE_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"Expense Processor","description":"Nightly sync to QuickBooks","tenantId":"00000000-0000-0000-0000-000000000010"}')

EXPENSE_CLIENT_ID=$(echo $EXPENSE_SVC | jq -r '.clientId')
EXPENSE_SECRET=$(echo $EXPENSE_SVC | jq -r '.clientSecret')
EXPENSE_SVC_UUID=$(echo $EXPENSE_SVC | jq -r '.id')

curl -X POST "http://localhost:8080/api/v1/tenants/$TENANT_ID/principals/$EXPENSE_SVC_UUID/role/FINANCE_ADMIN:add" \
  -H "Authorization: Bearer $ALICE_TOKEN"
```

The background job authenticates and uses its token:

```bash
EXPENSE_TOKEN=$(curl -s -X POST http://localhost:8080/oauth/token \
  -u "$EXPENSE_CLIENT_ID:$EXPENSE_SECRET" \
  -d "grant_type=client_credentials" | jq -r '.access_token')

# Check what it can do before acting
curl "http://localhost:8080/api/v1/tenants/$TENANT_ID/me/permissions/check?scope=app&resource=invoice&action=approve" \
  -H "Authorization: Bearer $EXPENSE_TOKEN"
# → { "hasPermission": true }
```

---

### Phase 6: Verify Each Persona

```bash
# Alice — can manage tenant
curl "http://localhost:8080/api/v1/tenants/$TENANT_ID/me/permissions/check?scope=app&resource=user&action=create" \
  -H "Authorization: Bearer $ALICE_TOKEN"
# → { "hasPermission": true }

BOB_TOKEN=$(curl -s -X POST "http://localhost:8080/auth/logIn?tenantId=$TENANT_ID" \
  -H "Content-Type: application/json" \
  -d '{"email":"bob@acme.com","password":"BobPass123!"}' | jq -r '.accessToken')

# Bob — can approve but not manage roles
curl "http://localhost:8080/api/v1/tenants/$TENANT_ID/me/permissions/check?scope=app&resource=expense&action=approve" \
  -H "Authorization: Bearer $BOB_TOKEN"
# → { "hasPermission": true }
curl "http://localhost:8080/api/v1/tenants/$TENANT_ID/me/permissions/check?scope=app&resource=role&action=create" \
  -H "Authorization: Bearer $BOB_TOKEN"
# → { "hasPermission": false }

CAROL_TOKEN=$(curl -s -X POST "http://localhost:8080/auth/logIn?tenantId=$TENANT_ID" \
  -H "Content-Type: application/json" \
  -d '{"email":"carol@acme.com","password":"CarolPass123!"}' | jq -r '.accessToken')

# Carol — can create but not approve
curl "http://localhost:8080/api/v1/tenants/$TENANT_ID/me/permissions/check?scope=app&resource=expense&action=create" \
  -H "Authorization: Bearer $CAROL_TOKEN"
# → { "hasPermission": true }
curl "http://localhost:8080/api/v1/tenants/$TENANT_ID/me/permissions/check?scope=app&resource=expense&action=approve" \
  -H "Authorization: Bearer $CAROL_TOKEN"
# → { "hasPermission": false }
```

---

### Full Signup Flow (Sequence Summary)

```
Organization completes signup on your website
           │
           ▼
Your signup backend:
  1. POST /oauth/token  (provisioner client_credentials)  → PROV_TOKEN
  2. POST /api/v1/tenants  {"name": "Acme Corp"}
       └─ Auth service atomically: creates tenant + TENANT_ADMIN role + assigns to provisioner
  3. POST /tenants/{id}/roles  ×3  (FINANCE_ADMIN, APPROVER, EMPLOYEE)
  4. Return tenant details to your app
           │
           ▼
Your system sends welcome email with invite link to org admin
           │
           ▼
Org admin clicks link → registers on your UI:
  1. POST /auth/signUp?tenantId={id}
  2. POST /auth/logIn?tenantId={id}     → gets JWT
  3. Your backend assigns: POST /tenants/{id}/principals/{adminId}/role/TENANT_ADMIN:add
```

---

### Key Design Rules

| Rule | Explanation |
|------|-------------|
| Only SUPER_ADMIN can create tenants by default | `system:tenant:create` — only in `system:*:*` |
| M2M tenant creation uses wildcard-tenant role | Create role with `tenantId = *`, RBAC checks `r.tenantId = '*' OR r.tenantId = callerTenant` |
| Service client becomes TENANT_ADMIN of every tenant it creates | `creatorId` in `createTenant()` = the service client's UUID |
| Use `PLATFORM_` prefix for platform-locked roles | The auth service has no native protected-role flag — enforce protection in your middleware/API gateway |
| Org admins get `ORG_ADMIN`, not `TENANT_ADMIN` | `TENANT_ADMIN` has `app:*:*` which includes role delete — reserve it for the provisioner |
| Org admins can still create/update/delete their own custom roles | `ORG_ADMIN` includes `app:role:create/update/delete` — they own any role they create |
| Service client secrets shown only once | Store in KMS/Vault/secrets manager |
| Access tokens expire in 1 hour | M2M clients must re-authenticate — no refresh token for `client_credentials` |
| Wildcard-tenant roles apply everywhere | Any principal with a `tenantId = *` role passes permission checks in all tenants |

---

## 15. Scopes, Permission Model Internals, and Lookup Endpoints

### How Scopes Work

A **scope** is a plain string stored in `resource_types.scope`. It is not an enum — any
string is valid at the database level. In practice only these values are used:

| Scope | Meaning | Who uses it |
|-------|---------|-------------|
| `app` | Tenant-level operations (roles, users, permissions, service clients) | All tenants |
| `system` | Platform-level operations (tenants, resource types) | SUPER_ADMIN only |
| `*` | Wildcard — stored in `role_permissions` to match any scope | SUPER_ADMIN (`system:*:*`), TENANT_ADMIN (`app:*:*`) |

The `*` wildcard is not a real `ResourceType` scope. It is a special value stored in the
`role_permissions.scope` (and `resource`, `action`) columns. The RBAC query at runtime
matches:

```sql
(rp.scope = :requestedScope  OR  rp.scope = '*')
AND (rp.resource = :requestedResource  OR  rp.resource = '*')
AND (rp.action = :requestedAction  OR  rp.action = '*')
```

**Can I create custom scopes?** Yes — when you call `POST /api/v1/resource-types` you
supply any `scope` string. Example: `"billing"` or `"finance"`. Your own controllers with
`@RequiresPermission(permissionSlug = "finance:invoice:approve")` will work correctly.
For most cases, `app` is sufficient for all domain resources.

---

### From Slugs to Decomposed Columns

The permission matching was migrated from slug string comparison to decomposed indexed columns.

**Before (slug-based):** A single string `"app:role:create"` was stored per row; matching
used string operations that were slow at scale and made wildcards awkward.

**After (current):** Each `role_permissions` row stores three indexed columns:

| Column | Examples | Wildcard stored as |
|--------|---------|-------------------|
| `scope` | `app`, `system` | `*` |
| `resource` | `role`, `tenant`, `user`, `expense` | `*` |
| `action` | `create`, `read`, `update`, `approve` | `*` |

The `Permission` entity still has a human-readable `slug` field (`scope:resource:action`)
for display — but the RBAC query uses the three separate indexed columns for performance.

When you create a role and assign permissions using the DTO format, the service resolves
the human-readable names to the decomposed row automatically:

```json
{"scope": "app", "resourceType": "EXPENSE", "permissionName": "APPROVE"}
```
→ stored as: `scope="app"`, `resource="expense"`, `action="approve"`, `resourceIdentifier="*"`

---

### All Permission Lookup Endpoints

#### Self-Service (`/me`) — any authenticated user, no special permission needed

| Goal | Endpoint |
|------|---------|
| All my roles across all tenants | `GET /api/v1/me/roles` |
| All my permissions across all tenants | `GET /api/v1/me/permissions` |
| My permissions for one resource type | `GET /api/v1/me/permissions/resourceType/{type}` |
| My roles in a specific tenant | `GET /api/v1/tenants/{tid}/me/roles` |
| My permissions in a specific tenant | `GET /api/v1/tenants/{tid}/me/permissions` |
| My permissions by resource type in a tenant | `GET /api/v1/tenants/{tid}/me/permissions/resourceType/{type}` |
| Do I have permission X? | `GET /api/v1/tenants/{tid}/me/permissions/check?scope=app&resource=role&action=create` |

All `/me` endpoints read the caller's `userId` directly from the JWT.

#### Admin — requires `app:permission:read` targeting the principal

| Goal | Endpoint |
|------|---------|
| All roles for any principal (all tenants) | `GET /api/v1/principals/{id}/roles` |
| All permissions for any principal (all tenants) | `GET /api/v1/principals/{id}/permissions` |
| Roles for a principal in one tenant | `GET /api/v1/tenants/{tid}/principals/{id}/roles` |
| Permissions for a principal in one tenant | `GET /api/v1/tenants/{tid}/principals/{id}/permissions` |
| Permissions by resource type | `GET /api/v1/tenants/{tid}/principals/{id}/permissions/resourceType/{type}` |
| Does principal X have permission Y? | `GET /api/v1/tenants/{tid}/principals/{id}/permissions/check?scope=app&resource=role&action=create` |

The `resourceId` query param (optional, default `*`) scopes the check to a specific
instance:

```bash
# Does alice have system:tenant:delete for "acme-corporation-4821" specifically?
curl "http://localhost:8080/api/v1/tenants/*/principals/$ALICE_UUID/permissions/check?scope=system&resource=tenant&action=delete&resourceId=acme-corporation-4821" \
  -H "Authorization: Bearer $SUPER_TOKEN"
# → { "hasPermission": true }
```

#### Permission check response format

```json
{ "hasPermission": true }
```

#### Full permissions response format (grouped by role)

```json
[
  {
    "roleName": "APPROVER",
    "roleDescription": "Expense approver",
    "tenantId": "acme-corporation-4821",
    "grantedAt": "2026-04-15T12:00:00",
    "permissions": [
      {"slug": "app:expense:read",    "scope": "app", "resourceType": "EXPENSE", "action": "read",    "resourceIdentifier": "*"},
      {"slug": "app:expense:approve", "scope": "app", "resourceType": "EXPENSE", "action": "approve", "resourceIdentifier": "*"}
    ]
  }
]
```

#### Checking from a downstream service

```bash
# Your service verifies before executing a sensitive operation
RESULT=$(curl -s "http://localhost:8080/api/v1/tenants/$TENANT_ID/principals/$USER_UUID/permissions/check?scope=app&resource=expense&action=approve" \
  -H "Authorization: Bearer $SERVICE_TOKEN")

if [ "$(echo $RESULT | jq -r '.hasPermission')" = "true" ]; then
  # proceed
  echo "Approved"
else
  echo "Forbidden — return 403 to caller"
fi
```

> **Performance note**: each `/permissions/check` call executes a single indexed SQL JOIN.
> For hot paths, cache the result for the token's remaining lifetime.

---

### Scope × Resource × Action Matrix

| Scope | Resource (lowercase) | Typical Actions |
|-------|---------------------|----------------|
| `app` | `role` | `create`, `read`, `update`, `delete`, `assign` |
| `app` | `user` | `create`, `read`, `update`, `delete`, `invite` |
| `app` | `permission` | `read`, `assign` |
| `app` | `service_client` | `create`, `read`, `update`, `delete`, `regenerate_secret` |
| `app` | `*` (wildcard) | `*` — matches all of the above |
| `system` | `tenant` | `create`, `read`, `update`, `delete` |
| `system` | `resource_type` | `create`, `read`, `update`, `delete` |
| `system` | `*` (wildcard) | `*` — matches all system resources |
| `*` | `*` | `*` — SUPER_ADMIN: matches everything |
