# Users Management System — Auth Service

A production-ready, multi-tenant authentication and authorization microservice built with **Kotlin + Spring Boot**. Combines identity management (JWT, users, tenants) and fine-grained RBAC permission management in a single deployable service.

---

## Table of Contents

- [Overview](#overview)
- [Architecture](#architecture)
- [Tech Stack](#tech-stack)
- [Getting Started](#getting-started)
- [Permission Model](#permission-model)
- [API Endpoints](#api-endpoints)
- [Default Bootstrap Data](#default-bootstrap-data)
- [Security](#security)

---

## Overview

| Feature | Description |
|---|---|
| **Identity** | User sign-up, multi-tenant login, JWT tokens, refresh tokens, tenant-switching |
| **RBAC** | Roles with `scope:resource:action` slugs (e.g. `app:role:create`, `system:tenant:delete`) |
| **Multi-tenancy** | Every role and permission belongs to a tenant. Wildcard tenant `*` = cross-tenant admin |
| **M2M Auth** | OAuth 2.0 `client_credentials` flow for service-to-service authentication |
| **Auto-bootstrap** | On first run: wildcard tenant, resource types, `SUPER_ADMIN` role, and admin user auto-created |

---

## Architecture

```
src/main/kotlin/com/assassin/authservice/
├── config/
│   ├── DatabaseBootstrap.kt       # First-run seeding (tenants, roles, admin user)
│   ├── DatabaseInitializer.kt     # ApplicationRunner — triggers bootstrap if needed
│   ├── SecurityConfig.kt          # Spring Security, JWT config values
│   ├── WebMvcConfig.kt            # Registers AuthorizationInterceptor
│   └── OpenApiConfig.kt           # Swagger / SpringDoc config
│
├── identity/                      # Authentication domain
│   ├── controller/
│   │   ├── AuthController.kt      # /auth/** (signUp, logIn, refresh, switch-tenant)
│   │   ├── TenantController.kt    # /api/v1/tenants/**
│   │   └── UserProfileController.kt
│   ├── service/
│   │   ├── AuthService.kt         # Login, registration, token logic
│   │   └── TenantService.kt
│   ├── entity/
│   │   ├── User.kt
│   │   ├── Tenant.kt              # Tenant with wildcard (*) support
│   │   ├── UserTenant.kt          # Many-to-many: users ↔ tenants
│   │   └── UserProfile.kt
│   ├── dto/                       # Request/response DTOs
│   ├── repository/
│   └── util/JwtTokenUtil.kt       # JWT generate/validate/extract
│
├── permission/                    # Authorization domain
│   ├── controller/
│   │   ├── RoleController.kt                  # /api/v1/tenants/{id}/roles/**
│   │   ├── TenantScopedPrincipalController.kt # /api/v1/tenants/{id}/principals/**
│   │   ├── PrincipalController.kt             # /api/v1/me/** (self-queries)
│   │   ├── CurrentPrincipalController.kt      # /api/v1/tenants/{id}/me/**
│   │   ├── GlobalPrincipalAdminController.kt  # /api/v1/principals/** (admin)
│   │   └── ResourcePermissionController.kt   # /api/v1/resource-types/**
│   ├── service/
│   │   ├── PrincipalService.kt    # Role assignment, permission queries, hasPermission()
│   │   ├── RoleService.kt
│   │   └── ResourceService.kt
│   └── entity/
│       ├── Role.kt                # Role scoped to a tenantId
│       ├── Permission.kt          # slug = scope:resource:action
│       ├── ResourceType.kt        # ROLE, USER, TENANT, etc. with scope
│       ├── RolePermission.kt      # Role → Permission with resourceIdentifier
│       ├── PrincipalRole.kt       # User/ServiceClient → Role assignment
│       └── PrincipalType.kt       # USER | SERVICE_CLIENT
│
├── security/
│   ├── AuthorizationInterceptor.kt  # Reads JWT, injects userId/tenantId, checks @RequiresPermission
│   ├── AuthorizationService.kt      # Delegates to PrincipalService.hasPermission()
│   ├── RequiresPermission.kt        # @RequiresPermission(permissionSlug = "app:role:create")
│   └── UserContext.kt               # ThreadLocal holder for userId, email, tenantId
│
├── serviceclient/                 # M2M service clients
│   ├── controller/ServiceClientController.kt
│   ├── service/ServiceClientService.kt
│   └── entity/ServiceClient.kt
│
└── oauth/
    └── controller/OAuthController.kt  # POST /oauth/token (client_credentials)
```

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Kotlin 1.9+ |
| Framework | Spring Boot 3.x |
| Security | Spring Security + custom JWT interceptor |
| Database | PostgreSQL (JPA / Hibernate) |
| Auth tokens | JJWT (HS256) |
| API docs | SpringDoc OpenAPI 3 (Swagger UI) |
| Build | Gradle (Kotlin DSL) |
| Container | Docker + Docker Compose |

---

## Getting Started

### Prerequisites

- JDK 21+
- PostgreSQL 14+  
- Docker & Docker Compose (optional)

### Environment Variables

| Variable | Required | Default | Description |
|---|---|---|---|
| `APP_ADMIN_EMAIL` | No | `admin@yourcompany.com` | Super admin email |
| `APP_ADMIN_PASSWORD` | **Yes** | — | Super admin password (fails to start if unset) |
| `SPRING_DATASOURCE_URL` | No | See `application-dev.yml` | PostgreSQL JDBC URL |
| `SPRING_DATASOURCE_USERNAME` | No | `postgres` | DB username |
| `SPRING_DATASOURCE_PASSWORD` | No | `postgres` | DB password |
| `JWT_SECRET` | No | Dev default in yml | JWT signing secret (change in production!) |
| `JWT_REFRESH_SECRET` | No | Dev default in yml | Refresh token secret |

### Run with Docker Compose

```bash
APP_ADMIN_PASSWORD=SuperSecret123! docker-compose up -d
```

### Run Locally

```bash
# Start PostgreSQL
docker run -d \
  --name postgres-auth \
  -e POSTGRES_PASSWORD=postgres \
  -e POSTGRES_DB=auth_system \
  -p 5432:5432 \
  postgres:14

# Run app
export APP_ADMIN_PASSWORD=SuperSecret123!
./gradlew bootRun --args='--spring.profiles.active=dev'
```

### Build JAR

```bash
./gradlew build
java -jar build/libs/users-management-system-*.jar
```

### API Docs (Swagger UI)

```
http://localhost:8080/swagger-ui.html
http://localhost:8080/api-docs
```

---

## Permission Model

### Permission Slug Format

```
{scope}:{resource}:{action}
```

| Part | Values | Example |
|---|---|---|
| `scope` | `app`, `system`, `*` | `app` |
| `resource` | `role`, `user`, `tenant`, `permission`, `resource_type`, `service_client`, `*` | `role` |
| `action` | `create`, `read`, `update`, `delete`, `assign`, `invite`, `regenerate_secret`, `*` | `create` |

**Examples:**
- `app:role:create` — can create roles within a tenant
- `system:tenant:delete` — can delete tenants (platform-level)
- `system:*:*` — full wildcard, every permission on everything (SUPER_ADMIN)
- `app:*:*` — all app-scoped permissions (TENANT_ADMIN pattern)

### How Authorization Works

```
HTTP Request
    │
    ▼
AuthorizationInterceptor (preHandle)
    │── Extract JWT → userId, tenantId
    │── Set UserContext ThreadLocal
    │── Read @RequiresPermission on handler method
    │── Parse slug → scope, resource, action
    │── Resolve resourceId from path variable (if resourceIdParam set)
    │
    ▼
AuthorizationService.checkPermission()
    │
    ▼
PrincipalService.hasPermission()
    └── SQL query: JOIN principal_roles → roles → role_permissions
        WHERE principal = userId
          AND (tenantId = requestTenantId OR tenantId = '*')
          AND (scope = ? OR scope = '*')
          AND (resource = ? OR resource = '*')
          AND (action = ? OR action = '*')
          AND (resourceIdentifier = ? OR resourceIdentifier = '*')
```

### Principal Types

| Type | Description |
|---|---|
| `USER` | Human user identified by UUID |
| `SERVICE_CLIENT` | Machine/microservice, identified by UUID |

The system auto-detects based on whether the UUID matches a user or service client.

### Wildcard Tenant (`*`)

The tenant with `id = "*"` is a system tenant created at bootstrap. Roles assigned here apply **across all tenants**. The `SUPER_ADMIN` role lives here, granting the admin user global access.

---

## Database Schema

### Identity Tables

| Table | Description |
|---|---|
| `users` | User accounts (email, bcrypt password, UUID PK) |
| `tenants` | Organizations (string PK, supports wildcard `*`) |
| `user_tenants` | Many-to-many: which users belong to which tenants |
| `user_profiles` | Optional profile data (first name, last name, etc.) |
| `refresh_tokens` | Stored refresh tokens |

### Permission Tables

| Table | Description |
|---|---|
| `resource_types` | Defines resources (e.g. ROLE, USER, TENANT) with a `scope` |
| `permissions` | Permissions: `slug = scope:resource:action`, linked to a resource type |
| `roles` | Named roles scoped to a `tenant_id` |
| `role_permissions` | Role → Permission assignments with `resourceIdentifier` |
| `principal_roles` | User/ServiceClient → Role assignments |
| `service_clients` | M2M clients with `clientId`, hashed `clientSecret` |

---

## Default Bootstrap Data

On the **first startup** (when wildcard tenant `*` does not exist), the following is auto-seeded:

### Resource Types (Pre-seeded)

| Resource | Scope | Available Actions |
|---|---|---|
| `ROLE` | `app` | `create`, `read`, `update`, `delete`, `assign`, `*` |
| `GROUP` | `app` | `create`, `read`, `update`, `delete`, `*` |
| `USER` | `app` | `create`, `read`, `update`, `delete`, `invite`, `*` |
| `PERMISSION` | `app` | `create`, `read`, `update`, `delete`, `assign`, `*` |
| `SERVICE_CLIENT` | `app` | `create`, `read`, `update`, `delete`, `regenerate_secret`, `*` |
| `TENANT` | `system` | `create`, `read`, `update`, `delete`, `*` |
| `RESOURCE_TYPE` | `system` | `create`, `read`, `update`, `delete`, `*` |
| `*` (wildcard) | `system` | `*` |
| `*` (wildcard) | `app` | `*` |

### Default Role: `SUPER_ADMIN`

- Tenant: `*` (wildcard — cross-tenant)
- Permission: `system:*:*` (all permissions on all resources)

### Default Admin User

Configured via environment variables:

| Property | Env Variable | Default |
|---|---|---|
| Email | `APP_ADMIN_EMAIL` | `admin@yourcompany.com` |
| Password | `APP_ADMIN_PASSWORD` | **(required — no default)** |

---

## API Endpoints

### Authentication (Public)

| Method | Path | Description |
|---|---|---|
| `POST` | `/auth/signUp?tenantId=...` | Register a user in a specific tenant |
| `POST` | `/auth/logIn` | Login (returns JWT + refresh token) |
| `POST` | `/auth/tenants-for-email` | List tenants a user belongs to |
| `POST` | `/auth/switch-tenant` | Get new JWT for a different tenant |
| `POST` | `/auth/refresh` | Refresh an access token |
| `POST` | `/oauth/token` | M2M token via `client_credentials` |

### Tenant Management

Requires `system:tenant:{action}` permission.

| Method | Path | Permission |
|---|---|---|
| `POST` | `/api/v1/tenants` | `system:tenant:create` |
| `GET` | `/api/v1/tenants` | `system:tenant:read` |
| `GET` | `/api/v1/tenants/me` | Authenticated (returns own tenant) |
| `GET` | `/api/v1/tenants/{id}` | `system:tenant:read` |
| `PATCH` | `/api/v1/tenants/{id}` | `system:tenant:update` |
| `DELETE` | `/api/v1/tenants/{id}` | `system:tenant:delete` |

### Role Management (Tenant-Scoped)

Requires `app:role:{action}` permission.

| Method | Path | Permission |
|---|---|---|
| `POST` | `/api/v1/tenants/{tenantId}/roles` | `app:role:create` |
| `GET` | `/api/v1/tenants/{tenantId}/roles` | `app:role:read` |
| `GET` | `/api/v1/tenants/{tenantId}/roles/{roleName}` | `app:role:read` |
| `GET` | `/api/v1/tenants/{tenantId}/roles/{roleName}/principals` | `app:role:read` |
| `PUT` | `/api/v1/tenants/{tenantId}/roles/{roleName}` | `app:role:update` |
| `PATCH` | `/api/v1/tenants/{tenantId}/roles/{roleName}/permissions:add` | `app:permission:assign` |
| `PATCH` | `/api/v1/tenants/{tenantId}/roles/{roleName}/permissions:delete` | `app:permission:assign` |

### Principal Management (Tenant-Scoped)

| Method | Path | Permission |
|---|---|---|
| `POST` | `/api/v1/tenants/{tenantId}/principals/{principal}/role/{roleName}:add` | `app:role:assign` |
| `POST` | `/api/v1/tenants/{tenantId}/principals/{principal}/role/{roleName}:remove` | `app:role:assign` |
| `GET` | `/api/v1/tenants/{tenantId}/principals/{principal}/roles` | `app:role:read` |
| `GET` | `/api/v1/tenants/{tenantId}/principals/{principal}/permissions` | `app:permission:read` |
| `GET` | `/api/v1/tenants/{tenantId}/principals/{principal}/permissions/check` | `app:permission:read` |
| `GET` | `/api/v1/tenants/{tenantId}/principals/{principal}/permissions/query` | `app:permission:read` |

### Self-Query Endpoints (No extra permission needed)

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/v1/me/roles` | My roles across all tenants |
| `GET` | `/api/v1/me/permissions` | My permissions (all tenants) |
| `GET` | `/api/v1/me/permissions/resourceType/{type}` | My permissions filtered by resource type |
| `GET` | `/api/v1/tenants/{tenantId}/me/roles` | My roles in a specific tenant |
| `GET` | `/api/v1/tenants/{tenantId}/me/permissions` | My permissions in a specific tenant |
| `GET` | `/api/v1/tenants/{tenantId}/me/permissions/check` | Check if I have a specific permission |

### Resource Types

| Method | Path | Permission |
|---|---|---|
| `GET` | `/api/v1/resource-types` | `system:resource_type:read` |
| `POST` | `/api/v1/resource-types` | `system:resource_type:create` |
| `PATCH` | `/api/v1/resource-types/{name}` | `system:resource_type:update` |
| `POST` | `/api/v1/resource-types/{name}/permissions` | `system:resource_type:create` |

### Service Clients (M2M)

| Method | Path | Permission |
|---|---|---|
| `POST` | `/api/v1/service-clients` | `app:service_client:create` |
| `GET` | `/api/v1/service-clients` | `app:service_client:read` |
| `GET` | `/api/v1/service-clients/{id}` | `app:service_client:read` |
| `PUT` | `/api/v1/service-clients/{id}` | `app:service_client:update` |
| `POST` | `/api/v1/service-clients/{id}/regenerate-secret` | `app:service_client:regenerate_secret` |
| `DELETE` | `/api/v1/service-clients/{id}` | `app:service_client:delete` |

---

## Security Considerations

**Change before production:**

1. Replace JWT secrets with cryptographically random 256-bit strings
2. Use environment variables — never commit secrets to source control
3. Enable HTTPS (TLS/SSL)
4. Set `APP_ADMIN_PASSWORD` to a strong password in the deploy environment
5. Consider rate-limiting `/auth/logIn` and `/oauth/token` endpoints
6. Review CORS configuration in `WebMvcConfig.kt`

---

## HTTP Response Codes

| Code | When |
|---|---|
| `200` | Successful GET, PUT, PATCH |
| `201` | Successful POST (resource created) |
| `204` | Successful DELETE or no-content action |
| `400` | Invalid request body / parameters |
| `401` | Missing, invalid, or expired JWT |
| `403` | Valid token but insufficient permission |
| `404` | Resource not found |
| `409` | Duplicate resource |
| `500` | Unexpected server error |

---

## Development

```bash
# Run tests
./gradlew test

# Build
./gradlew build

# Run with dev profile
./gradlew bootRun

# Run with specific profile
./gradlew bootRun --args='--spring.profiles.active=staging'
```

Active profiles: `dev`, `staging`, `prod` — config in `src/main/resources/application-{profile}.yml`.

---

> For a deep-dive into concepts, examples, and step-by-step scenarios (tenant setup, role assignment, M2M auth, permission checking), see **[SYSTEM_GUIDE.md](SYSTEM_GUIDE.md)**.

---

## Setting Up the Expense Service M2M Client

The **Expense Service** (port 8081) calls User Service via M2M (`client_credentials` grant) to create tenants, register resource types, and manage roles. You need to register it once as a Service Client.

### One-Time Setup Steps

**1. Start User Service and login as SUPER_ADMIN:**
```bash
POST /auth/logIn
{
  "email": "admin@yourcompany.com",
  "password": "SuperSecretPassword123!"
}
# → save the accessToken
```

**2. Create the Expense Service client:**
```bash
POST /api/v1/service-clients
Authorization: Bearer <super-admin-token>
Content-Type: application/json

{
  "name": "Expense Service",
  "clientId": "expense-service",
  "tenantId": "*"
}
```
> ⚠️ Save the `clientSecret` from the response — **it is only shown once**.

**3. Assign SUPER_ADMIN role to the service client** (so it can create tenants + manage roles/resource types):
```bash
# First, get the SUPER_ADMIN role ID
GET /api/v1/roles?tenantId=*
Authorization: Bearer <super-admin-token>
# → find the role with name "SUPER_ADMIN", copy its id

# Then assign it
POST /api/v1/admin/principals/expense-service/roles
Authorization: Bearer <super-admin-token>
Content-Type: application/json

{
  "roleId": "<super-admin-role-id>",
  "principalType": "SERVICE_CLIENT",
  "tenantId": "*"
}
```

**4. Configure Expense Service environment variables:**
```env
USER_SERVICE_M2M_CLIENT_ID=expense-service
USER_SERVICE_M2M_CLIENT_SECRET=<clientSecret from step 2>
```

These are already referenced in `application.yml`:
```yaml
user-service:
  m2m:
    client-id: ${USER_SERVICE_M2M_CLIENT_ID:expense-service}
    client-secret: ${USER_SERVICE_M2M_CLIENT_SECRET:change-me-in-prod}
```

### Why SUPER_ADMIN?
The Expense Service M2M client needs:
- `system:tenant:create` — to create tenants during org setup
- `system:resource-type:*` — to register expense resource types
- `app:role:*` — to create default roles (EXPENSE_MANAGER, APPROVER, SUBMITTER) per tenant

The simplest grant is `system:*:*` (SUPER_ADMIN). If you prefer least-privilege, assign only those three permissions instead.

---
