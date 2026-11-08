# Pipeline (Opportunity) API — draft

Status: **Draft for review** (Wilhelm → Blackzeard). Fold into `api-contract.md` once agreed.
Depends on **DL-04** (client approval for tables not in the ERD).

The frontend runs against MSW mocks of exactly these endpoints (`frontend/src/mocks/handlers/opportunities.ts`).

## Names

The screens and the API use different names, matching sagasiaconsulting.com:

| On screen | In the API and database | Examples |
|---|---|---|
| **Service** | business line (`businessLineId`, `business_line`) | Strategy & Growth, Financial / M&A |
| **Industry** | service (`serviceId`, `service`) | Healthcare & Life Sciences, Energy & Renewables |

There are two pipelines. This document describes the current Pipeline first; [FA Pipeline](#fa-pipeline) lists what differs for Financial / M&A deals.

## Decisions behind it

| Topic | Decision |
|---|---|
| Unit | One Opportunity = one Service (business line) we are selling to one account, through one interviewed contact |
| Entry | Only an `INTERVIEWED`, active, open contact on an `ACTIVE` account can start one |
| Stages | `QUALIFIED` 20% → `PROPOSAL` 50% → `NEGOTIATION` 75% → `WON` 100% / `LOST` 0% |
| Chance | Stage default, or a per-deal override (`probability`, 0–100) for open stages. Won is always 100, Lost 0 |
| Money | One value per deal: `estimatedValue` while open, `finalValue` when Won |
| Currency | USD only, project-wide. No currency field and no exchange rate |
| Contacts | One main contact per deal |
| Stale | Open and in the same stage for more than 30 days |

## New tables

### `opportunity`

| Column | Type | Notes |
|---|---|---|
| id | uuid PK | |
| name | varchar(200) | Defaults to "Account – Service" |
| account_id | uuid FK → account | Taken from the contact |
| contact_id | uuid FK → contact | Must be `INTERVIEWED` at creation |
| business_line_id | uuid FK → business line | The Service being sold. Chosen per deal; may differ from the account's |
| owner_id | uuid FK → user | Defaults to the contact's owner |
| stage | varchar(20) | `QUALIFIED`, `PROPOSAL`, `NEGOTIATION`, `WON`, `LOST` |
| probability | smallint null | Override 0–100; null = stage default |
| estimated_value | numeric(18,2) | USD, > 0 |
| final_value | numeric(18,2) null | USD. Required when `WON` |
| expected_close_date | date | |
| proposal_date | date null | Set when the deal first reaches `PROPOSAL` |
| closed_date | date null | Signed date (Won) or lost date |
| lost_reason | varchar(20) null | `PRICE`, `TIMING`, `COMPETITOR`, `NO_BUDGET`, `NO_DECISION`, `OTHER` |
| stage_changed_date | date | For days-in-stage and stale |
| note | varchar(2000) null | |
| created_by, created_date, updated_by, updated_date | | Same audit fields as ACCOUNT/CONTACT |

Industry (`service`) and deal side are read from the account (not stored twice).

### `opportunity_stage_history`

`id`, `opportunity_id` FK, `from_stage` (null on create), `to_stage`, `changed_by` FK → user, `changed_date` (timestamp), `note` null.

## Permissions

| Action | Super Admin | Admin | Member |
|---|---|---|---|
| `pipeline.view` | ✓ | ✓ | ✓ |
| `opportunity.manage` (create, edit, change stage) | all deals | own + team's deals | own deals |
| Reopen a Won/Lost deal | ✓ | ✓ | – |

Everyone with `pipeline.view` sees every deal; deals they can't manage are view-only (same rule as Follow-ups).

## Opportunity object

```json
{
  "id": "opp-001",
  "name": "Siam Care – Strategy & Growth",
  "accountId": "acc-001", "accountName": "Siam Care",
  "contactId": "cnt-001", "contactName": "Dr. Somchai P.",
  "businessLineId": "bl-strategy", "businessLineName": "Strategy & Growth",
  "serviceId": "srv-healthcare", "serviceName": "Healthcare & Life Sciences",
  "ownerId": "usr-ploy", "ownerName": "Ploy S.", "ownerManagerId": null,
  "dealSide": "BUY_SIDE",
  "stage": "PROPOSAL",
  "probability": null,
  "effectiveProbability": 50,
  "estimatedValue": 105000,
  "finalValue": null,
  "value": 105000,
  "weightedValue": 52500,
  "expectedCloseDate": "2026-12-15",
  "proposalDate": "2026-10-20",
  "closedDate": null,
  "lostReason": null,
  "stageChangedDate": "2026-10-20",
  "daysInStage": 11,
  "isStale": false,
  "nextFollowUpDate": "2026-11-04",
  "note": "Board review mid-December.",
  "createdBy": "usr-ploy", "createdByName": "Ploy S.", "createdDate": "2026-10-02",
  "updatedBy": "usr-ploy", "updatedByName": "Ploy S.", "updatedDate": "2026-10-20"
}
```

`effectiveProbability`, `value`, `weightedValue`, `daysInStage`, `isStale` and `nextFollowUpDate` (earliest open follow-up of the contact) are computed by the server.
All money is USD. `value` is `finalValue` for Won deals, else `estimatedValue`; `weightedValue` = `value` × `effectiveProbability` / 100.

## Endpoints

### `GET /api/opportunities`
Paged list (Spring page). Query: `q` (deal, account, contact), `stage`, `ownerId` (`me` or id), `businessLineId` (the deal's Service), `serviceId` (the account's Industry), `accountId`, `contactId`, `closedWithinDays` (Won/Lost closed in the last N days; open deals always included), `page`, `size`, `sort` (`expectedCloseDate`, `estimatedValue`, `name`, `stageChangedDate`, `updatedDate`, `value`).

### `GET /api/opportunities/board`
Same filters (no paging). Returns every stage, open deals plus Won/Lost closed within `closedWithinDays` (default 90):
```json
{ "columns": [ { "stage": "QUALIFIED", "count": 4, "value": 156000, "weightedValue": 31200, "items": [ /* Opportunity, max 50, by expectedCloseDate */ ] } ] }
```

### `GET /api/opportunities/summary`
Same filters. Won/Lost figures cover deals closed within `closedWithinDays` (default 90).
```json
{
  "openCount": 7, "pipelineValue": 798000, "weightedValue": 485550,
  "wonCount": 2, "lostCount": 1, "winRate": 66.7,
  "wonValue": 170000, "averageDeal": 85000, "averageCycleDays": 62,
  "staleCount": 2, "closedWithinDays": 90
}
```
`winRate` is null when nothing was won or lost in the period.

### `GET /api/opportunities/{id}`
One Opportunity. 404 if missing.

### `POST /api/opportunities`
```json
{ "contactId": "cnt-001", "businessLineId": "bl-strategy", "name": null,
  "estimatedValue": 105000, "expectedCloseDate": "2026-12-15", "probability": null,
  "ownerId": null, "note": null, "allowDuplicate": false }
```
- 201 with the Opportunity. Starts at `QUALIFIED`, writes a history row, sets the account's stage to `INTERVIEWED`.
- 400 field errors: `contactId`, `businessLineId`, `estimatedValue` (> 0), `expectedCloseDate` (valid date), `probability` (0–100), `name` (≤ 200), `note` (≤ 2000).
- 422: contact not interviewed / closed / inactive, or account inactive.
- 409 `{ field: "businessLineId" }`: an open deal already exists for this account and Service (send `allowDuplicate: true` to create anyway).
- 403: no `opportunity.manage` for the contact's owner. Only Admin/Super Admin may set `ownerId` to someone else.

### `PATCH /api/opportunities/{id}`
Any of `name`, `businessLineId`, `estimatedValue`, `expectedCloseDate`, `probability`, `ownerId`, `note`. Not the stage. Won/Lost deals: only `note`. Same validation as create.

### `POST /api/opportunities/{id}/stage`
```json
{ "stage": "WON", "finalValue": 98000, "closedDate": "2026-10-30", "lostReason": null, "note": "Signed engagement letter" }
```
- Any open stage → any stage. Moving to `PROPOSAL` sets `proposalDate` if empty.
- `WON` needs `finalValue` > 0 and `closedDate` ≤ today.
- `LOST` needs `lostReason`; `closedDate` defaults to today.
- `WON`/`LOST` → an open stage (reopen): Admin/Super Admin only; clears `finalValue`, `closedDate`, `lostReason`.
- Same stage → 422. Writes a history row, sets `stageChangedDate` to today.

### `GET /api/opportunities/{id}/history`
`[{ "fromStage": null, "toStage": "QUALIFIED", "changedByName": "Ploy S.", "changedDate": "2026-10-02T09:12:00", "note": null }]`, newest first.

## FA Pipeline

Financial / M&A deals live in their own pipeline at `/fa-pipeline`. SAGASIA acts as a broker there, so income is a share of the project fee. It uses the same `opportunity` table, endpoints, permissions and stage history; each deal is in exactly one pipeline.

### Added columns

| Table | Column | Type | Notes |
|---|---|---|---|
| `opportunity` | pipeline | varchar(10) | `GENERAL` (default) or `FA`. Set on create; never changes |
| `opportunity` | project_value | numeric(18,2) null | USD, > 0. For information; never counted as income |
| `opportunity` | project_fee | numeric(18,2) null | USD, > 0 |
| `opportunity` | commission_percent | numeric(5,2) null | SAGASIA's share of the fee, above 0 and up to 100 |
| `business_line` | uses_fa_pipeline | boolean | True for Financial / M&A only. Also returned as `usesFaPipeline` by `GET /api/business-lines/options` |

`expected_close_date` becomes nullable: required for `GENERAL`, optional for `FA`.

### Stages

| Stage | `OUTREACH` | `CALL_SETUP` | `MEETING` | `NEGOTIATION` | `WON` | `LOST` |
|---|---|---|---|---|---|---|
| Default chance | 5% | 10% | 25% | 60% | 100% | 0% |

These percentages are placeholders until the team replaces them from experience. `NEGOTIATION` is 60% here and 75% in the current Pipeline, so the default depends on the deal's pipeline. A deal can only move to stages of its own pipeline (400 on `stage`).

### Calculation

```
commission      = project_fee × commission_percent / 100   (null until both are set)
estimated_value = commission, or 0 until the deal is priced  (computed; not accepted from clients)
final_value     = commission when Won
value, weightedValue, win rate, stale deals: same formulas as the current Pipeline
```

Storing the commission in `estimated_value` means the existing totals work unchanged.

Example: fee $100,000 × 20% = $20,000 commission; at Negotiation (60%) the weighted value is $12,000. Project value is never added to any total except `openProjectValue`.

### API differences

- `GET /api/opportunities`, `/board`, `/summary`: new query param `pipeline` (`GENERAL` default, or `FA`). Results only include that pipeline, and `/board` returns its stages. `businessLineId` filters on the deal's Service; `serviceId` on the account's Industry.
- `GET /summary`: adds `unpricedCount` (open FA deals missing a fee or share) and `openProjectValue`. Both are added for `GENERAL` too, as 0.
- Opportunity object: adds `pipeline`, `projectValue`, `projectFee`, `commissionPercent`. `expectedCloseDate` may be null.

`POST /api/opportunities`
```json
{ "pipeline": "FA", "contactId": "cnt-014", "stage": "OUTREACH", "name": null,
  "projectValue": null, "projectFee": null, "commissionPercent": null,
  "expectedCloseDate": null, "probability": null, "ownerId": null, "note": null, "allowDuplicate": false }
```
- Only `contactId` is required. `businessLineId` is set by the server to the `uses_fa_pipeline` service.
- `stage`: an open FA stage to start in; anything else means `OUTREACH`.
- The contact must be active and open but need **not** be `INTERVIEWED`. The account's stage is not changed.
- `name` defaults to "Account – Service".
- 409 `{ field: "contactId" }` when the account already has an open FA deal (`allowDuplicate: true` to create anyway).
- A `GENERAL` deal can't use the `uses_fa_pipeline` service (400 on `businessLineId`).

`PATCH /api/opportunities/{id}`: any of `name`, `projectValue`, `projectFee`, `commissionPercent`, `expectedCloseDate`, `probability`, `ownerId`, `note`. Recomputes `estimated_value`. Won and Lost deals: only `note`.

`POST /api/opportunities/{id}/stage`
```json
{ "stage": "WON", "projectFee": 120000, "commissionPercent": 15, "closedDate": "2026-11-06", "note": null }
```
- `WON` needs `projectFee`, `commissionPercent` and `closedDate` ≤ today, and sets `finalValue`. `finalValue` in the request is ignored for FA.
- Reopen (Admin/Super Admin): clears `finalValue`, `closedDate` and `lostReason`, and keeps the fee and share.

### Contact list for Add deal

`GET /api/contacts/options` adds `companyStatus` (`ACTIVE` or `INACTIVE`). The Add deal forms leave out contacts on inactive accounts, because saving a deal for one fails with 422. Without this field they would be listed and then fail.

### Reaching Meeting

When a deal reaches `MEETING` and its contact isn't `INTERVIEWED`, the page offers to mark the contact using the existing contact update. The API doesn't change the contact by itself.
