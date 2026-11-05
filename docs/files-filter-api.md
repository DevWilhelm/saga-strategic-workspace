# Files & Assets — search and filters (draft)

Status: **Draft for review** (Wilhelm → Blackzeard). The frontend sends these params today and the MSW mock
(`frontend/src/mocks/handlers/files.ts`) applies them. No new table or column is needed.

## `GET /api/files`

All params are optional and combine with AND. Response stays a Spring `Page<FileResponse>`.

| Param | Type | Meaning | Backend today |
|---|---|---|---|
| `q` | string | Case-insensitive "contains" on file name, account name, contact name, uploader name, uploader email | ✅ done |
| `userId` | uuid | Uploaded by this user | ✅ done |
| `accountId` | uuid | Linked to this account (for a Files tab on the account page later; the Files page finds an account through `q`) | ➕ add |
| `linked` | boolean | `false`: no account linked. `true`: any account linked | ➕ add |
| `minSize` | long (bytes) | `file_size >= minSize` | ➕ add |
| `maxSize` | long (bytes) | `file_size < maxSize` | ➕ add |
| `modifiedFrom` | date `YYYY-MM-DD` | `updated_at >=` start of that day, Asia/Bangkok | ➕ add |
| `page`, `size` | int | As now | ✅ done |
| `sort` | `field,asc\|desc` | `fileName`, `fileSize`, `updatedAt`, `createdAt`, `uploadedBy` (user name). Default `createdAt,desc` | ➕ add (sort is ignored today) |

400 with field errors when `accountId`/`userId` isn't a UUID, `minSize`/`maxSize` < 0, `minSize` ≥ `maxSize`, or `modifiedFrom` isn't a date.

### What the page sends

| Filter on the page | Params |
|---|---|
| Associated to: Linked to an account / Not linked | `linked=true` / `linked=false` |
| Search "Siam Care" (account, contact or uploader name) | `q=Siam Care` |
| Uploaded by | `userId=…` |
| File size: Under 1 MB · 1–10 MB · 10–100 MB · Over 100 MB | `maxSize=1048576` · `minSize=1048576&maxSize=10485760` · `minSize=10485760&maxSize=104857600` · `minSize=104857600` |
| Last modified: 7 days · 30 days · 90 days · 12 months | `modifiedFrom` = today − (N − 1) days |

## Implementation note

`FileServiceImpl.getAllFiles` currently loads every file and filters in Java. With more filters, move it into the
query so paging and sorting happen in the database, for example `FileRepository extends
JpaSpecificationExecutor<FileEntity>` and one `Specification` per param:

```java
Specification<FileEntity> spec = Specification.allOf(
    FileSpecs.search(q),            // lower(file_name|account.name|contact.name|user.name|user.email) like %q%
    FileSpecs.uploadedBy(userId),
    FileSpecs.account(accountId),
    FileSpecs.linked(linked),       // account is null / is not null
    FileSpecs.sizeAtLeast(minSize),
    FileSpecs.sizeBelow(maxSize),
    FileSpecs.modifiedFrom(modifiedFrom));
return fileRepository.findAll(spec, pageable).map(this::toFileResponse);
```

Use left joins for account and contact (both are optional). Map `uploadedBy` in `sort` to `user.name`.
