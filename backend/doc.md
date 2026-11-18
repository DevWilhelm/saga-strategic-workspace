# Sagasia CRM Backend — Architecture & Features Documentation

## 1. Executive Summary

This project is a stateless, production-grade Spring Boot backend for an internal Customer Relationship Management (CRM) platform. It provides enterprise security, internal user management, complete CRM entity management based on the official CRM Database ER Diagram, HMAC-SHA256 signed Bearer token authentication, PostgreSQL persistence, and interactive OpenAPI 3 (Swagger UI) documentation.

Unit and integration tests run entirely in an isolated in-memory H2 database, requiring no running external database or Docker containers.

---

## 2. Technology Stack

| Layer | Component | Version / Description |
|---|---|---|
| **Language** | Java | 25 LTS |
| **Framework** | Spring Boot | 4.1.1 (Spring Framework 7.x) |
| **Security** | Spring Security | 7.x (Stateless Bearer Filter Chain) |
| **Persistence** | Spring Data JPA / Hibernate | 7.4.x |
| **Primary Database** | PostgreSQL | 16 (Configurable via `.env`) |
| **Test Database** | H2 Database | 2.4.x (In-memory, `mem:sagasia_test`) |
| **Documentation** | SpringDoc OpenAPI | 3.1.0 (Swagger UI & OpenAPI v3) |
| **Boilerplate Reduction** | Project Lombok | Managed via compiler annotation processor |
| **Environment Management** | `me.paulschwarz:springboot4-dotenv` | 5.1.0 (Loads `.env` into Spring Environment; real environment variables win; off in tests) |
| **Cloud File Storage** | Azure Storage Blob SDK (`com.azure:azure-storage-blob`) | 12.28.1 (Enterprise cloud blob storage with local fallback) |
| **S3 / Spaces Storage** | AWS SDK v2 S3 (`software.amazon.awssdk:s3`) | 2.59.1 (DigitalOcean Spaces, AWS S3, MinIO) |

---

## 3. CRM Database ER Diagram & Data Model

The CRM database schema implements the complete domain model defined in `CRM Database ER Diagram-2.pdf`:

### Entity Relationship Diagram

```mermaid
erDiagram
    USER ||--o{ ACCOUNT : "owns / creates / updates"
    USER ||--o{ CONTACT : "owns / creates / updates"
    USER ||--o{ FOLLOW_UP : "owns"
    
    CATEGORY ||--o{ SUB_CATEGORY : "contains"
    CATEGORY ||--o{ ACCOUNT : "classifies"
    SUB_CATEGORY ||--o{ ACCOUNT : "classifies"
    SERVICE ||--o{ ACCOUNT : "is assigned to"
    BUSINESS_LINE ||--o{ ACCOUNT : "defines line & deal side"
    
    ACCOUNT ||--o{ CONTACT : "has"
    CONTACT ||--o{ FOLLOW_UP : "has"

    BUSINESS_LINE {
        UUID id PK
        string name UK
        string description
        enum status "ACTIVE, INACTIVE"
        boolean has_deal_side
        UUID created_by FK
        date created_date
        UUID updated_by FK
        date updated_date
    }

    USER {
        UUID id PK
        string name
        string code "optional"
        string display_name
        string email UK
        string phone_no
        string password
        enum role "ADMIN"
        enum status "ACTIVE, INACTIVE"
    }

    CATEGORY {
        UUID id PK
        string name
        string description
        enum status "ACTIVE, INACTIVE"
    }

    SUB_CATEGORY {
        UUID id PK
        string name
        UUID category_id FK
        string description
        enum status "ACTIVE, INACTIVE"
    }

    SERVICE {
        UUID id PK
        string name
        string description
        enum status "ACTIVE, INACTIVE"
    }

    ACCOUNT {
        UUID id PK
        string name
        string business_line
        string country
        string website_url
        UUID category_id FK
        UUID sub_category_id FK
        enum tier "TIER_1, TIER_2, TIER_3"
        UUID owner_id FK
        enum status "TBD, ACTIVE, INACTIVE, LEAD, PROSPECT"
        enum deal_side "BUY_SIDE, SELL_SIDE"
        UUID service_id FK
        string source_ref
        bigint contact_mapping
        string fund_info
        string note
        UUID created_by FK
        date created_date
        UUID updated_by FK
        date updated_date
    }

    CONTACT {
        UUID id PK
        string name
        UUID company_id FK
        string target_role
        string persona_category
        string role_keyword
        enum tier "TIER_1, TIER_2, TIER_3"
        string linkedin_search_name
        string linkedin_profile_url
        string email
        string phone_no
        string target_angle
        enum status "TBD, ACTIVE, INACTIVE, LEAD, PROSPECT"
        string next_step
        UUID owner_id FK
        string note
        enum relationship_status "HOT, WARM, COLD"
        boolean is_closed
        string remark
        UUID created_by FK
        date created_date
        UUID updated_by FK
        date updated_date
    }

    FOLLOW_UP {
        UUID id PK
        UUID contact_id FK
        date last_contacted_date
        int period "optional"
        date due_date
        string description_remark
        UUID owner_id FK
        string action
    }
```

### Entity Specifications

1. **`User` (`users` table)**:
   - `id`: UUID (PK)
   - `name`: Full name of user
   - `code`: User unique identifier / employee code (`optional`)
   - `display_name`: Display nickname
   - `email`: Corporate email address (`unique`, mandatory)
   - `phone_no`: Contact phone number
   - `password`: BCrypt hashed password
   - `role`: Role enum (`ADMIN`)
   - `status`: UserStatus enum (`ACTIVE`, `INACTIVE`)
   - `created_at` / `updated_at`: Timestamp tracking

2. **`Category` (`categories` table)**:
   - `id`: UUID (PK)
   - `name`: Category name
   - `description`: Text description
   - `status`: CommonStatus enum (`ACTIVE`, `INACTIVE`)

3. **`SubCategory` (`sub_categories` table)**:
   - `id`: UUID (PK)
   - `name`: Sub-category name
   - `category_id`: Foreign key referencing parent `Category`
   - `description`: Text description
   - `status`: CommonStatus enum (`ACTIVE`, `INACTIVE`)

4. **`Service` (`services` table)**:
   - `id`: UUID (PK)
   - `name`: Service / advisory offering name
   - `description`: Text description
   - `status`: CommonStatus enum (`ACTIVE`, `INACTIVE`)

5. **`Account` (`accounts` table)**:
   - `id`: UUID (PK)
   - `name`: Company or institution name
   - `business_line`: Core industry / line of business
   - `country`: Operating country
   - `website_url`: Official website
   - `category_id`: FK to `Category`
   - `sub_category_id`: FK to `SubCategory`
   - `tier`: Tier enum (`TIER_1`, `TIER_2`, `TIER_3`)
   - `owner_id`: FK to `User` (the responsible account manager)
   - `status`: AccountStatus enum (`TBD`, `ACTIVE`, `INACTIVE`, `LEAD`, `PROSPECT`)
   - `deal_side`: DealSide enum (`BUY_SIDE`, `SELL_SIDE`)
   - `service_id`: FK to `Service`
   - `source_ref`: External or deal source reference
   - `contact_mapping`: Numeric tracking ID
   - `fund_info`: Funding, AUM, or investment details
   - `note`: Rich internal text notes
   - `created_by` / `created_date`: Audit creator user and date
   - `updated_by` / `updated_date`: Audit modifier user and date

6. **`Contact` (`contacts` table)**:
   - `id`: UUID (PK)
   - `name`: Contact full name
   - `company_id`: FK to `Account` (company/firm association)
   - `target_role`: Executive or functional role
   - `persona_category`: Decision Maker, Influencer, Champion, etc.
   - `role_keyword`: Expertise keywords
   - `tier`: Tier enum (`TIER_1`, `TIER_2`, `TIER_3`)
   - `linkedin_search_name`: Search moniker
   - `linkedin_profile_url`: LinkedIn profile URL
   - `email`: Direct email address
   - `phone_no`: Direct phone number
   - `target_angle`: Pitch angle or strategic rationale
   - `status`: ContactStatus enum (`TBD`, `ACTIVE`, `INACTIVE`, `LEAD`, `PROSPECT`)
   - `next_step`: Concrete next milestone
   - `owner_id`: FK to `User`
   - `note`: Internal contact notes
   - `relationship_status`: RelationshipStatus enum (`HOT`, `WARM`, `COLD`)
   - `is_closed`: Boolean closure state
   - `remark`: Text remarks
   - `created_by` / `created_date`: Audit creator user and date
   - `updated_by` / `updated_date`: Audit modifier user and date

7. **`FollowUp` (`follow_ups` table)**:
   - `id`: UUID (PK)
   - `contact_id`: FK to `Contact`
   - `last_contacted_date`: Date of previous interaction
   - `period`: Cadence period in days (`optional`)
   - `due_date`: Scheduled date for the next follow-up
   - `description_remark`: Notes regarding discussion and action
   - `owner_id`: FK to `User`
   - `action`: Concrete deliverable or task to execute
   - `is_done`: Boolean completion state (`false` by default)
   - `done_date`: Date when marked as completed
   - `result_note`: Recorded outcome or meeting summary text

8. **`Opportunity` (`opportunities` table)**:
   - `id`: UUID (PK)
   - `account_id`: FK to `Account` (company/firm)
   - `contact_id`: FK to `Contact` (lead contact, must have been interviewed)
   - `business_line_id`: FK to `BusinessLine` (the service offering being sold)
   - `service_id`: FK to `Service` (optional legacy compatibility link)
   - `stage`: Stage enum (`QUALIFIED`, `CONTACT_MADE`, `PROPOSAL_SENT`, `NEGOTIATION`, `WON`, `LOST`)
   - `confidence`: Confidence enum (`LOW` 20%, `MEDIUM` 50%, `HIGH` 80%)
   - `estimated_value`: BigDecimal (estimated deal value in USD)
   - `final_value`: BigDecimal (actual closed deal value in USD, required when `WON`)
   - `target_date`: Scheduled deal target close date
   - `closed_date`: Actual deal close date (required when `WON`)
   - `lost_reason`: Text rationale for lost deals (required when `LOST`)
   - `owner_id`: FK to `User`
   - `notes`: Internal opportunity notes
   - `created_by` / `created_date`: Audit creator user and date
   - `updated_by` / `updated_date`: Audit modifier user and date

9. **`OpportunityStageHistory` (`opportunity_stage_history` table)**:
   - `id`: UUID (PK)
   - `opportunity_id`: FK to `Opportunity`
   - `from_stage`: Previous stage (`null` for initial creation)
   - `to_stage`: New stage transitioned to
   - `changed_by_id`: FK to `User` who performed the transition
   - `changed_at`: Timestamp of stage transition
   - `note`: Transition commentary or lost reason


---

## 4. Security & Authentication Architecture

The security model is inspired by modern stateless token authentication, with full support for dual identifier login (by user name OR corporate email):

### Authentication Flow

```mermaid
sequenceDiagram
    autonumber
    actor Client as Client / Swagger UI
    participant Sec as Spring Security Filter
    participant AuthCtrl as AuthController
    participant AuthSvc as AuthService
    participant TokenSvc as BearerTokenService
    participant DB as PostgreSQL / Repository

    Client->>AuthCtrl: POST /api/auth/login {identifier, password}
    AuthCtrl->>AuthSvc: login(request)
    AuthSvc->>DB: Fetch user by name or email (identifier) & status=ACTIVE
    AuthSvc->>AuthSvc: Verify BCrypt password
    AuthSvc->>TokenSvc: generateToken(UserPrincipal)
    TokenSvc-->>AuthSvc: Return "encodedPayload.signature"
    AuthSvc-->>Client: 200 OK {tokenType: "Bearer", accessToken: "..."}

    Note over Client,Sec: Subsequent requests with Authorization: Bearer <token>
    Client->>Sec: GET /api/accounts (Header: Bearer <token>)
    Sec->>TokenSvc: authenticate(token)
    TokenSvc->>TokenSvc: Verify HMAC-SHA256 signature & check expiry
    Sec->>Sec: Populate SecurityContextHolder with UserPrincipal
    Sec-->>Client: Proceed to Controller (200 OK)
```

### Bearer Token Structure
Tokens follow a lightweight, stateless format without external JWT libraries:
```text
<Base64Url(PayloadJSON)>.<Base64Url(HmacSHA256(PayloadJSON, Secret))>
```
- **Filter**: `BearerTokenAuthenticationFilter` intercepting every incoming HTTP request.
- **Stateless Sessions**: Session creation policy set to `SessionCreationPolicy.STATELESS`.
- **Custom Error Handling**:
  - `401 Unauthorized`: Handled via `RestAuthenticationEntryPoint` returning clean JSON.
  - `403 Forbidden`: Handled via `RestAccessDeniedHandler` returning clean JSON.

---

## 5. Environment & Sensitive Key Management (`.env`)

Sensitive parameters, database credentials, and seed passwords are decoupled from code and loaded from `.env` via `springboot4-dotenv`.

| Variable | Description | Default Fallback |
|---|---|---|
| `DB_HOST` | Database host | `127.0.0.1` |
| `DB_PORT` | Database port | `5432` |
| `DB_NAME` | PostgreSQL database name | `sagasia_crm` |
| `DB_USERNAME` | PostgreSQL username | `root` |
| `DB_PASSWORD` | PostgreSQL password | *(required, no default)* |
| `APP_SECURITY_TOKEN_SECRET` | HMAC-SHA256 secret key (≥ 32 chars) | *(required, no default; the app refuses to start without it)* |
| `APP_SECURITY_TOKEN_EXPIRATION_MINUTES` | Token lifetime in minutes | `120` |
| `APP_SECURITY_SEED_ADMIN_EMAIL` | Default seeded admin email | `admin@sagasia.com` |
| `APP_SECURITY_SEED_ADMIN_PASSWORD` | Seeded admin password | *(required, no default)* |
| `APP_CORS_ALLOWED_ORIGIN` | Allowed CORS origins (comma-separated) | `http://localhost:3000` |
| `SERVER_PORT` | Embedded Tomcat port | `8080` |

---

## 6. REST API Endpoints Specification

### Authentication (`/api/auth/**`) & Current User (`/api/me/**`)

| Method | Endpoint | Access | Summary |
|---|---|---|---|
| `POST` | `/api/auth/login` | Public | Authenticates user via name or email; returns access token, refresh token, and user summary. |
| `POST` | `/api/auth/refresh` | Public | Exchanges a valid refresh token for a new access token and refresh token (active users only). |
| `GET` | `/api/auth/me` | Authenticated | Retrieves current authenticated user's profile details. |
| `GET` | `/api/me` | Authenticated | Retrieves current authenticated user profile, permissions, and authorities. |
| `PUT` | `/api/me` | Authenticated | Updates current authenticated user profile details. |
| `POST` | `/api/me/change-password` | Authenticated | Changes current user's password. |
| `POST` | `/api/me/photo` | Authenticated | Uploads current user's profile photo. |
| `DELETE` | `/api/me/photo` | Authenticated | Removes current user's profile photo. |

### User Management (`/api/users/**`)

| Method | Endpoint | Access | Summary | Status |
|---|---|---|---|---|
| `POST` | `/api/users` | `ADMIN`, `SUPER_ADMIN` | Creates a new user with BCrypt hashed password and optional code. | `201 Created` |
| `GET` | `/api/users` | `ADMIN`, `SUPER_ADMIN` | Returns a paginated list of all users (`page`, `size`, `sort`). | `200 OK` |
| `GET` | `/api/users/options` | Authenticated | Returns active users for dropdowns (`id`, `name`, `code`, `photoUrl`). | `200 OK` |
| `GET` | `/api/users/{id}` | `ADMIN`, `SUPER_ADMIN` | Retrieves a single user profile by UUID. | `200 OK` |
| `PUT` | `/api/users/{id}` | `ADMIN`, `SUPER_ADMIN` | Updates user details, code, role, status, or resets password. | `200 OK` |
| `PATCH` | `/api/users/{id}/status` | `ADMIN`, `SUPER_ADMIN` | Quick toggle between ACTIVE / INACTIVE status (prevents self-deactivation). | `200 OK` |
| `POST` | `/api/users/{id}/reset-password` | `ADMIN`, `SUPER_ADMIN` | Resets a managed user's password. | `204 No Content` |
| `DELETE` | `/api/users/{id}` | `ADMIN`, `SUPER_ADMIN` | Permanently removes a user by UUID. | `204 No Content` |

### Category Management (`/api/categories/**`)

| Method | Endpoint | Access | Summary | Status |
|---|---|---|---|---|
| `POST` | `/api/categories` | `ADMIN`, `SUPER_ADMIN` | Creates a new industry/account category. | `201 Created` |
| `GET` | `/api/categories` | `ADMIN`, `SUPER_ADMIN` | Returns a paginated list of all categories. | `200 OK` |
| `GET` | `/api/categories/options` | Authenticated | Returns active categories for form dropdowns. | `200 OK` |
| `GET` | `/api/categories/{id}` | `ADMIN`, `SUPER_ADMIN` | Retrieves a single category by UUID. | `200 OK` |
| `PUT` | `/api/categories/{id}` | `ADMIN`, `SUPER_ADMIN` | Updates category name, description, or status. | `200 OK` |
| `PATCH` | `/api/categories/{id}/status` | `ADMIN`, `SUPER_ADMIN` | Updates category status. | `200 OK` |
| `DELETE` | `/api/categories/{id}` | `ADMIN`, `SUPER_ADMIN` | Permanently deletes a category by UUID. | `204 No Content` |

### Sub-Category Management (`/api/sub-categories/**`)

| Method | Endpoint | Access | Summary | Status |
|---|---|---|---|---|
| `POST` | `/api/sub-categories` | `ADMIN`, `SUPER_ADMIN` | Creates a new sub-category linked to a parent category. | `201 Created` |
| `GET` | `/api/sub-categories` | `ADMIN`, `SUPER_ADMIN` | Returns a paginated list of all sub-categories. | `200 OK` |
| `GET` | `/api/sub-categories/options` | Authenticated | Returns active sub-categories (optionally filtered by `categoryId`). | `200 OK` |
| `GET` | `/api/sub-categories/by-category/{categoryId}` | `ADMIN`, `SUPER_ADMIN` | Lists all sub-categories belonging to a parent category. | `200 OK` |
| `GET` | `/api/sub-categories/{id}` | `ADMIN`, `SUPER_ADMIN` | Retrieves a single sub-category by UUID. | `200 OK` |
| `PUT` | `/api/sub-categories/{id}` | `ADMIN`, `SUPER_ADMIN` | Updates sub-category name, parent, description, or status. | `200 OK` |
| `PATCH` | `/api/sub-categories/{id}/status` | `ADMIN`, `SUPER_ADMIN` | Updates sub-category status. | `200 OK` |
| `DELETE` | `/api/sub-categories/{id}` | `ADMIN`, `SUPER_ADMIN` | Permanently deletes a sub-category by UUID. | `204 No Content` |

### Service Management (`/api/services/**`)

| Method | Endpoint | Access | Summary | Status |
|---|---|---|---|---|
| `POST` | `/api/services` | `ADMIN`, `SUPER_ADMIN` | Creates a new CRM offering / advisory service. | `201 Created` |
| `GET` | `/api/services` | `ADMIN`, `SUPER_ADMIN` | Returns a paginated list of all services. | `200 OK` |
| `GET` | `/api/services/options` | Authenticated | Returns active services for dropdowns. | `200 OK` |
| `GET` | `/api/services/{id}` | `ADMIN`, `SUPER_ADMIN` | Retrieves a single service by UUID. | `200 OK` |
| `PUT` | `/api/services/{id}` | `ADMIN`, `SUPER_ADMIN` | Updates service name, description, or status. | `200 OK` |
| `PATCH` | `/api/services/{id}/status` | `ADMIN`, `SUPER_ADMIN` | Updates service status. | `200 OK` |
| `DELETE` | `/api/services/{id}` | `ADMIN`, `SUPER_ADMIN` | Permanently deletes a service by UUID. | `204 No Content` |

### Business Line Management (`/api/business-lines/**`)

| Method | Endpoint | Access | Summary | Status |
|---|---|---|---|---|
| `GET` | `/api/business-lines` | `ADMIN`, `SUPER_ADMIN` | Returns a paginated list of business lines with search (`q`), filters (`status`, `hasDealSide`), and `accountCount`. | `200 OK` |
| `GET` | `/api/business-lines/options` | Authenticated | Returns active business lines for dropdowns and forms (`id`, `name`, `hasDealSide`). | `200 OK` |
| `GET` | `/api/business-lines/{id}` | `ADMIN`, `SUPER_ADMIN` | Retrieves a single business line by UUID with `accountCount`. | `200 OK` |
| `POST` | `/api/business-lines` | `ADMIN`, `SUPER_ADMIN` | Creates a new business line. Validates case-insensitive unique name (409 Conflict). | `201 Created` |
| `PUT` | `/api/business-lines/{id}` | `ADMIN`, `SUPER_ADMIN` | Updates business line. If disabling `hasDealSide` when accounts have `dealSide != null`, returns 409 Conflict with `affectedAccounts` unless `confirmClearDealSide: true`. | `200 OK` |
| `PATCH` | `/api/business-lines/{id}/status` | `ADMIN`, `SUPER_ADMIN` | Updates business line status (`ACTIVE` / `INACTIVE`). | `200 OK` |

### Account Management (`/api/accounts/**`)

| Method | Endpoint | Access | Summary | Status |
|---|---|---|---|---|
| `POST` | `/api/accounts` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Creates a new account/company with category, owner, and deal side. | `201 Created` |
| `GET` | `/api/accounts` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Returns a paginated list of all accounts. | `200 OK` |
| `GET` | `/api/accounts/lookups` | Authenticated | Returns reference metadata for account forms and filter dropdowns. | `200 OK` |
| `GET` | `/api/accounts/by-owner/{ownerId}` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Lists all accounts managed by a specific owner user. | `200 OK` |
| `GET` | `/api/accounts/{id}` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Retrieves a single account by UUID. | `200 OK` |
| `GET` | `/api/accounts/{id}/contacts` | Authenticated | Retrieves contacts associated with the given account. | `200 OK` |
| `GET` | `/api/accounts/{id}/notes` | Authenticated | Retrieves historical activity notes for the given account. | `200 OK` |
| `POST` | `/api/accounts/{id}/notes` | Authenticated | Appends a new historical activity note to the account. | `201 Created` |
| `GET` | `/api/accounts/{id}/deals` | Authenticated | Retrieves deal pipeline records for the account. | `200 OK` |
| `PUT` | `/api/accounts/{id}` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Updates account fields, tier, deal side, relations, and notes. | `200 OK` |
| `DELETE` | `/api/accounts/{id}` | `ADMIN`, `SUPER_ADMIN` | Permanently deletes an account by UUID. | `204 No Content` |

### Contact Management (`/api/contacts/**`)

| Method | Endpoint | Access | Summary | Status |
|---|---|---|---|---|
| `POST` | `/api/contacts` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Creates a new business contact associated with a company. | `201 Created` |
| `GET` | `/api/contacts` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Returns a paginated list of all contacts. | `200 OK` |
| `GET` | `/api/contacts/options` | Authenticated | Returns active open contacts for dropdowns. | `200 OK` |
| `GET` | `/api/contacts/by-company/{companyId}` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Lists all contacts belonging to an account / company. | `200 OK` |
| `GET` | `/api/contacts/by-owner/{ownerId}` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Lists all contacts assigned to an owner user. | `200 OK` |
| `GET` | `/api/contacts/{id}` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Retrieves a single contact by UUID. | `200 OK` |
| `GET` | `/api/contacts/{contactId}/follow-ups` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Lists all follow-up records for a specific contact. | `200 OK` |
| `POST` | `/api/contacts/{contactId}/follow-ups` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Schedules a new follow-up for a specific contact. | `201 Created` |
| `PUT` | `/api/contacts/{id}` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Updates contact details, role, tier, and relationship status. | `200 OK` |
| `DELETE` | `/api/contacts/{id}` | `ADMIN`, `SUPER_ADMIN` | Permanently deletes a contact by UUID. | `204 No Content` |

### Follow-Up Management (`/api/follow-ups/**`)

| Method | Endpoint | Access | Summary | Status |
|---|---|---|---|---|
| `POST` | `/api/follow-ups` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Logs a new follow-up activity with due date, contact ID, and action item. | `201 Created` |
| `GET` | `/api/follow-ups` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Returns a paginated list of all follow-up records with search (`q`), state filter (`all`, `overdue`, `today`, `week`, `upcoming`, `done`), contact filter (`contactId`), owner filter (`ownerId`), and sorting. | `200 OK` |
| `GET` | `/api/follow-ups/counts` | Authenticated | Returns summary counts by state (`overdue`, `today`, `week`, `upcoming`, `done`, `all`). | `200 OK` |
| `GET` | `/api/follow-ups/by-contact/{contactId}` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Lists all follow-up records for a specific contact. | `200 OK` |
| `GET` | `/api/follow-ups/by-owner/{ownerId}` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Lists all follow-up records assigned to an owner user. | `200 OK` |
| `GET` | `/api/follow-ups/{id}` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Retrieves a single follow-up by UUID. | `200 OK` |
| `PUT` | `/api/follow-ups/{id}` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Updates follow-up schedule, period, action, or remarks. | `200 OK` |
| `PATCH` | `/api/follow-ups/{id}/done` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Marks a follow-up as done with outcome note and optional next follow-up. | `200 OK` |
| `DELETE` | `/api/follow-ups/{id}` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Permanently deletes a follow-up record by UUID. | `204 No Content` |

### Pipeline (Opportunity) Management (`/api/opportunities/**`)

| Method | Endpoint | Access | Summary | Status |
|---|---|---|---|---|
| `POST` | `/api/opportunities` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Creates a new pipeline opportunity (starts in `QUALIFIED`, checks duplicate open deals on account & business line, creates stage history). | `201 Created` |
| `GET` | `/api/opportunities` | Authenticated | Returns a paginated list of opportunities with filters (`q`, `stage`, `ownerId`, `businessLineId`, `serviceId`, `accountId`, `contactId`, `closedWithinDays`, `sort`). All values in USD. | `200 OK` |
| `GET` | `/api/opportunities/board` | Authenticated | Returns visual Kanban board with 5 stage columns, aggregated USD valuations (`value`, `weightedValue`), and cards. | `200 OK` |
| `GET` | `/api/opportunities/summary` | Authenticated | Returns summary metrics: open deals, pipeline value (USD), weighted value (USD), won value (USD), average deal (USD), win rate (%), average cycle days, and stale deals count. | `200 OK` |
| `GET` | `/api/opportunities/{id}` | Authenticated | Retrieves single opportunity details by UUID. | `200 OK` |
| `PATCH` | `/api/opportunities/{id}` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Updates opportunity fields (excluding stage). Won/Lost deals allow only note update. | `200 OK` |
| `POST` | `/api/opportunities/{id}/stage` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Transitions opportunity stage with stage-specific rules (`WON` requires `finalValue` & `closedDate`, `LOST` requires `lostReason`). Reopening requires Admin. | `200 OK` |
| `GET` | `/api/opportunities/{id}/history` | Authenticated | Retrieves reverse-chronological list of stage transitions. | `200 OK` |
| `DELETE` | `/api/opportunities/{id}` | `MEMBER`, `ADMIN`, `SUPER_ADMIN` | Permanently deletes an opportunity and its history. | `204 No Content` |

### Settings Management (`/api/settings/**`)

| Method | Endpoint | Access | Summary | Status |
|---|---|---|---|---|
| `GET` | `/api/settings/exchange-rate` | Authenticated | Retrieves current USD to THB global exchange rate. | `200 OK` |
| `PUT` | `/api/settings/exchange-rate` | `ADMIN`, `SUPER_ADMIN` | Updates USD to THB conversion rate (1.0 to 1000.0). | `200 OK` |

### Executive Dashboard Analytics (`/api/dashboard/**`)

| Method | Endpoint | Access | Summary | Status |
|---|---|---|---|---|
| `GET` | `/api/dashboard/kpis` | Authenticated | Returns executive KPI card numbers: total accounts, people named, meetings (HOT relationship), overdue follow-ups. | `200 OK` |
| `GET` | `/api/dashboard/funnel` | Authenticated | Returns 4-stage outreach funnel counts and conversion percentages (`TO_CONTACT`, `CONNECTED`, `MESSAGED`, `MEETINGS`). | `200 OK` |
| `GET` | `/api/dashboard/follow-ups` | Authenticated | Returns scheduled follow-ups categorized as `OVERDUE`, `TODAY`, or `THIS_WEEK`. | `200 OK` |
| `GET` | `/api/dashboard/charts` | Authenticated | Returns chart datasets: relationship temperature, accounts by tier, and deal side distribution. | `200 OK` |
| `GET` | `/api/dashboard/priority-contacts` | Authenticated | Returns top Tier 1 contacts prioritized by follow-up urgency and relationship temperature. | `200 OK` |
| `GET` | `/api/dashboard/recent-accounts` | Authenticated | Returns recently active and modified accounts. | `200 OK` |
| `GET` | `/api/dashboard/filter-options` | Authenticated | Returns metadata for dashboard dropdown filters (business lines, owners, tiers, deal sides, countries). | `200 OK` |
| `GET` | `/api/dashboard/stale-contacts` | Authenticated | Returns contacts without follow-up or without interaction in over 30 days. | `200 OK` |
| `GET` | `/api/dashboard/accounts-by-category` | Authenticated | Returns accounts grouped by industry/category. | `200 OK` |
| `GET` | `/api/dashboard/accounts-per-owner` | Authenticated | Returns accounts managed and overdue follow-up counts per owner. | `200 OK` |

---

## 7. Swagger / OpenAPI 3.0 Documentation Setup

The backend comes configured with **SpringDoc OpenAPI 3.1.0** and interactive Swagger UI.

### Accessing Swagger UI
When the server is running on `http://localhost:8080`:
- **UI Explorer**: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
- **OpenAPI JSON**: [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs)

### Authorizing via Swagger UI
1. Navigate to `/swagger-ui.html`.
2. Expand the `POST /api/auth/login` endpoint under **Authentication**.
3. Click **Try it out**, enter admin credentials using **email**:
   ```json
   {
     "identifier": "admin@sagasia.com",
     "password": "<your-admin-password>"
   }
   ```
   Or log in using the admin's **name** instead:
   ```json
   {
     "identifier": "Administrator",
     "password": "<your-admin-password>"
   }
   ```
4. Click **Execute** and copy the `accessToken` from the response body.
5. Click the green **Authorize 🔓** button at the top right of the Swagger UI page.
6. Paste the token into the `Value` field (no `Bearer ` prefix needed).
7. Click **Authorize** then **Close**. All protected endpoints can now be executed directly from the UI.

---

## 8. File Storage (Local, Azure Blob, DigitalOcean Spaces / S3)

The CRM backend provides an enterprise, pluggable storage architecture for uploaded documents, proposals, attachments, and images via the `StorageService` abstraction. It supports local disk storage for development, and **Microsoft Azure Blob Storage** or any **S3-compatible storage** (DigitalOcean Spaces, AWS S3, MinIO) for production.

> On DigitalOcean App Platform, the local disk is wiped on every deploy, so production must use `s3` (Spaces) or `azure`.

### Storage Architecture

- **`StorageService` Interface**:
  - `String storeFile(MultipartFile file, String storedFileName)`: Uploads and returns the storage reference.
  - `Resource loadAsResource(String storagePath)`: Loads the file as a streaming Spring Resource.
  - `void deleteFile(String storagePath)`: Deletes the asset from the storage medium.
  - `String getDirectUrl(String storagePath)`: Returns direct blob URL (if applicable).
  - `String getProviderType()`: Returns the active provider type (`"local"`, `"azure"` or `"s3"`).
- **`LocalStorageServiceImpl`**:
  - Activated when `app.storage.provider=local` (default).
  - Persists assets into `app.upload.dir` (default: `uploads`).
- **`AzureBlobStorageServiceImpl`**:
  - Activated when `app.storage.provider=azure`.
  - Connects to Azure Blob Storage using `BlobServiceClient` and `BlobContainerClient`.
  - Automatically provisions the target container (e.g. `crm-files`) on startup if it does not exist.
  - Uploads blobs with proper MIME `BlobHttpHeaders` and streams content on demand without buffering entire files in heap memory.
- **`S3StorageServiceImpl`**:
  - Activated when `app.storage.provider=s3`.
  - Uses the AWS SDK v2 `S3Client`, which also works with DigitalOcean Spaces and MinIO.
  - Objects are private; downloads stream through the backend, which checks permissions first.
  - The bucket must already exist. On startup the backend checks it and logs a warning if it can't be reached.

### Configuring Microsoft Azure Blob Storage

Set the following environment variables in `backend/.env` or system environment:

#### Option A: Azure Storage Connection String (Recommended)
```env
APP_STORAGE_PROVIDER=azure
AZURE_STORAGE_CONNECTION_STRING=DefaultEndpointsProtocol=https;AccountName=<your_account_name>;AccountKey=<your_account_key>;EndpointSuffix=core.windows.net
AZURE_STORAGE_CONTAINER_NAME=crm-files
```

#### Option B: Azure Storage Account Name & Key
```env
APP_STORAGE_PROVIDER=azure
AZURE_STORAGE_ACCOUNT_NAME=<your_account_name>
AZURE_STORAGE_ACCOUNT_KEY=<your_account_key>
AZURE_STORAGE_CONTAINER_NAME=crm-files
```

#### Option C: Custom Blob Endpoint (Azurite / Managed Identity)
```env
APP_STORAGE_PROVIDER=azure
AZURE_STORAGE_BLOB_ENDPOINT=http://127.0.0.1:10000/<your_account_name>
AZURE_STORAGE_CONTAINER_NAME=crm-files
```

### Configuring DigitalOcean Spaces (S3)

1. In the DigitalOcean control panel, create a Spaces bucket in the same region as the app (for example `sgp1`) and keep **File Listing** set to **Restricted**.
2. Under **API → Spaces Keys**, create an access key limited to that bucket with read/write access.
3. Set these environment variables in `backend/.env`, or as encrypted variables in App Platform:

```env
APP_STORAGE_PROVIDER=s3
S3_ENDPOINT=https://sgp1.digitaloceanspaces.com
S3_REGION=us-east-1
S3_BUCKET=<your-bucket-name>
S3_ACCESS_KEY=<your-spaces-access-key>
S3_SECRET_KEY=<your-spaces-secret-key>
# Optional folder inside the bucket
S3_KEY_PREFIX=crm-files/
```

Spaces ignores the region, so `us-east-1` is fine. For AWS S3, leave `S3_ENDPOINT` empty and set the bucket's real region. For MinIO or another local S3 server, set `S3_ENDPOINT=http://127.0.0.1:9000` and `S3_PATH_STYLE_ACCESS=true`.

Switching providers does not move existing files: files uploaded before the switch stay where they were stored and can't be opened until they are copied to the new bucket with the same names.

### File Endpoints

- `POST /api/files/upload`: Upload single file (multipart form data). Automatically bound to authenticated user.
- `POST /api/files/upload-multiple`: Batch file upload.
- `GET /api/files`: Paginated file listing with search (`q`) and uploader filter (`userId`).
- `GET /api/files/my`: List files uploaded by the current authenticated user.
- `GET /api/files/{id}`: Retrieve file metadata.
- `GET /api/files/{id}/view`: Preview/stream file inline with MIME headers (PDFs, images).
- `GET /api/files/{id}/download`: Download file as attachment.
- `PATCH /api/files/{id}`: Rename file (restricted to uploader or admin).
- `DELETE /api/files/{id}`: Delete file from storage (local, Azure or S3) and database.

---

## 9. Testing Strategy

The test suite runs with `@ActiveProfiles("test")` configured in [`src/test/resources/application-test.properties`](file:///home/r-i-d/Documents/repo/crm/backend/src/test/resources/application-test.properties).

- **In-Memory H2**: `jdbc:h2:mem:sagasia_test` creates and drops schemas cleanly between test cycles.
- **Zero External Dependencies**: Tests run without Docker, PostgreSQL, or network connections.
- **Passing Tests (33 total)**:
  - `SagasiaApplicationTests` (1 test): Context loading verification.
  - `AuthControllerIntegrationTests` (6 tests):
    1. Successful user login by email (`admin@test.com`).
    2. Successful user login by name (`Administrator`).
    3. Retrieval of `/api/auth/me` with Bearer token.
    4. Rejection of unauthenticated requests (`401 Unauthorized`).
    5. Rejection of invalid credentials (`401 Unauthorized`).
    6. Rejection of public registration (`401 Unauthorized`).
  - `UserControllerIntegrationTests` (7 tests):
    1. Admin creates user with code (`201 Created`).
    2. Prevention of duplicate email registrations (`400 Bad Request`).
    3. Paginated user listing (`200 OK`).
    4. User lookup by UUID (`200 OK`).
    5. User update with new code and details (`200 OK`).
    6. User deletion (`204 No Content`).
    7. Rejection of unauthenticated calls to `/api/users` (`401 Unauthorized`).
  - `CrmCrudIntegrationTests` (19 tests):
    1. Category creation (`201 Created`).
    2. Category get by ID & paginated listing.
    3. Category update (`200 OK`).
    4. SubCategory creation linked to parent Category (`201 Created`).
    5. SubCategory get by ID, paginated listing & by-category filter.
    6. SubCategory update (`200 OK`).
    7. Service creation (`201 Created`).
    8. Service get by ID & paginated listing.
    9. Service update (`200 OK`).
    10. Account creation with Category, SubCategory, Service, Owner, and Deal Side.
    11. Account get by ID, paginated listing & by-owner filter.
    12. Account update (`200 OK`).
    13. Contact creation with Account association, tier, and relationship status.
    14. Contact get by ID, paginated listing, by-company & by-owner filters.
    15. Contact update (`200 OK`).
    16. FollowUp creation with Contact reference, schedule period, and action item.
    17. FollowUp get by ID, paginated listing, by-contact & by-owner filters.
    18. FollowUp update (`200 OK`).
    19. Cascaded delete verification across FollowUp, Contact, Account, Service, SubCategory, and Category.
  - `BusinessLineControllerIntegrationTests` (11 tests):
    1. Paginated listing of business lines requires `ADMIN` / `SUPER_ADMIN` (MEMBER returns `403 Forbidden`).
    2. Active options dropdown accessible by all authenticated users including `MEMBER`.
    3. Business line detail retrieval with account count.
    4. Successful business line creation with unique name.
    5. Rejection of duplicate business line name case-insensitively (`409 Conflict`).
    6. Updating business line details (name, description, status).
    7. Preventing deal-side disabling when existing accounts have dealSide set without confirmation (`409 Conflict` returning `affectedAccounts`).
    8. Cascading deal-side nullification when disabling deal-side with `confirmClearDealSide: true`.
    9. Status toggling between `ACTIVE` and `INACTIVE` (`200 OK`).
    10. Enforcing mandatory deal-side when account is assigned to a business line with `hasDealSide == true` (`400 Bad Request`).
    11. Enforcing prohibited deal-side when account is assigned to a business line with `hasDealSide == false` (`400 Bad Request`).

Execute all tests anytime using:
```bash
./mvnw test
```

---

## 10. How to Start the Backend

### Prerequisites
- Java 25 JDK
- PostgreSQL service running locally (no Docker used)

### Steps
1. **Start PostgreSQL**:
   ```bash
   sudo service postgresql start
   ```

2. **Verify Database and User**:
   ```bash
   sudo -u postgres psql -c "CREATE USER root WITH PASSWORD '<your-db-password>' SUPERUSER;"
   sudo -u postgres psql -c "CREATE DATABASE sagasia_crm OWNER root;"
   ```

3. **Run the Application**:
   ```bash
   ./mvnw spring-boot:run
   ```

4. **Verify Application Health**:
   ```bash
   curl http://localhost:8080/actuator/health
   # Returns: {"status":"UP"}
   ```
