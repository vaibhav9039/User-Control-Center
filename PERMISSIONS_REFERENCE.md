# Permissions & Routes Reference - Tabular Format

## Quick Reference Guide

This document provides a clean, tabular reference for all permissions and routes organized by resource type.

---

## Authentication & Public Routes

| Action                | Permission         | Method | Route                     | Description              |
| --------------------- | ------------------ | ------ | ------------------------- | ------------------------ |
| Sign Up               | None (Public)      | POST   | `/auth/signUp`            | Create new user account  |
| Login                 | None (Public)      | POST   | `/auth/logIn`             | Authenticate and get JWT |
| Get Tenants for Email | None (Public)      | POST   | `/auth/tenants-for-email` | List tenants for email   |
| Switch Tenant         | Authenticated      | POST   | `/auth/switch-tenant`     | Change tenant context    |
| Refresh Token         | Authenticated      | POST   | `/auth/refresh`           | Refresh JWT token        |
| OAuth Token           | Client Credentials | POST   | `/oauth/token`            | Get M2M access token     |

---

---

## ROLE Resource

| Action | Permission    | Method | Route                                                                 | Description                |
| ------ | ------------- | ------ | --------------------------------------------------------------------- | -------------------------- |
| CREATE | `ROLE:CREATE` | POST   | `/api/v1/roles`                                                       | Create new role            |
| READ   | `ROLE:READ`   | GET    | `/api/v1/roles`                                                       | List all roles             |
| READ   | `ROLE:READ`   | GET    | `/api/v1/roles/{id}`                                                  | Get role by ID             |
| READ   | `ROLE:READ`   | GET    | `/api/v1/roles/{id}/principals`                                       | Get principals with role   |
| UPDATE | `ROLE:UPDATE` | PUT    | `/api/v1/roles/{id}`                                                  | Update role                |
| ASSIGN | `ROLE:ASSIGN` | POST   | `/tenants/{tenantId}/principals/{principalId}/role/{roleName}:add`    | Assign role to principal   |
| ASSIGN | `ROLE:ASSIGN` | POST   | `/tenants/{tenantId}/principals/{principalId}/role/{roleName}:remove` | Remove role from principal |

---

## PERMISSION Resource

| Action | Permission          | Method | Route                                                                                            | Description                           |
| ------ | ------------------- | ------ | ------------------------------------------------------------------------------------------------ | ------------------------------------- |
| READ   | `PERMISSION:READ`   | GET    | `/api/v1/resource-permissions/{resourceType}`                                                    | List permissions for resource type    |
| READ   | `PERMISSION:READ`   | GET    | `/api/v1/resource-permissions/{resourceType}/role/{roleName}`                                    | Get role's permissions                |
| READ   | `PERMISSION:READ`   | GET    | `/api/v1/principals/{principalId}/permissions`                                                   | Get principal's permissions           |
| READ   | `PERMISSION:READ`   | GET    | `/tenants/{tenantId}/principals/{principalId}/permissions`                                       | Get principal's permissions in tenant |
| ASSIGN | `PERMISSION:ASSIGN` | POST   | `/api/v1/resource-permissions/{resourceType}/role/{roleName}/permission/{permissionName}/add`    | Add permission to role                |
| ASSIGN | `PERMISSION:ASSIGN` | DELETE | `/api/v1/resource-permissions/{resourceType}/role/{roleName}/permission/{permissionName}/remove` | Remove permission from role           |

---

## SERVICE_CLIENT Resource (M2M Authentication)

| Action            | Permission                         | Method | Route                                            | Description           |
| ----------------- | ---------------------------------- | ------ | ------------------------------------------------ | --------------------- |
| CREATE            | `SERVICE_CLIENT:CREATE`            | POST   | `/api/v1/service-clients`                        | Create service client |
| READ              | `SERVICE_CLIENT:READ`              | GET    | `/api/v1/service-clients`                        | List service clients  |
| READ              | `SERVICE_CLIENT:READ`              | GET    | `/api/v1/service-clients/{id}`                   | Get service client    |
| UPDATE            | `SERVICE_CLIENT:UPDATE`            | PUT    | `/api/v1/service-clients/{id}`                   | Update service client |
| UPDATE            | `SERVICE_CLIENT:UPDATE`            | PATCH  | `/api/v1/service-clients/{id}/status`            | Activate/deactivate   |
| REGENERATE_SECRET | `SERVICE_CLIENT:REGENERATE_SECRET` | POST   | `/api/v1/service-clients/{id}/regenerate-secret` | Generate new secret   |
| DELETE            | `SERVICE_CLIENT:DELETE`            | DELETE | `/api/v1/service-clients/{id}`                   | Delete service client |

---

## Principal Self-Query Routes (No Permission Check)

These routes query the authenticated user's own data - no specific permission required beyond valid JWT.

| Action                       | Permission    | Method | Route                                                    | Description                          |
| ---------------------------- | ------------- | ------ | -------------------------------------------------------- | ------------------------------------ |
| My Roles (All Tenants)       | Authenticated | GET    | `/api/v1/me/roles`                                       | Get my roles across all tenants      |
| My Permissions (All Tenants) | Authenticated | GET    | `/api/v1/me/permissions`                                 | Get my permissions (grouped by role) |
| My Permissions (Filtered)    | Authenticated | GET    | `/api/v1/me/permissions/resourceType/{type}`             | Filter permissions by resource type  |
| My Roles (Tenant)            | Authenticated | GET    | `/tenants/{tenantId}/me/roles`                           | Get my roles in specific tenant      |
| My Permissions (Tenant)      | Authenticated | GET    | `/tenants/{tenantId}/me/permissions`                     | Get my permissions in tenant         |
| My Permissions (Filtered)    | Authenticated | GET    | `/tenants/{tenantId}/me/permissions/resourceType/{type}` | Filter by resource type in tenant    |

---

## RESOURCE_TYPE Resource

| Action | Permission             | Method | Route                    | Description             |
| ------ | ---------------------- | ------ | ------------------------ | ----------------------- |
| READ   | None                   | GET    | `/api/v1/resource-types` | List all resource types |
| CREATE | `RESOURCE_TYPE:CREATE` | POST   | `/api/v1/resource-types` | Create resource type    |

---

## TENANT Resource

| Action | Permission      | Method | Route                            | Description               |
| ------ | --------------- | ------ | -------------------------------- | ------------------------- |
| CREATE | `TENANT:CREATE` | POST   | `/api/v1/tenants`                | Create new tenant         |
| READ   | `TENANT:READ`   | GET    | `/api/v1/tenants`                | List all tenants          |
| READ   | `TENANT:READ`   | GET    | `/api/v1/tenants/{id}`           | Get tenant by ID          |
| READ   | `TENANT:READ`   | GET    | `/api/v1/tenants/active`         | List active tenants only  |
| UPDATE | `TENANT:UPDATE` | PATCH  | `/api/v1/tenants/{id}`           | Update tenant (partial)   |
| DELETE | `TENANT:DELETE` | DELETE | `/api/v1/tenants/{id}`           | Soft delete tenant        |
| DELETE | `TENANT:DELETE` | DELETE | `/api/v1/tenants/{id}/permanent` | Permanently delete tenant |

---

## Permission Slugs Quick Reference

| Resource Type  | Available Permissions                           |
| -------------- | ----------------------------------------------- |
| USER           | CREATE, READ, UPDATE, DELETE                    |
| ROLE           | CREATE, READ, UPDATE, DELETE, ASSIGN            |
| PERMISSION     | READ, ASSIGN                                    |
| SERVICE_CLIENT | CREATE, READ, UPDATE, DELETE, REGENERATE_SECRET |
| TENANT         | CREATE, READ, UPDATE, DELETE                    |
| RESOURCE_TYPE  | CREATE, READ                                    |

### Permission Slug Format

```
{RESOURCE_TYPE}:{ACTION}
```

### Examples

- `USER:CREATE` - Can create users
- `ROLE:ASSIGN` - Can assign roles to principals
- `SERVICE_CLIENT:REGENERATE_SECRET` - Can regenerate service client secrets
- `*:*` - Wildcard (all permissions on all resources)

---

## Default Roles & Permissions

### SUPER_ADMIN Role (Tenant: `*`)

| Permission | Description                                        |
| ---------- | -------------------------------------------------- |
| `*:*`      | Wildcard - grants ALL permissions on ALL resources |

**Default Account:**

- Email: `admin@yourcompany.com`
- Password: `SuperSecretPassword123!`
- ⚠️ **CHANGE IN PRODUCTION!**

---

## HTTP Response Codes

| Code | Meaning               | When It Happens                                   |
| ---- | --------------------- | ------------------------------------------------- |
| 200  | OK                    | Successful GET, PUT, PATCH                        |
| 201  | Created               | Successful POST (resource created)                |
| 204  | No Content            | Successful DELETE or action with no response body |
| 400  | Bad Request           | Invalid request body or parameters                |
| 401  | Unauthorized          | Missing, invalid, or expired JWT token            |
| 403  | Forbidden             | Valid token but missing required permission       |
| 404  | Not Found             | Resource doesn't exist                            |
| 409  | Conflict              | Duplicate resource (e.g., email already exists)   |
| 500  | Internal Server Error | Unexpected server error                           |

---

## Authentication Flow

### User Authentication

```
1. POST /auth/register (or use existing account)
2. POST /auth/login → Get JWT token
3. Use token: Authorization: Bearer {token}
4. Access protected endpoints
```

### Service-to-Service (M2M) Authentication

```
1. POST /api/v1/service-clients → Get clientId & clientSecret
2. Assign roles: POST /tenants/{id}/principals/{clientId}/role/{roleName}:add
3. POST /oauth/token (with client credentials) → Get access token
4. Use token: Authorization: Bearer {access_token}
```

---

## Principal Types

| Type           | Description                     | Example UUID                           |
| -------------- | ------------------------------- | -------------------------------------- |
| USER           | Human user account              | `123e4567-e89b-12d3-a456-426614174000` |
| SERVICE_CLIENT | Machine/service account for M2M | `svc-uuid-here`                        |

**Auto-Detection:** The system automatically detects principal type from UUID - no need to specify.

---

## Special Route Patterns

### :add and :remove Actions

Some routes use `:add` and `:remove` suffixes for explicit actions:

```
POST /tenants/{id}/principals/{principalId}/role/{roleName}:add
POST /tenants/{id}/principals/{principalId}/role/{roleName}:remove
```

### Wildcard Tenant

Use `*` as tenantId to indicate "all tenants":

```
{
  "tenantId": "*",
  "roleName": "SUPER_ADMIN"
}
```

---

## Notes

- All timestamp fields are ISO 8601 format: `2024-01-15T10:30:00`
- All IDs are UUIDs unless otherwise specified
- Service client secrets start with `svc_live_` prefix
- Secrets shown ONLY ONCE during creation/regeneration
- JWT tokens expire after configured time (default: 1 hour)
- Bearer token required: `Authorization: Bearer {token}`

---

**Last Updated:** 2024-02-17  
**API Version:** 1.0.0
