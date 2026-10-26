# Strategic CRM — Backend Integration Guide (Java / Spring Boot)

> **Document Status**: Production Handoff Specification  
> **Target Audience**: Backend Engineers (Java 17/21, Spring Boot 3.x, Spring Security 6.x, Spring Data JPA, PostgreSQL)  
> **Frontend Companion Document**: `docs/API_CONTRACT.md`  
> **Base URL**: `/api`  
> **Protocol**: HTTPS / RESTful JSON  

---

## Table of Contents
1. [Architectural Overview & RBAC Hierarchy](#1-architectural-overview--rbac-hierarchy)
2. [Database Schema & Migrations (PostgreSQL / Flyway / Liquibase)](#2-database-schema--migrations-postgresql--flyway--liquibase)
3. [Role-Scoped Data Filtering (Spring Data JPA Specifications)](#3-role-scoped-data-filtering-spring-data-jpa-specifications)
4. [User Management Endpoints & Business Logic](#4-user-management-endpoints--business-logic)
5. [Account Module Dependencies & History Notes](#5-account-module-dependencies--history-notes)
6. [Error Handling & HTTP 409 Conflict Specifications](#6-error-handling--http-409-conflict-specifications)
7. [Microsoft Entra ID (Azure AD) SSO Roadmap](#7-microsoft-entra-id-azure-ad-sso-roadmap)
8. [Contacts & Follow-Ups Module Specification](#8-contacts--follow-ups-module-specification)
9. [Business Lines Master Data & Account Relational Migration](#9-business-lines-master-data--account-relational-migration)

---

## 1. Architectural Overview & RBAC Hierarchy

The Strategic CRM system implements a **three-tier strict hierarchical Role-Based Access Control (RBAC)** model. The legacy `VIEWER` role has been completely deprecated and removed.

```mermaid
graph TD
    SA["SUPER_ADMIN (Alex Mercer - usr-super)<br/>manager_id: NULL<br/>Global Access & Admin Management"]
    
    A1["ADMIN 1 (Ploy S. - usr-ploy)<br/>manager_id: NULL"]
    A2["ADMIN 2 (Admin B)<br/>manager_id: NULL"]
    
    M1["MEMBER 1 (Sarah Jenkins)<br/>manager_id: usr-ploy"]
    M2["MEMBER 2 (Michael Chang)<br/>manager_id: usr-ploy"]
    M3["MEMBER 3 (Team Member C)<br/>manager_id: usr-admin-2"]
    
    SA -->|Manages & Creates| A1
    SA -->|Manages & Creates| A2
    SA -->|Can Assign & Reassign| M1
    SA -->|Can Assign & Reassign| M2
    SA -->|Can Assign & Reassign| M3
    
    A1 -->|Manages & Creates| M1
    A1 -->|Manages & Creates| M2
    A2 -->|Manages & Creates| M3
```

### 1.1 The Three System Roles

| Role | Cardinality | Parent (`manager_id`) | Description & Operational Scope |
|---|---|---|---|
| `SUPER_ADMIN` | **Exactly 1** (e.g. `usr-super`) | `NULL` | Root authority. Manages all Admin and Member users. Can reassign Members across Admins. Cannot be deactivated or demoted via API. Has unrestricted visibility across all system accounts, contacts, and lookups. |
| `ADMIN` | Multiple | `NULL` | Departmental or regional lead. Manages **only their own assigned Members** (where `member.manager_id == currentAdmin.id`). Can create Members (auto-assigned to self). Has full account and lookup management privileges. |
| `MEMBER` | Multiple | **Required** (references an `ADMIN`) | Standard operational team member. Belongs to exactly one Admin. Can create accounts and log history notes. Has **no access** to `/api/users` (HTTP 403 Forbidden). |

---

## 2. Database Schema & Migrations (PostgreSQL / Flyway / Liquibase)

### 2.1 Flyway Migration Script: `V3__user_hierarchy_and_email_not_null.sql`

```sql
-- 1. Ensure email column is NOT NULL and UNIQUE (case-insensitive)
-- If legacy null emails exist, populate them with a placeholder before running:
UPDATE users SET email = LOWER(CONCAT(username, '@saga-consulting.com')) WHERE email IS NULL OR TRIM(email) = '';

ALTER TABLE users 
    ALTER COLUMN email SET NOT NULL,
    ADD CONSTRAINT uq_users_email_ci UNIQUE (email);

CREATE UNIQUE INDEX idx_users_email_lower ON users (LOWER(email));
CREATE UNIQUE INDEX idx_users_username_lower ON users (LOWER(username));

-- 2. Add manager_id foreign key referencing users(id)
ALTER TABLE users 
    ADD COLUMN manager_id VARCHAR(36) NULL,
    ADD CONSTRAINT fk_users_manager 
        FOREIGN KEY (manager_id) 
        REFERENCES users(id) 
        ON DELETE SET NULL;

CREATE INDEX idx_users_manager_id ON users (manager_id);

-- 3. Update Role Check Constraint: Allow only SUPER_ADMIN, ADMIN, MEMBER
-- Drop any existing check constraint on role:
ALTER TABLE users DROP CONSTRAINT IF EXISTS chk_users_role;

-- Migrate legacy VIEWER roles to MEMBER if any exist:
UPDATE users SET role = 'MEMBER' WHERE role = 'VIEWER';

ALTER TABLE users 
    ADD CONSTRAINT chk_users_role 
    CHECK (role IN ('SUPER_ADMIN', 'ADMIN', 'MEMBER'));

-- 4. Enforce exactly one SUPER_ADMIN at DB level:
CREATE UNIQUE INDEX idx_single_super_admin 
    ON users (role) 
    WHERE role = 'SUPER_ADMIN';

-- 5. Seed / Update Root Super Admin record:
INSERT INTO users (id, name, code, username, email, phone, role, status, manager_id, created_date, updated_date)
VALUES (
    'usr-super', 
    'Alex Mercer', 
    'AM', 
    'alex.mercer', 
    'alex.mercer@saga-consulting.com', 
    '+66 2 555 0100', 
    'SUPER_ADMIN', 
    'ACTIVE', 
    NULL, 
    NOW(), 
    NOW()
)
ON CONFLICT (id) DO UPDATE SET 
    role = 'SUPER_ADMIN',
    manager_id = NULL,
    email = 'alex.mercer@saga-consulting.com';

-- 6. Assign existing members under default Admin (usr-ploy):
UPDATE users 
SET manager_id = 'usr-ploy' 
WHERE role = 'MEMBER' AND manager_id IS NULL AND id <> 'usr-ploy' AND id <> 'usr-super';
```

### 2.2 JPA Entity Definition (`User.java`)

```java
package com.sagaconsulting.crm.user.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

@Entity
@Table(name = "users")
@Getter
@Setter
public class User {

    @Id
    @Column(length = 36)
    private String id;

    @NotBlank
    @Size(max = 100)
    @Column(nullable = false, length = 100)
    private String name;

    @Size(max = 20)
    @Column(length = 20, unique = true)
    private String code;

    @NotBlank
    @Size(min = 3, max = 50)
    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @NotBlank
    @Email
    @Size(max = 254)
    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Size(max = 20)
    @Column(length = 20)
    private String phone;

    @Column(name = "photo_url", length = 500)
    private String photoUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserRole role; // SUPER_ADMIN, ADMIN, MEMBER

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserStatus status; // ACTIVE, INACTIVE

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "manager_id")
    private User manager;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "created_date", nullable = false, updatable = false)
    private Instant createdDate;

    @Column(name = "updated_date", nullable = false)
    private Instant updatedDate;

    @PrePersist
    public void onPrePersist() {
        this.createdDate = Instant.now();
        this.updatedDate = Instant.now();
    }

    @PreUpdate
    public void onPreUpdate() {
        this.updatedDate = Instant.now();
    }
}
```

---

## 3. Role-Scoped Data Filtering (Spring Data JPA Specifications)

Security rules must be enforced **server-side**; never trust client-provided query filters alone.

### 4.1 User Query Scoping Specification

When querying `GET /api/users`:

```java
public class UserSpecifications {

    public static Specification<User> forCurrentActor(User currentActor, UserFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 1. Role Scoping
            if (currentActor.getRole() == UserRole.SUPER_ADMIN) {
                // Super Admin can see everyone.
                // If Super Admin specifically filters by managerId:
                if (filter.managerId() != null && !filter.managerId().isBlank()) {
                    predicates.add(cb.equal(root.get("manager").get("id"), filter.managerId()));
                }
            } else if (currentActor.getRole() == UserRole.ADMIN) {
                // Admin can see self PLUS members whose manager is currentAdmin
                Predicate isSelf = cb.equal(root.get("id"), currentActor.getId());
                Predicate isAssignedMember = cb.and(
                    cb.equal(root.get("role"), UserRole.MEMBER),
                    cb.equal(root.get("manager").get("id"), currentActor.getId())
                );
                predicates.add(cb.or(isSelf, isAssignedMember));
            } else {
                // Members cannot query users list
                throw new AccessDeniedException("Access denied. Members cannot list users.");
            }

            // 2. Keyword Filter (q across name, username, code)
            if (filter.q() != null && !filter.q().isBlank()) {
                String pattern = "%" + filter.q().trim().toLowerCase() + "%";
                Predicate nameMatch = cb.like(cb.lower(root.get("name")), pattern);
                Predicate usernameMatch = cb.like(cb.lower(root.get("username")), pattern);
                Predicate codeMatch = cb.like(cb.lower(root.get("code")), pattern);
                predicates.add(cb.or(nameMatch, usernameMatch, codeMatch));
            }

            // 3. Role Filter
            if (filter.role() != null) {
                predicates.add(cb.equal(root.get("role"), filter.role()));
            }

            // 4. Status Filter
            if (filter.status() != null) {
                predicates.add(cb.equal(root.get("status"), filter.status()));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
```

---

## 4. User Management Endpoints & Business Logic

### 4.1 Endpoint Summary & Access Matrix

| HTTP Method | Path | Required Role | Description |
|---|---|---|---|
| `GET` | `/api/me` | Authenticated | Returns current profile, role, and manager info |
| `PUT` | `/api/me` | Authenticated | Updates own `name`, `email`, `phone` (email strictly required) |
| `GET` | `/api/users` | `SUPER_ADMIN`, `ADMIN` | Scoped list of users (Members get HTTP 403) |
| `GET` | `/api/users/options` | Authenticated | Active users for dropdowns (shows `id`, `name`, `code`, `photoUrl`) |
| `GET` | `/api/users/{id}` | `SUPER_ADMIN`, `ADMIN` | Detail view (Admins can view self or own members) |
| `POST` | `/api/users` | `SUPER_ADMIN`, `ADMIN` | Create user (Admins can create only `MEMBER`; Super Admin creates `ADMIN` or `MEMBER`) |
| `PUT` | `/api/users/{id}` | `SUPER_ADMIN`, `ADMIN` | Update user profile and role |
| `PATCH` | `/api/users/{id}/status` | `SUPER_ADMIN`, `ADMIN` | Quick toggle `ACTIVE` / `INACTIVE` |
| `POST` | `/api/users/{id}/reset-password` | `SUPER_ADMIN`, `ADMIN` | Reset password for a managed user |

### 4.2 Creation Logic (`POST /api/users`)

```java
@Transactional
public UserDTO createUser(User currentActor, CreateUserRequest req) {
    // 1. Role authorization
    if (currentActor.getRole() == UserRole.ADMIN) {
        if (req.role() != UserRole.MEMBER) {
            throw new AccessDeniedException("Admins can only create Member users.");
        }
    } else if (currentActor.getRole() != UserRole.SUPER_ADMIN) {
        throw new AccessDeniedException("Access denied.");
    }

    // 2. Uniqueness checks (409 Conflict)
    if (userRepository.existsByEmailIgnoreCase(req.email().trim())) {
        throw new BusinessConflictException("Email '" + req.email() + "' is already registered to another user.");
    }
    if (userRepository.existsByUsernameIgnoreCase(req.username().trim())) {
        throw new BusinessConflictException("Username '" + req.username() + "' is already taken.");
    }
    if (req.code() != null && !req.code().isBlank() && userRepository.existsByCodeIgnoreCase(req.code().trim())) {
        throw new BusinessConflictException("Initials Code '" + req.code() + "' is already in use.");
    }

    User user = new User();
    user.setId("usr-" + UUID.randomUUID().toString().substring(0, 8));
    user.setName(req.name().trim());
    user.setUsername(req.username().trim().toLowerCase());
    user.setEmail(req.email().trim().toLowerCase());
    user.setPhone(req.phone() != null ? req.phone().trim() : null);
    user.setCode(req.code() != null ? req.code().trim().toUpperCase() : null);
    user.setRole(req.role());
    user.setStatus(req.status() != null ? req.status() : UserStatus.ACTIVE);
    user.setPasswordHash(passwordEncoder.encode(req.password()));

    // 3. Manager Assignment Logic
    if (req.role() == UserRole.MEMBER) {
        if (currentActor.getRole() == UserRole.ADMIN) {
            // Admin is automatically the manager of created member
            user.setManager(currentActor);
        } else if (currentActor.getRole() == UserRole.SUPER_ADMIN) {
            // Super Admin must specify an active Admin as manager
            if (req.managerId() == null || req.managerId().isBlank()) {
                throw new BadRequestException("managerId is required when creating a Member as Super Admin.");
            }
            User assignedAdmin = userRepository.findByIdAndRoleAndStatus(req.managerId(), UserRole.ADMIN, UserStatus.ACTIVE)
                .orElseThrow(() -> new BadRequestException("Specified manager is not an active Admin."));
            user.setManager(assignedAdmin);
        }
    } else {
        // ADMIN users have manager = NULL
        user.setManager(null);
    }

    user = userRepository.save(user);
    return userMapper.toDTO(user);
}
```

---

## 5. Account Module Dependencies & History Notes

### 5.1 Category & Sub-Category Dependent Relationship
1. **Dependent Hierarchy**:
   - `subCategoryId` cannot be populated unless `categoryId` is provided.
   - The selected `subCategoryId` must exist within the parent `categoryId`.
2. **Backend Validation**:
   In `POST /api/accounts` and `PUT /api/accounts/{id}`:
   ```java
   if (req.subCategoryId() != null) {
       if (req.categoryId() == null) {
           throw new BadRequestException("subCategoryId cannot be specified without a valid categoryId.");
       }
       boolean validPair = subCategoryRepository.existsByIdAndCategoryId(req.subCategoryId(), req.categoryId());
       if (!validPair) {
           throw new BadRequestException("The specified sub-category does not belong to the selected category.");
       }
   }
   ```
3. **Query Sanitization**:
   In `GET /api/accounts`, if `subCategoryId` is present in the query string without `categoryId`, the backend must either ignore `subCategoryId` or return HTTP 400. The frontend automatically resets and removes `subCategoryId` whenever `categoryId` is cleared or changed.

### 5.2 History Notes vs. Activities
- Endpoint: `POST /api/accounts/{id}/notes`
- Semantics: Represents **historical logs of completed activities** (e.g. calls, meetings, follow-ups concluded in the past) rather than open or scheduled to-dos.
- The UI displays: **"Add History Note"** with a prompt to record summary, key outcomes, and decisions from past activities.

---

## 6. Error Handling & HTTP 409 Conflict Specifications

### 6.1 Conflict Rules (HTTP 409)

| Scenario | Condition | HTTP Status | Response Message |
|---|---|:---:|---|
| **Self-Deactivation** | Authenticated user attempts to deactivate their own account via `PUT` or `PATCH /status` | `409 Conflict` | `"You cannot deactivate your own active account."` |
| **Super Admin Protection** | Attempting to deactivate, delete, or change the role of the single `SUPER_ADMIN` | `409 Conflict` | `"The Super Admin account cannot be deactivated or demoted."` |
| **Duplicate Email** | Creating or updating user with an email already taken by another account | `409 Conflict` | `"Email '...' is already registered to another user."` |
| **Duplicate Username** | Creating or updating user with an existing username | `409 Conflict` | `"Username '...' is already taken."` |
| **Duplicate Code** | Creating or updating user with existing initials code | `409 Conflict` | `"Initials Code '...' is already in use."` |

### 6.2 Controller Advice Exception Handler

```java
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessConflictException.class)
    public ResponseEntity<Map<String, Object>> handleConflict(BusinessConflictException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
            "status", 409,
            "error", "Conflict",
            "message", ex.getMessage()
        ));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> handleDataIntegrity(DataIntegrityViolationException ex) {
        String msg = "A database constraint violation occurred.";
        if (ex.getMessage() != null && ex.getMessage().contains("uq_users_email")) {
            msg = "This email address is already in use.";
        }
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
            "status", 409,
            "error", "Conflict",
            "message", msg
        ));
    }
}
```

---

## 7. Microsoft Entra ID (Azure AD) SSO Roadmap

To enable enterprise Single Sign-On (SSO) alongside database-backed authentication:

### 7.1 Dependencies (`pom.xml`)
```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-oauth2-resource-server</artifactId>
</dependency>
```

### 7.2 `application.yml`
```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: https://login.microsoftonline.com/${AZURE_TENANT_ID}/v2.0
          jwk-set-uri: https://login.microsoftonline.com/${AZURE_TENANT_ID}/discovery/v2.0/keys
```

### 7.3 JWT Authentication Converter
Map Entra ID Claims (`preferred_username`, `email`, `roles` or `groups`) to CRM roles:
```java
@Component
public class EntraIdJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        String email = jwt.getClaimAsString("preferred_username");
        // Lookup user by email in local database:
        User user = userRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new BadCredentialsException("No CRM account provisioned for SSO email: " + email));

        List<GrantedAuthority> authorities = List.of(
            new SimpleGrantedAuthority("ROLE_" + user.getRole().name())
        );

        return new JwtAuthenticationToken(jwt, authorities, user.getUsername());
    }
}
```

---

## 8. Contacts & Follow-Ups Module Specification

### 8.1 Database Schema & Flyway Migration: `V4__contacts_and_follow_ups.sql`
```sql
-- V4__contacts_and_follow_ups.sql
-- Contacts and Follow-Up Tasks relational schema

CREATE TABLE contacts (
    id VARCHAR(36) PRIMARY KEY,
    company_id VARCHAR(36) NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    name VARCHAR(200) NOT NULL,
    department VARCHAR(100),
    title VARCHAR(100),
    contact_number VARCHAR(50),
    email VARCHAR(100),
    linkedin_url VARCHAR(500),
    city VARCHAR(100),
    note VARCHAR(2000),
    is_closed BOOLEAN NOT NULL DEFAULT FALSE,
    created_by VARCHAR(36) NOT NULL REFERENCES users(id),
    created_date TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(36) NOT NULL REFERENCES users(id),
    updated_date TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_contacts_company_id ON contacts(company_id);
CREATE INDEX idx_contacts_name ON contacts(name);
CREATE INDEX idx_contacts_email ON contacts(email);

CREATE TABLE follow_ups (
    id VARCHAR(36) PRIMARY KEY,
    contact_id VARCHAR(36) NOT NULL REFERENCES contacts(id) ON DELETE CASCADE,
    task_name VARCHAR(200) NOT NULL,
    last_contacted_date DATE NOT NULL,
    period VARCHAR(20) NOT NULL CHECK (period IN ('1_MONTH', '3_MONTHS', '6_MONTHS', '1_YEAR')),
    due_date DATE NOT NULL,
    note VARCHAR(2000),
    is_completed BOOLEAN NOT NULL DEFAULT FALSE,
    created_by VARCHAR(36) NOT NULL REFERENCES users(id),
    created_date TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(36) NOT NULL REFERENCES users(id),
    updated_date TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_follow_ups_contact_id ON follow_ups(contact_id);
CREATE INDEX idx_follow_ups_due_date ON follow_ups(due_date);
CREATE INDEX idx_follow_ups_is_completed ON follow_ups(is_completed);
```

### 8.2 Entity Relationships & Cascade Rules
- **Account 1 : N Contacts**: An Account contains 0 to many Contacts. Deleting an account cascades to delete its contacts.
- **Contact 1 : N Follow-Ups**: A Contact contains 0 to many Follow-Up reminders. Deleting a contact cascades to delete all associated follow-ups.
- **Audit Columns**: `createdBy`, `createdDate`, `updatedBy`, `updatedDate` must be populated automatically via Spring Data JPA `@CreatedBy`, `@CreatedDate`, `@LastModifiedBy`, `@LastModifiedDate` using `AuditorAware<String>`.

### 8.3 Contact Urgency Logic (Backend Specification)
The frontend and account lists derive the contact follow-up urgency status as follows:
1. Fetch all non-completed follow-ups (`is_completed == false`) for the contact.
2. If none exist: `urgency = "NO_SCHEDULED"`.
3. If pending follow-ups exist, take the earliest `dueDate`:
   - If `dueDate < today`: `urgency = "OVERDUE"` (highest priority).
   - If `dueDate == today`: `urgency = "TODAY"`.
   - If `dueDate > today`: `urgency = "UPCOMING"`.
4. The Account list item's `nextFollowUpDate` represents the earliest active `dueDate` among all contacts belonging to that account.

### 8.4 Role-Scoped Access Control (RBAC)
- **SUPER_ADMIN & ADMIN**: Full read/write access across all contacts and follow-ups.
- **MEMBER**: Read/write access strictly scoped to Contacts belonging to Accounts where `account.ownerId == currentUserId`. If a MEMBER attempts to create, edit, or delete a contact on an account owned by another user, return `HTTP 403 Forbidden`.

### 8.5 18-Column Spreadsheet Import/Export
The Contact module supports bulk Excel/CSV import and export with the following 18 columns:
1. `Company*`: Account name (must match an existing Account in CRM).
2. `Name*`: Contact full name (max 200).
3. `Department`: (max 100).
4. `Title`: (max 100).
5. `Contact number`: Phone/mobile number (max 50).
6. `Email`: Valid email format (max 100).
7. `LinkedIn URL`: Valid HTTP/HTTPS LinkedIn profile URL (max 500).
8. `City`: (max 100).
9. `Internal Note`: Free text notes (max 2000).
10. `Closed?`: Yes/No (boolean, default No).
11. `Follow-up Task Name`: Optional follow-up task summary (max 200).
12. `Last Contacted Date`: YYYY-MM-DD (required if follow-up task name is provided).
13. `Follow-up Period`: 1 Month, 3 Months, 6 Months, or 1 Year (required if follow-up task name is provided).
14. `Due Date`: YYYY-MM-DD (calculated from last contacted date + period if omitted, or explicitly provided).
15. `Follow-up Completed?`: Yes/No (default No).
16. `Follow-up Note`: Specific notes for the follow-up task.
17. `Created Date`: Read-only timestamp.
18. `Updated Date`: Read-only timestamp.

---

## 9. Business Lines Master Data & Account Relational Migration

### 9.1 Database Schema & Flyway Migration: `V5__business_lines_master_data.sql`
```sql
-- V5__business_lines_master_data.sql
-- Master-data Business Line lookup table and Account relational FK migration

CREATE TABLE business_lines (
    id VARCHAR(36) PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE')),
    has_deal_side BOOLEAN NOT NULL DEFAULT FALSE,
    created_by VARCHAR(36) NOT NULL REFERENCES users(id),
    created_date TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(36) NOT NULL REFERENCES users(id),
    updated_date TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_business_lines_name_ci UNIQUE (LOWER(name))
);

CREATE INDEX idx_business_lines_status ON business_lines(status);
CREATE INDEX idx_business_lines_has_deal_side ON business_lines(has_deal_side);

-- Initial Master-Data Seeds
INSERT INTO business_lines (id, name, description, status, has_deal_side, created_by, updated_by)
VALUES
    ('bl-healthcare', 'Healthcare', 'Healthcare sector, pharmaceutical institutions, clinical providers, and medical technology mandates.', 'ACTIVE', TRUE, 'usr-super', 'usr-super'),
    ('bl-pe-funds', 'Private Equity & Funds', 'Private equity firms, venture capital sponsors, LP networks, and special situation investment funds.', 'ACTIVE', TRUE, 'usr-super', 'usr-super'),
    ('bl-fin-advisory', 'Financial Advisory', 'Corporate finance, debt capital advisory, transaction structuring, and institutional valuation.', 'ACTIVE', FALSE, 'usr-super', 'usr-super'),
    ('bl-networking', 'Networking & Partnerships', 'Cross-border syndicate groups, enterprise channel ecosystems, and bilateral business councils.', 'ACTIVE', FALSE, 'usr-super', 'usr-super'),
    ('bl-tech-digital', 'Technology & Digital', 'Enterprise software, digital transformation platforms, and technological infrastructure.', 'ACTIVE', FALSE, 'usr-super', 'usr-super'),
    ('bl-infrastructure', 'Infrastructure & Real Assets', 'Energy transition, transport corridors, logistics hubs, and core infrastructure development.', 'INACTIVE', FALSE, 'usr-super', 'usr-super');

-- Relational Account Migration
-- 1. Add business_line_id column referencing business_lines(id)
ALTER TABLE accounts ADD COLUMN business_line_id VARCHAR(36) REFERENCES business_lines(id);

-- 2. Backfill accounts.business_line_id from existing legacy enum values
UPDATE accounts SET business_line_id = 'bl-healthcare' WHERE business_line = 'Healthcare';
UPDATE accounts SET business_line_id = 'bl-fin-advisory' WHERE business_line = 'Financial Advisory';
UPDATE accounts SET business_line_id = 'bl-networking' WHERE business_line = 'Networking & Partnerships';

-- 3. Set business_line_id NOT NULL
ALTER TABLE accounts ALTER COLUMN business_line_id SET NOT NULL;
CREATE INDEX idx_accounts_business_line_id ON accounts(business_line_id);

-- 4. Clean up any deal_side values for non-deal-side business lines
UPDATE accounts SET deal_side = NULL
WHERE business_line_id IN (SELECT id FROM business_lines WHERE has_deal_side = FALSE);

-- 5. Drop legacy enum column once migration verified
-- ALTER TABLE accounts DROP COLUMN business_line;
```

### 9.2 The Core Deal-Side Business Rule & Constraints
The CRM system strictly enforces the deal-side requirement based on the Business Line configuration:
1. **When `business_line.has_deal_side == TRUE`**:
   - `account.deal_side` is **MANDATORY**. Must be either `'BUY_SIDE'` or `'SELL_SIDE'`.
   - If missing on account create or update, backend must return `HTTP 400 Bad Request`:
     ```json
     {
       "status": 400,
       "error": "Bad Request",
       "message": "Validation failed for account payload",
       "errors": [
         { "field": "dealSide", "message": "Deal side is required for this business line" }
       ]
     }
     ```
2. **When `business_line.has_deal_side == FALSE`**:
   - `account.deal_side` is **STRICTLY PROHIBITED**. It must be `null` or omitted.
   - If an account submission contains a non-null `dealSide` for a business line where `has_deal_side == FALSE`, backend must return `HTTP 400 Bad Request`:
     ```json
     {
       "status": 400,
       "error": "Bad Request",
       "message": "Validation failed for account payload",
       "errors": [
         { "field": "dealSide", "message": "Deal side is not allowed for this business line" }
       ]
     }
     ```

### 9.3 Business Line Deactivation vs Deletion (No Hard Deletes)
Business lines **cannot be deleted** once created because existing accounts and historical transactions depend upon them.
- Deactivation is performed via `PATCH /api/business-lines/{id}/status` with body `{"status": "INACTIVE"}`.
- Deactivated business lines are excluded from `GET /api/business-lines/options` for new accounts.
- If an existing account already points to an inactive business line, the account form retains that business line with `(Inactive)` appended, allowing edits to other fields without breaking data integrity.

### 9.4 HTTP 409 Conflict with Affected Accounts Payload (Disabling Deal Side)
When an administrator edits a business line (`PUT /api/business-lines/{id}`) and changes `hasDealSide` from `true` to `false`:
1. The backend must query the count of accounts currently associated with this business line that have `deal_side IS NOT NULL`:
   ```sql
   SELECT COUNT(*) FROM accounts WHERE business_line_id = :id AND deal_side IS NOT NULL;
   ```
2. If `count > 0` and the request body did **not** include `"confirmClearDealSide": true`:
   - The backend must **reject** the update and return `HTTP 409 Conflict`:
     ```json
     {
       "status": 409,
       "error": "Conflict",
       "message": "Disabling deal-side will clear deal orientation for 42 existing accounts. Please confirm.",
       "affectedAccounts": 42
     }
     ```
3. When the administrator confirms in the UI dialog, the frontend re-submits the request with `"confirmClearDealSide": true`.
4. Upon receiving `"confirmClearDealSide": true`, the backend executes the update within a transaction:
   ```java
   @Transactional
   public BusinessLine updateBusinessLine(String id, UpdateBusinessLineDTO dto) {
       BusinessLine bl = businessLineRepository.findById(id).orElseThrow(...);
       if (bl.getHasDealSide() && !dto.getHasDealSide()) {
           long count = accountRepository.countByBusinessLineIdAndDealSideIsNotNull(id);
           if (count > 0 && !Boolean.TRUE.equals(dto.getConfirmClearDealSide())) {
               throw new BusinessLineConflictException(count, "Disabling deal-side will clear deal orientation for " + count + " existing accounts.");
           }
           // Cascade nullify deal_side on affected accounts
           accountRepository.clearDealSideForBusinessLine(id);
       }
       bl.setName(dto.getName());
       bl.setDescription(dto.getDescription());
       bl.setStatus(dto.getStatus());
       bl.setHasDealSide(dto.getHasDealSide());
       return businessLineRepository.save(bl);
   }
   ```

### 9.5 Active Lookups Endpoint `GET /api/business-lines/options`
- Accessible by **all authenticated users** (SUPER_ADMIN, ADMIN, and MEMBER).
- Returns a lightweight array of active business lines:
  ```json
  [
    { "id": "bl-healthcare", "name": "Healthcare", "hasDealSide": true },
    { "id": "bl-pe-funds", "name": "Private Equity & Funds", "hasDealSide": true },
    { "id": "bl-fin-advisory", "name": "Financial Advisory", "hasDealSide": false }
  ]
  ```
- Used by account forms, account filter dropdowns, and spreadsheet import validators.

### 9.6 Security & RBAC Matrix for Business Lines
| Endpoint | Method | Permitted Roles | Notes |
|---|---|---|---|
| `/api/business-lines` | `GET` | `SUPER_ADMIN`, `ADMIN` | Members receive HTTP 403 Forbidden |
| `/api/business-lines/options` | `GET` | `SUPER_ADMIN`, `ADMIN`, `MEMBER` | All authenticated users |
| `/api/business-lines/{id}` | `GET` | `SUPER_ADMIN`, `ADMIN` | Includes `accountCount` |
| `/api/business-lines` | `POST` | `SUPER_ADMIN`, `ADMIN` | Case-insensitive unique name validation (409) |
| `/api/business-lines/{id}` | `PUT` | `SUPER_ADMIN`, `ADMIN` | 409 conflict check if disabling deal side |
| `/api/business-lines/{id}/status` | `PATCH` | `SUPER_ADMIN`, `ADMIN` | Toggle `ACTIVE` / `INACTIVE` |

---

*This guide serves as the authoritative source of truth for the Java / Spring Boot implementation.*

