# Delete rules (draft)

Status: **Draft for review** (Wilhelm → Blackzeard). The frontend calls these endpoints today, and the MSW mocks enforce these rules. The backend endpoints already exist unless marked new, but need the checks below.

All deletes are permanent. The screens ask for confirmation first, and show the API's `message` when a delete is refused.

## Categories, Sub-categories, Services and Industries: deactivate first

All four follow the same order, checked in this order:

1. **Still active:** refuse with 409: `"Investor is still active. Deactivate it first, then delete it."`
2. **Still in use:** refuse with 409, as below, even though it is inactive.
3. Otherwise, delete.

Screens show Delete greyed out on active records, but the API must enforce this too.

## When a record is in use

Refuse with **409**, and a `message` that says what is using it and what to do instead:

```json
{ "status": 409, "error": "Conflict", "message": "Investor is used by 34 accounts and 2 sub-categories. Deactivate it instead, or remove those first." }
```

Without these checks, the database rejects the delete and people only see a generic error.

## Rules

| Endpoint | Who | Refused with 409 when | Also removes |
|---|---|---|---|
| `DELETE /api/accounts/{id}` | `account.delete`: Admin, Super Admin | It has contacts or deals | Its notes. Files stay, with their account and contact links cleared |
| `DELETE /api/opportunities/{id}` | Whoever manages the deal. **Won or Lost: Admin and Super Admin only** (403) | | Its stage history |
| `DELETE /api/contacts/{id}` | `contact.delete`: as today | It has deals | Its follow-ups |
| `DELETE /api/follow-ups/{id}` | `followup.manage`, including the contact owner's manager | | |
| `DELETE /api/categories/{id}` | `lookup.manage` | Active, or accounts or sub-categories use it | |
| `DELETE /api/sub-categories/{id}` | `lookup.manage` | Active, or accounts use it | |
| `DELETE /api/services/{id}` (shown as Industries) | `lookup.manage` | Active, or accounts use it | |
| **New:** `DELETE /api/business-lines/{id}` (shown as Services) | `businessLine.delete`: Admin, Super Admin | Financial / M&A (`uses_fa_pipeline`), active, or accounts or deals use it | |

`account.delete` and `businessLine.delete` are new permissions. Members don't have them.

## Backend changes needed

1. **All of the above:** add the 409 checks, including "deactivate first". `AccountServiceImpl`, `CategoryServiceImpl`, `SubCategoryServiceImpl` and `ServiceEntityServiceImpl` delete straight away today. `BusinessLineController` has no delete endpoint yet, so that one is new.
2. **Contacts:** `ContactServiceImpl.deleteContact` needs to refuse when there are deals, and remove the contact's follow-ups. `follow_up.contact_id` is required and nothing removes those rows, so a contact with follow-ups probably can't be deleted today. Please test this.
3. **Deals:** `OpportunityServiceImpl.deleteOpportunity` needs the Admin-only rule for Won and Lost deals.
4. **Accounts:** `deleteAccount` needs to clear the account and contact links on its files, and needs the `account.delete` permission check.

## Deliberately no delete

- **Users:** they own accounts, contacts and deals, and their names appear in history, so they use Deactivate. Please consider restricting `DELETE /api/users/{id}`, which exists today with no check for what the user owns.
- **Account notes:** there's no delete yet, because the backend has no notes API (DL-04).
