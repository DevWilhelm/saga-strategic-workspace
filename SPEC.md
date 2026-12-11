# SAGASIA CRM — Specification

Status: **Approved** by Wilhelm on 8 Dec 2026, with all proposed answers in section 2 accepted. Branch: `feature/leave`.
**Change 1 (two-step approval, section 9) approved** by Wilhelm on 10 Dec 2026 and built. Where it differs from sections 2–8, section 9 wins.
**Change 2 (leave-only users, section 10) approved** by Wilhelm on 10 Dec 2026 and built.
**Change 3 (Documents module, section 11) approved** by Wilhelm on 10 Dec 2026 and built.
**Change 4 (Work Plan module, section 12) approved** by Wilhelm on 10 Dec 2026 and built.
**Change 5 (pipeline win rate over all time, section 13) approved** by Wilhelm on 11 Dec 2026 and built.

This file holds specs for new features. Older feature notes live in `docs/` (for example `docs/pipeline-api-contract.md`).

---

# Leave Requests

Team members apply for leave in the CRM. Their manager approves or rejects it, and everyone can see their remaining balance. It replaces the current form and email process for **Personal**, **Annual** and **Sick** leave.

## 1. The policy, as given

| Type | Days per year | Who | Notice and approval |
|---|---|---|---|
| **Personal Leave** | 3 | Everyone, **including interns** | Apply in advance; approval needed **before** taking it |
| **Annual Leave** | 6 | Team members who have completed **6 months of employment, excluding the probation period** | Apply in advance; approval needed **before** taking it |
| **Sick Leave** | No limit stated | Everyone | No advance notice or approval; **still submit the form** |

## 2. Open questions (please answer before implementation)

Each question has a **proposed answer** in bold. If you agree, nothing needs changing; if not, write the right answer next to it.

| # | Question | Proposed answer |
|---|---|---|
| Q1 | What does "per year" mean? | **Calendar year, 1 January – 31 December.** Balances reset on 1 January. |
| Q2 | Can unused days carry over to next year? | **No carry-over.** Unused days are lost on 31 December. |
| Q3 | When exactly does Annual Leave start? "6 months excluding probation" can mean 6 months **after** probation ends, or 6 months **in total** with probation not counted towards anything else. | **6 months after the probation end date.** Example: start 1 Jan, probation 3 months (ends 31 Mar), Annual Leave available from 1 Oct. |
| Q4 | In the year someone becomes eligible, do they get all 6 Annual days or a share? | **All 6 days**, no pro-rating. Same for Personal Leave in someone's first year. |
| Q5 | Can interns take Annual Leave? The policy names interns only for Personal Leave. | **No.** Interns get Personal and Sick Leave only. |
| Q6 | Can interns take Sick Leave? | **Yes.** |
| Q7 | Is there a limit on Sick Leave, or a doctor's note rule? | **No limit in the system.** It counts and reports sick days. Optional attachment (e.g. medical certificate); required only if you set a rule, e.g. "more than 2 days in a row". |
| Q8 | How much is "in advance"? | **At least 3 working days** before the first day of Personal or Annual Leave. The system warns but still lets the person submit; the manager decides. |
| Q9 | Who approves? | **The person's manager** (the "Manager / Admin" already set on each user). If they have no active manager, **any Super Admin**. Nobody approves their own leave. |
| Q10 | Who approves a Super Admin's leave? | **Another Super Admin.** If there is only one Super Admin, their requests are recorded as approved automatically, and shown as such. |
| Q11 | Are half days allowed? | **Yes:** full day, morning half, or afternoon half. A half day counts as 0.5. |
| Q12 | Do weekends and public holidays count? | **No.** Only working days count: Monday–Friday, minus the public holidays an admin enters for the year. |
| Q13 | Which country's working week and holidays? | **Thailand (Asia/Bangkok time).** Admins enter the holiday list each year. |
| Q14 | What if someone needs more days than they have left? | **The request is refused** and the screen shows the balance. Unpaid or special leave is out of scope for now. |
| Q15 | Can sick leave be entered after the fact? | **Yes,** up to 30 days back. Personal and Annual Leave cannot start in the past. |
| Q16 | How is the manager told about a new request? | **In the CRM only:** a count badge on "Leave Approvals" in the menu. Email notifications are out of scope for now (the CRM sends no email today). |
| Q17 | Who can see whose leave? | Everyone sees **their own**. Managers see **their team's**. Super Admins see **everyone's**. A team calendar shows who is off, by name and type only, without the reason. |
| Q18 | Does approved leave change anything else in the CRM, e.g. follow-ups due that day? | **No.** Leave is separate from accounts, contacts and deals for now. |

## 3. Rules the system will apply

These follow from the policy plus the proposed answers above.

### 3.1 Entitlements

| Type | Days | Available to | Available from |
|---|---|---|---|
| Personal | 3 per calendar year | Employees and interns | Start date |
| Annual | 6 per calendar year | Employees only | Probation end date + 6 months |
| Sick | No limit (tracked) | Employees and interns | Start date |

- **Balance** = entitlement − approved days − pending days. Pending days are held, so two pending requests can't use the same days.
- Entitlement numbers (3 and 6) are **settings an admin can change**, not fixed in code, in case the policy changes.
- A request **must stay within one calendar year**. Leave over New Year is two requests.

### 3.2 Counting days

- Only **working days** count: Monday–Friday, minus admin-entered public holidays.
- Half day = 0.5 days; only possible on a single-day request.
- The form shows the number of working days before you submit, e.g. "3 working days (Mon 9 – Thu 12 Feb; Wed 11 Feb is a public holiday)".

### 3.3 Request status

| Type | Starts as | Can become |
|---|---|---|
| Personal, Annual | **Pending** | **Approved** or **Rejected** by the approver; **Cancelled** by the requester |
| Sick | **Recorded** (no approval) | **Cancelled** by the requester; the manager can see it |

- **Cancelling:** a requester can cancel a Pending request at any time, and an Approved one **before its first day**. Once it has started, only the approver can cancel it.
- A **rejection** must include a reason. An approval may include a comment.
- Requests **can't overlap** another Pending, Approved or Recorded request of the same person.
- Approved and Recorded requests are **never deleted**, only cancelled, so the history stays complete.

### 3.4 Validation messages

| Situation | Message |
|---|---|
| Not enough balance | "You have 1.5 Personal Leave days left this year; this request needs 2." |
| Annual Leave before eligible | "Annual Leave is available from 1 Oct 2026." |
| Intern asks for Annual Leave | "Annual Leave isn't available for interns." |
| Overlap | "You already have leave on 10 Feb 2026." |
| Short notice (warning only) | "Personal and Annual Leave should be requested at least 3 working days ahead. You can still submit; your manager will decide." |
| Starts in the past | "Personal and Annual Leave can't start in the past." |
| Only weekends or holidays chosen | "These dates have no working days." |
| Spans two years | "Please split leave over New Year into two requests." |

## 4. Screens

All under a new menu group, **Leave**.

| Screen | Who | What it does |
|---|---|---|
| **My Leave** | Everyone | Three balance cards (Personal, Annual, Sick taken). **Apply for leave** button. List of my requests with status, newest first. Cancel where allowed. |
| **Apply for leave** (dialog) | Everyone | Type, start date, end date, full / morning / afternoon (single day only), reason (required for Personal, optional otherwise), attachment (optional). Shows the working-day count and the balance after this request before submitting. |
| **Leave Approvals** | Managers, Super Admins | Pending requests of my team, oldest first, with the person's balance. Approve (optional comment) or Reject (reason required). The menu item shows a count badge. |
| **Team Calendar** | Everyone (scope as in Q17) | Month view of who is off, by type colour. No reasons shown. |
| **Leave Report** | Super Admins | Per person and year: entitlement, taken, pending, remaining, sick days. Export to Excel or CSV. |
| **Leave Settings** | Super Admins | Entitlement days per type, notice days, public holidays per year (add, edit, delete). |
| **Users** (existing) | Admins | Three new fields per user: **Employment type** (Employee / Intern), **Start date**, **Probation end date**. Required before that person can apply. |

## 5. Data (new tables, migration `V3`)

### `users`: three new columns

| Column | Type | Notes |
|---|---|---|
| employment_type | varchar(20) | `EMPLOYEE` or `INTERN`. Null until an admin fills it in. |
| start_date | date | First working day |
| probation_end_date | date | Null for no probation; must be on or after `start_date` |

### `leave_request`

| Column | Type | Notes |
|---|---|---|
| id | uuid PK | |
| user_id | uuid FK → users | The person taking leave |
| leave_type | varchar(20) | `PERSONAL`, `ANNUAL`, `SICK` |
| start_date, end_date | date | Inclusive; same calendar year |
| part_of_day | varchar(10) | `FULL`, `MORNING`, `AFTERNOON` (half only when start = end) |
| working_days | numeric(4,1) | Calculated when saved, e.g. 2.5 |
| reason | text | Required for Personal |
| status | varchar(20) | `PENDING`, `APPROVED`, `REJECTED`, `CANCELLED`, `RECORDED` |
| approver_id | uuid FK → users | Who decided; null while pending |
| decided_at | timestamptz | |
| decision_note | text | Approval comment or rejection reason |
| attachment_file_id | uuid FK → files | Optional; uses the existing file storage |
| created_at, updated_at, created_by, updated_by | | As on other tables |

Indexes on `(user_id, start_date)` and `(status)`.

### `leave_setting`

One row per setting: `personal_days` (3), `annual_days` (6), `annual_wait_months_after_probation` (6), `notice_working_days` (3), `sick_backdate_days` (30).

### `public_holiday`

| Column | Type | Notes |
|---|---|---|
| id | uuid PK | |
| holiday_date | date | Unique |
| name | varchar(120) | e.g. "Songkran" |

Balances are **calculated** from `leave_request`, not stored, so they can never drift out of step.

## 6. API (all under `/api`, signed in)

| Method and path | Who | Purpose |
|---|---|---|
| `GET /leave/balances?year=` | Self (managers: `?userId=` for their team) | Entitlement, taken, pending, remaining per type, and the Annual Leave eligibility date |
| `GET /leave/requests?scope=mine\|team\|all&status=&year=` | Per Q17 | List requests |
| `POST /leave/requests/preview` | Self | Working days and balance after, without saving. Used by the form. |
| `POST /leave/requests` | Self | Apply or record sick leave |
| `POST /leave/requests/{id}/approve` | Approver | Optional `note` |
| `POST /leave/requests/{id}/reject` | Approver | Required `note` |
| `POST /leave/requests/{id}/cancel` | Requester or approver, per 3.3 | |
| `GET /leave/calendar?from=&to=` | Per Q17 | Who is off, without reasons |
| `GET /leave/report?year=&format=xlsx\|csv` | Super Admin | Report and export |
| `GET/PUT /leave/settings` | Super Admin | Entitlements and notice |
| `GET/POST/PUT/DELETE /leave/holidays` | Super Admin (read: everyone) | Public holidays |

Errors use the existing format (`status`, `message`, `errors[]` per field), so the screens show the messages in 3.4.

**New permissions:** `leave.apply` (everyone), `leave.approve` (Admin, Super Admin), `leave.viewAll`, `leave.report` and `leave.settings` (Super Admin).

## 7. Out of scope for this version

- Email or chat notifications (Q16)
- Other leave types: maternity, ordination, military, unpaid, compensatory
- Carry-over and pro-rating (Q2, Q4)
- Payroll or HR system links
- Linking leave to CRM work, e.g. reassigning follow-ups (Q18)

## 7a. Implementation notes (decided while building, 8 Dec 2026)

- ~~**Super Admins can decide on anyone's request**~~ Replaced by section 9: only the two approvers decide.
- **"Team" on the Team Calendar (Q17):**

  | Who | Sees |
  |---|---|
  | Super Admins | Everyone |
  | Admins | Themselves and the people they manage |
  | Members | Themselves, their manager, and teammates with the same manager |

- **Annual Leave date (Q3):** the 6 months count from the day after probation ends. With no probation, they count from the start date.
- **Today's date** for all rules is Bangkok time (`app.leave.time-zone`, default `Asia/Bangkok`), even though the server runs on UTC.
- **Settings** are stored in the database (`leave_settings`, defaults inserted by `V3`). Changing a number changes everyone's balance straight away.
- **Where it lives:**

  | Part | Location |
  |---|---|
  | Database | `V3__leave_requests.sql` |
  | Backend logic | `LeaveServiceImpl`, `LeaveController` |
  | Backend tests | `LeaveControllerIntegrationTests` (21 tests) |
  | Frontend | `frontend/src/features/leave/` (pages, dialogs, hooks, tests) |
  | API client | `frontend/src/api/leaveApi.ts` |
  | Mock API | `frontend/src/mocks/handlers/leave.ts` |

## 8. Done when

1. All screens in section 4 work against the real backend, with matching MSW mocks for local development.
2. Every rule in section 3 has a backend test, including the edge cases:
   - Annual Leave one day before and on the eligibility date;
   - a half day;
   - a request spanning a public holiday;
   - an overlap;
   - balance exhausted;
   - New Year;
   - a manager trying to approve their own request.
3. Frontend tests cover the apply form, the approvals list and cancelling.
4. Migration `V3` runs on a copy of the production database without errors; existing users get the three new fields empty.
5. CI is green, and the feature is checked locally (dev and production-mode rehearsal) before the pull request into `main`.
6. A "Leave" section (about 15 checks) is added to the client testing checklist.

---

## 9. Change 1: two-step approval (requested and approved 10 Dec 2026)

**Request:** Every leave type except Sick Leave needs **two approvals**:

1. **First approver:** kanchanin.s@sagasiaconsulting.com
2. **Final approver:** shin@sagasiaconsulting.com

Once the final approver has approved, the person who applied **can't cancel or recall** the request.

### 9.1 How a request moves

```
Personal / Annual:
  Apply ──▶ Waiting for first approval ──(Kanchanin approves)──▶ Waiting for final approval ──(Shin approves)──▶ Approved (locked for the applicant)
                 │                                                    │
                 ├─ Kanchanin rejects ──▶ Rejected                    ├─ Shin rejects ──▶ Rejected
                 └─ applicant cancels ──▶ Cancelled                   └─ applicant cancels ──▶ Cancelled

Sick: Record ──▶ Recorded (no approval, unchanged)
```

| Status (on screen) | Stored as | Holds the days? | Applicant can cancel? |
|---|---|---|---|
| Waiting for first approval | `PENDING` | Yes | Yes |
| Waiting for final approval | `PENDING_FINAL` (new) | Yes | Yes |
| Approved | `APPROVED` | Yes | **No**, never (even before the first day) |
| Rejected | `REJECTED` | No | — |
| Cancelled | `CANCELLED` | No | — |
| Recorded (Sick) | `RECORDED` | Yes | Yes (unchanged) |

### 9.2 Questions (proposed answers in bold)

| # | Question | Proposed answer |
|---|---|---|
| C1 | Are the two approvers fixed in the code, or a setting? | **A setting.** Leave Settings gets "First approver" and "Final approver" fields, where a Super Admin picks from active users. Both are set to Kanchanin and Shin by email when this is installed. If someone leaves or is away, a Super Admin changes the setting; no code change is needed. |
| C2 | Do managers (Admins) still approve their team's leave? | **No.** The two approvers replace manager approval for everyone. Managers can still **see** their team's leave and calendar. |
| C3 | Can Super Admins still approve anyone's leave? | **No**, unless they are one of the two approvers. A Super Admin covers for an absent approver by changing the setting (C1). |
| C4 | Who approves **Kanchanin's own** leave? | **It skips the first step** and goes straight to Shin for final approval. |
| C5 | Who approves **Shin's own** leave? | **Kanchanin's approval is final** (one step), since nobody is above Shin in this flow. |
| C6 | What if Kanchanin and Shin are set to the same person? | **Not allowed.** Settings refuses it: "The first and final approver must be different people." |
| C7 | Can either approver reject? | **Yes**, at their own step, with a reason (unchanged). A rejection ends the request; the applicant applies again if needed. |
| C8 | Can the applicant cancel after the first approval? | **Yes**, until final approval. |
| C9 | After final approval, can **anyone** cancel? | **Only the final approver (Shin)**, for example if plans change. The applicant asks Shin. The days then go back to the balance. |
| C10 | What happens if the approver setting is empty, or the email has no CRM account? | **Personal/Annual requests are refused** with "Leave approvers aren't set up yet. Ask a Super Admin." Sick Leave still works. |
| C11 | Who sees what on Leave Approvals? | **Kanchanin** sees requests waiting for first approval. **Shin** sees requests waiting for final approval, plus his first-approval note. Each gets the menu badge for their own step only. |
| C12 | Who can see a request's details? | Unchanged: the applicant, their manager and Super Admins. **Both approvers also see every request** that has reached them (needed to decide). |
| C13 | Does the Team Calendar show "waiting for final approval"? | **Yes, as faded** (same as waiting for first approval). Only Approved and Recorded leave are solid. |
| C14 | Is the applicant told at each step? | **In the CRM only** (unchanged, Q16). My Leave shows the status, who approved each step, and their comments. |

### 9.3 What changes

| Area | Change |
|---|---|
| Database (`V4` migration) | New status `PENDING_FINAL`. Three new columns on `leave_requests`: `first_approver_id`, `first_decided_at`, `first_decision_note`. The existing approver columns hold the final decision. Two new settings: `FIRST_APPROVER_USER_ID`, `FINAL_APPROVER_USER_ID`, set from the two emails if those accounts exist. (A new `V4` rather than editing `V3`, so a local database that already ran `V3` still starts.) |
| Rules | Who can decide and who can cancel follow 9.1 and C2–C9. Balance and the other rules are unchanged; both waiting statuses hold days. |
| API | Approve and reject work out the step from the status, so the endpoints stay the same. `GET/PUT /leave/settings` gain `firstApproverId` and `finalApproverId`. Responses gain `firstApproverName`, `firstDecidedAt` and `firstDecisionNote`. |
| Screens | **My Leave:** the two waiting statuses, both approvers' names and comments, and no Cancel button once Approved. **Leave Approvals:** shows for the two approvers only, each seeing their own step. **Leave Settings:** two approver pickers. **Menu:** "Leave Approvals" appears for the two approvers rather than for all Admins. |
| Tests | Replace the manager-approval tests with: the two steps in order; skipping for Kanchanin's own leave (C4); one step for Shin's (C5); an approver at the wrong step refused; cancel allowed before final but refused after; Shin can cancel after final (C9); missing approver setting (C10); same person refused (C6). |
| Checklist | Section 12 of the Excel checklist updated for the two steps. |

### 9.4 Implementation notes (10 Dec 2026)

- **Where the approvers are stored:** in a small table, `leave_approvers` (one row per step), not in `leave_settings`, because that table holds numbers only.
- **Defaults:** with no row for a step, the approver is the active account with the default email:
  - `app.leave.first-approver-email` (env `LEAVE_FIRST_APPROVER_EMAIL`, default `kanchanin.s@sagasiaconsulting.com`);
  - `app.leave.final-approver-email` (env `LEAVE_FINAL_APPROVER_EMAIL`, default `shin@sagasiaconsulting.com`).

  So the approvers start working as soon as those two accounts exist; nothing needs seeding. Picking "Not set" on Leave Settings returns a step to its default.
- **Database:** `V4__leave_two_step_approval.sql` replaces the status check (`leave_requests_status_check`), adds the three `first_*` columns and the `leave_approvers` table. A PostgreSQL test saves a request in every status to prove the new check.
- **Mock mode:** Ploy (`usr-ploy`) approves first and Alex (`usr-super`) gives final approval, until changed on Leave Settings.
- **Tests:** 24 backend leave tests (two steps in order, wrong-step refusals, C4, C5, C9, C10, C6) and 5 frontend leave tests.

---

## 10. Change 2: leave-only users (requested and approved 10 Dec 2026)

**Request:** Some people use the system only for leave. **CRM users** can use both the CRM and Leave. **Leave-only users** can use **Leave only**.

### 10.1 What each kind of user can open

| Area | CRM user | Leave-only user |
|---|---|---|
| Leave: My Leave, Team Calendar | ✅ | ✅ |
| Leave Approvals | ✅ if they are an approver | ✅ if they are an approver |
| My Profile & Password | ✅ | ✅ |
| Dashboard, Accounts, Contacts, Pipeline, FA Pipeline, Follow-ups, Files & Assets | ✅ (by role, as today) | ❌ hidden, and refused by the server |
| Settings: Categories, Sub-categories, Services, Industries | ✅ (by role, as today) | ❌ |
| Users | ✅ Admins and Super Admins | ❌ |
| Leave Report, Leave Settings | ✅ Super Admins | ❌ |

### 10.2 Questions (proposed answers in bold)

| # | Question | Proposed answer |
|---|---|---|
| D1 | How is someone marked leave-only? | **A new "Access" choice on each user: "CRM and Leave" or "Leave only".** Admins and Super Admins set it on the Users page. |
| D2 | Default for existing and new users? | **Existing users keep "CRM and Leave"** (nothing changes for them). **New users default to "CRM and Leave"**; the admin switches to "Leave only" when needed. |
| D3 | Can a leave-only user be an Admin or Super Admin? | **No. Leave-only users are always Members.** Admin and Super Admin powers (Users, Settings, Report) are CRM administration. Choosing "Leave only" sets the role to Member; making someone an Admin sets "CRM and Leave". |
| D4 | Can a leave-only user be a leave approver (e.g. Kanchanin or Shin)? | **Yes.** The approver pickers on Leave Settings list every active user, including leave-only ones. Being an approver opens Leave Approvals and nothing else. |
| D5 | Only hidden, or blocked? | **Both.** The menu hides CRM items, typing a CRM address shows "Not available" and sends them to My Leave, and **the server refuses every CRM request** (403). Hiding alone isn't security. |
| D6 | Where does a leave-only user land after signing in? | **My Leave** (CRM users still land on the Dashboard). |
| D7 | Leave attachments (e.g. a medical certificate) use the Files storage. Can leave-only users attach files? | **Yes, only through the leave form.** They can upload an attachment and open their own uploads; they can't see the Files & Assets page or anyone else's files. |
| D8 | Do leave-only users appear in CRM dropdowns (account owner, contact owner, deal owner, dashboard owner filter)? | **No.** They can't own CRM records, so they're left out of those lists. They still appear on the Users page, Team Calendar, Leave Report and approver pickers. |
| D9 | What happens to someone switched from CRM to Leave only who still owns accounts, contacts or deals? | **The change is refused** until their records are reassigned: "Ploy still owns 12 accounts, 30 contacts and 2 deals. Reassign them first." |
| D10 | When does a change take effect? | **On their next action.** The server checks access on every request, so there's no need to sign out. |
| D11 | Who appears in the Team Calendar and the managers' team lists? | **Unchanged.** A leave-only Member can still have a manager (an Admin), and shows on that team's calendar. |

### 10.3 What changes

| Area | Change |
|---|---|
| Database (`V5` migration) | `users.crm_access` boolean, not null, default `true`, so every existing user keeps access. |
| Server | One check in front of all CRM endpoints refuses leave-only users with 403: "Your account has Leave access only." Open to them: `/api/auth`, `/api/me` (profile, password, photo), `/api/leave/*`, and file upload plus their own files (D7). Users create/update enforce D3 and D9. CRM owner lists leave out leave-only users (D8). |
| Screens | **Users form:** an "Access" choice. **Users list:** an "Access" column and filter. **Menu:** CRM items hidden for leave-only users. **Routes:** CRM pages redirect to My Leave. **Sign-in:** leave-only users land on My Leave. |
| Mocks | One mock user made leave-only so mock mode shows it. |
| Tests | Backend: a leave-only user gets 403 from each CRM area; leave, profile and attachment upload still work; D3 and D9 refusals; owner lists without them. Frontend: menu and redirect for a leave-only user; the Access choice on the Users form. |
| Checklist | A few checks added for leave-only users. |

### 10.4 Implementation notes (10 Dec 2026)

- **Server check:** `CrmAccessFilter` runs on every request after sign-in and refuses CRM requests from leave-only users with 403 "Your account has Leave access only."
  - Allowed: `/api/auth/*`, `/api/me*`, `/api/leave/*`, `POST /api/files/upload`, and `GET /api/files/{id}/download|view`.
  - `FileController` then checks that a leave-only user opens only files they uploaded.
- **Database:** `V5__leave_only_users.sql` adds `users.crm_access` (default `true`). A user created without the builder also gets `true` before saving.
- **CRM owner lists:** these leave out leave-only users:
  - the account lookups' owners;
  - the dashboard owner filter and the "Accounts per Owner" widget;
  - the account and contact import name lookups;
  - `/api/users/options`.

  The approver pickers ask for them with `?includeLeaveOnly=true`.
- **Users list:** `?crmAccess=true|false` filter, an Access column, and an Access filter.
- **Home page:** `/` sends leave-only users to My Leave and everyone else to the Dashboard. Sign-in goes to `/`, so leave-only users don't see the "not available" notice when they sign in, only when they open a CRM address.
- **Mock mode:** a new leave-only user, **Pim Wongsa** (`usr-5`, `pim.w`), who owns no CRM records.
- **Tests:**
  - backend: `LeaveOnlyAccessIntegrationTests` (8 tests);
  - frontend: `leaveOnlyAccess.test.tsx` (menu and redirect).
- **Checklist:** Excel checks 12.16–12.18.

---

# Documents

## 11. Documents module (requested 10 Dec 2026). Approved 10 Dec 2026, built.

**Request:** A place where **everyone**, CRM and leave-only users alike, can upload work files that aren't tied to a CRM account or contact: internal documentation, project documents, each person's work files. Anyone can **find and search** them.

It's separate from the CRM's **Files & Assets** page, which stays CRM-only and keeps its account and contact links.

### 11.1 What people can do

| Action | Who |
|---|---|
| Browse, search, preview and download shared documents | Everyone signed in (CRM and leave-only users) |
| Upload a document | Everyone |
| Edit details (title, project, tags, description, who can see it) or replace the file | The person who uploaded it, and Super Admins |
| Delete a document | The person who uploaded it, and Super Admins |

### 11.2 Questions (proposed answers in bold)

| # | Question | Proposed answer |
|---|---|---|
| E1 | What is it called, and where is it? | **"Documents"**, its own item in the menu for everyone, under the Leave group. It doesn't use the CRM's Files & Assets page. |
| E2 | Does everyone see every document? | **Yes by default.** Each document has **"Who can see it": Everyone (default) or Only me**. "Only me" suits personal work files. Super Admins can see "Only me" documents too (for when someone leaves the company). |
| E3 | How are documents organised: folders, or labels? | **Labels, not folders:** a **Project** (pick an existing one or type a new one, e.g. "Bangkok Medical due diligence" or "Internal policies") and optional **Tags** (e.g. "template", "policy", "proposal"). It's easier to search than a folder tree, and a file never sits in the "wrong" folder. |
| E4 | What does search look at? | **Title, file name, description, project, tags and uploader's name.** It does **not** read the text inside PDFs or Word files in this version; that needs text extraction and can come later (see 11.5). |
| E5 | Which file types, and how big? | **PDF, Word, Excel, PowerPoint, images, text/CSV and ZIP, up to 50 MB each** (the server's current limit). Other types are refused with a clear message. |
| E6 | What happens when a document is updated? | **"Replace file"** uploads a new file in the same place. The title, project, tags and link stay, and it's marked "Updated". **Old versions aren't kept** in this version (see 11.5). |
| E7 | Can people preview without downloading? | **Yes for PDF and images**: they open in the browser. Other types download. |
| E8 | How do people find recent or their own documents? | **Filters:** Project, Tag, File type, Uploaded by, "My documents". **Sort:** newest first (default), title, or size. |
| E9 | Where are the files stored? | **The same storage as CRM files** (the droplet's disk today, or Spaces/S3 if switched on), in a separate `documents/` area. The droplet has 80 GB, and its weekly backups include the files. |
| E10 | Is there a size limit per person or in total? | **No per-person limit.** **Super Admins see the total space used** at the top of the Documents page, so they notice before the disk fills. |
| E11 | What happens to someone's documents when they leave the company? | **Documents stay** and keep the uploader's name. A Super Admin can edit, re-share or delete them. |
| E12 | Is downloading tracked? | **No**, not in this version. |

### 11.3 Screens

| Screen | What it does |
|---|---|
| **Documents** (list) | Search box, and filters as in E8. Each document shows a file-type icon, title, project, tags, uploader, date, size and "Only me" if private. Buttons: View (PDF/images), Download, and the ⋯ menu (Edit, Replace file, Delete) for the uploader and Super Admins. |
| **Upload** (dialog) | Drag and drop or choose a file. The title starts as the file name. Project (choose or type new), tags, description, and Who can see it. |
| **Edit details** (dialog) | Same fields as upload, without the file. |

### 11.4 Data and API

- **Database (`V6`):** a new table, `documents`:
  - `id`, `title` (≤ 200), `description` (text), `project` (≤ 120), `tags` (text, comma-separated);
  - `visibility` (`EVERYONE`/`ONLY_ME`), `file_name`, `content_type`, `file_size`, `storage_path`;
  - `uploaded_by` (FK users), `created_at`, `updated_at`, `file_updated_at`.

  Indexes on `project`, `uploaded_by` and `created_at`.
- **API:**

  | Method and path | Purpose |
  |---|---|
  | `GET /api/documents?q=&project=&tag=&type=&uploadedBy=&mine=&page=&size=&sort=` | Search (paginated) |
  | `POST /api/documents` | Upload (multipart: file plus details) |
  | `PATCH /api/documents/{id}` | Edit details |
  | `PUT /api/documents/{id}/file` | Replace the file |
  | `DELETE /api/documents/{id}` | Delete |
  | `GET /api/documents/{id}/download`, `/view` | Download or preview |
  | `GET /api/documents/projects`, `/tags` | Lists for the filters and pickers |

- **Access:** open to leave-only users. `CrmAccessFilter` allows `/api/documents/**`. Visibility and edit rights are checked on the server.

### 11.5 Out of scope for this version

- Searching the text inside files: needs text extraction such as Apache Tika, plus a full-text index.
- Version history.
- Folders.
- Sharing with specific people only.
- Download tracking.
- Email notifications.

### 11.6 Done when

- Upload, search, filter, preview, download, edit, replace and delete all work, for a CRM user and a leave-only user.
- "Only me" documents are hidden from others: not listed, and refused if opened by direct link.
- Backend tests cover search, every filter, visibility, edit/delete rights, file type and size refusals, and leave-only access.
- Frontend tests cover upload and search.
- The migration passes on PostgreSQL.
- The Excel checklist gains a Documents section.

### 11.7 Implementation notes (10 Dec 2026)

- **Database:** `V6__documents.sql` matches 11.4, plus a `file_type` column (`PDF`, `WORD`, `EXCEL`, `POWERPOINT`, `IMAGE`, `TEXT`, `ZIP`) for the type filter. CSV counts as `EXCEL`.
- **Storage:** files are stored as `documents/<random id>.<ext>` in the same storage as the CRM files. On the droplet that is the uploads folder, covered by the weekly backups. `LocalStorageServiceImpl` now creates sub-folders and refuses any path that would leave the uploads folder.
- **Search:** one `q` box matches title, file name, description, project, tags and the uploader's name (not case-sensitive). A tag filter matches whole tags only, so "finance" doesn't match "finance-team". Sort: newest (default), oldest, title, size.
- **Rights:** "Only me" documents of other people return 404 "Document not found.", so they don't show they exist. Edit, replace and delete by someone else return 403. `GET /api/documents/storage` (documents and total bytes) is for Super Admins only.
- **Opening files:** `/view` sends PDF and images inline; every other type downloads (`application/octet-stream`, `nosniff`), so an uploaded file can never run as a page.
- **Replacing a file** keeps the title, project, tags and link, and deletes the old stored file.
- **Size limit:** the app-wide 50 MB upload limit (Spring and Nginx). The upload dialog checks it before sending. MockMvc doesn't apply that limit, so the size refusal is not in the backend tests.
- **Screens:** a "Documents" menu group for everyone, below Leave, at `/documents`, outside the CRM-only routes.
  - Search box, filters (project, tag, file type, my documents), sort.
  - Click a project, tag or uploader in the list to filter by it.
  - Upload and edit dialog; Super Admins see the documents count and space used under the title.
- **Mocks:** `mocks/handlers/documents.ts` with five sample documents (one "Only me", Danai's).
- **Tests:**
  - backend: `DocumentControllerIntegrationTests` (8 tests);
  - `MigrationTests` expects V6;
  - frontend: `documents.test.tsx` (7 tests).
- **Checklist:** Excel section 13 (Documents).

---

# Work Plan

## 12. Work Plan module (requested 10 Dec 2026). Approved 10 Dec 2026, built.

**Request:** Move the daily-call tracker ("Daily Calls - Rainmaker - Discussion Notes.xlsx") into the system, so the team plans and follows work progress there instead of in a shared Excel file.

**What the Excel file does today** (read on 10 Dec 2026):
- One sheet per month (July to December 2026), about 20 people as rows and about 22 working days as columns.
- Each person writes two free-text cells per working day: **"Completed Tasks"** and **"Current and Upcoming Tasks"**. That's about 800 cells a month, averaging 2–3 short lines each.
- Lines usually start with a project or client name ("AB:", "CATL:" and so on, about 10 in use) and often say who assigned or reviews the work ("assigned by …", "to review …", "deadline 2pm").
- About 120 cells only say "Leave", "Sick leave" or "Holiday". The Leave module already knows this.
- Problems with the file: hard to find what happened on one project, nothing shows overdue work, the sheet grows sideways all month, and a new sheet has to be set up every month.

**The idea:** keep the daily rhythm people know (Done / Next for each working day), and add the two things Excel can't do well: **projects** (to see all work on one client) and **tasks** with an owner, due date and status.

### 12.1 What people can do

| Action | Who |
|---|---|
| Write their own daily update (Done, Today & next, Blockers) | Everyone signed in (CRM and leave-only users) |
| See everyone's updates (Daily Call screen, week grid, search) | Everyone |
| Create a task and assign it to anyone, with an optional reviewer | Everyone |
| Change a task (status, dates, details) | Its creator, its assignee, its reviewer, Admins and Super Admins |
| Create and edit projects | Admins and Super Admins |
| Set who is in the daily call and in what order | Super Admins |

### 12.2 Questions (proposed answers in bold)

| # | Question | Proposed answer |
|---|---|---|
| W1 | What is it called, and where is it? | **"Work Plan"**, its own menu group for everyone (below Leave, above Documents), with: **My Day**, **Daily Call**, **Tasks** and **Projects**. |
| W2 | Is it for leave-only users too? | **Yes.** Everyone in the tracker today writes updates, interns included. |
| W3 | What is a daily update? | **One per person per working day**, like one row-and-day in the Excel file, with three parts: **Done**, **Today & next**, and an optional **Blockers / need help**. Done and Today & next are lists of short lines: Enter adds a line, so typing is as quick as in a cell. |
| W4 | How are lines tied to projects? | **Each line can have a project** (optional), picked from a short list or typed as "AB: …" with the project's short code, which the system recognises. This is what makes "everything that happened on one project" possible. |
| W5 | What about yesterday's plan? | **My Day shows my previous working day's "Today & next" lines with tick boxes.** Ticking one moves it into today's Done; the others can be carried over to today's plan in one click. |
| W6 | Can lines be tasks? | **Yes, optionally.** A "Today & next" line can be picked from my open tasks, and ticking it as done sets the task to Done (or to "In review" if it has a reviewer). Plain lines without a task stay fine. |
| W7 | What does a task have? | **Title, project, assignee (one person), reviewer (optional), due date, status, and notes.** Statuses: **To do → In progress → In review → Done**, plus **Blocked**. An optional **Urgent** flag. No sub-tasks or comment threads in this version. |
| W8 | What happens on leave days and holidays? | **Filled in automatically from the Leave module**: approved or recorded leave shows "On leave: Annual Leave" (the type only, never the reason), and public holidays and weekends are skipped. Nobody types "Sick leave" any more. |
| W9 | Who sees what? | **Everyone sees everyone's updates and tasks**: the daily call is shared today. Nothing in Work Plan is private in this version. |
| W10 | Can people change past updates? | **Yes, their own, any time**, and the update shows "edited". Only the author edits an update; Super Admins can delete one. |
| W11 | How does the daily call run? | **A "Daily Call" screen for a chosen date** shows everyone in the call order, each with Done, Today & next and Blockers, marked **Updated**, **Not updated yet** or **On leave**. Previous/next day buttons. A **week grid** view lays it out like the Excel sheet (people × days). |
| W12 | Who is in the call, and in what order? | **Super Admins set it** in Work Plan settings: a drag-and-drop list of active users with an "in the daily call" switch. New users join at the end. Test or admin-only accounts can be switched off. |
| W13 | What are projects? | **A short list managed by Admins**: name, short code (e.g. "AB"), client name, status (**Active**, **On hold**, **Closed**), lead, and an optional link to the CRM account (shown to CRM users only). Closed projects can't be picked for new lines or tasks. The starter list comes from the prefixes in the Excel file; I'll show it to you before go-live. |
| W14 | What does a project page show? | **Its open tasks (overdue first), the task counts by status, and a timeline of every update line tagged with it**, newest first. |
| W15 | How do people find work? | **Tasks:** "My tasks" (default), a list and a board by status, filters for project, assignee, reviewer, status, due date and Urgent; overdue in red. **Updates:** search by text, person, project and date range. |
| W16 | Reminders? | **In the app only:** a badge on "Tasks" with my overdue and due-today count, and a "You haven't written today's update" note on My Day. **No email** in this version. |
| W17 | What about the existing Excel history (July–December 2026)? | **A one-time import** of the daily notes as past updates, so search covers them. Lines aren't split into tasks; project codes at the start of a line are recognised. Before running it I'll show you how each name in the file maps to a user, for your OK. The Excel file stays as the archive. |
| W18 | Can it still produce an Excel sheet? | **Yes: "Export to Excel"** on the week grid, for any date range, in the same layout as today (people × days, Completed / Current and upcoming). |

### 12.3 Screens

| Screen | What it shows |
|---|---|
| **My Day** | A date (default today). **Yesterday's plan** with tick boxes (W5). Three lists: **Done**, **Today & next**, **Blockers**, each line with an optional project. "Add from my tasks". On a leave day it says so instead. Saving is automatic. |
| **Daily Call** | For one date: everyone in call order, with their lines, project chips and status (W11). A switch to the **week grid**, with Export to Excel (W18). |
| **Tasks** | My tasks / All tasks; **list** or **board** (columns by status, drag to move); filters (W15); New task. |
| **Task dialog** | Title, project, assignee, reviewer, due date, Urgent, status, notes; who created it and when; the update lines it appeared in. |
| **Projects** | List: name, code, client, lead, status, open and overdue tasks, last activity. Admins: New / Edit. |
| **Project page** | W14. |
| **Work Plan settings** (Super Admin) | Daily call order and members (W12). |

### 12.4 Data and API

- **Database (`V7`):**
  - `work_projects`: `id`, `name` (unique), `code` (≤ 10, unique), `client_name`, `account_id` (FK accounts, optional), `status`, `lead_id` (FK users), `description`, timestamps.
  - `work_tasks`: `id`, `title` (≤ 200), `notes`, `project_id`, `assignee_id`, `reviewer_id`, `created_by`, `due_date`, `status`, `urgent`, `done_at`, timestamps. Indexes on assignee, project, status and due date.
  - `daily_updates`: `id`, `user_id`, `work_date`, `blockers`, `edited`, timestamps; unique (`user_id`, `work_date`).
  - `daily_update_items`: `id`, `update_id`, `kind` (`DONE`/`NEXT`), `text` (≤ 1000), `project_id` (optional), `task_id` (optional), `position`.
  - `work_call_members`: `user_id` (PK), `position`, `included`.
- **API** (all under `/api/work`):

  | Method and path | Purpose |
  |---|---|
  | `GET /updates/me?date=`, `PUT /updates/me?date=` | My update for a day (read, save) |
  | `GET /updates/day?date=` | Daily Call for a date, with leave and "not updated" |
  | `GET /updates/grid?from=&to=`, `/grid/export` | Week grid, Excel export |
  | `GET /updates/search?q=&userId=&projectId=&from=&to=` | Search update lines |
  | `DELETE /updates/{id}` | Super Admins |
  | `GET/POST /tasks`, `GET/PATCH/DELETE /tasks/{id}`, `GET /tasks/count` | Tasks, and my overdue/due-today count |
  | `GET/POST /projects`, `GET/PATCH /projects/{id}`, `GET /projects/{id}/timeline` | Projects |
  | `GET/PUT /call-members` | Call order (Super Admins) |

- **Access:** open to leave-only users; `CrmAccessFilter` allows `/api/work/**`. The CRM account link is left out of responses for leave-only users.
- **Leave:** read from the Leave module (approved and recorded leave, public holidays); Work Plan never changes leave data.

### 12.5 Out of scope for this version

- Email, Slack or LINE reminders.
- Time tracking or hours per task.
- Gantt charts, timelines or workload charts.
- Comment threads, sub-tasks, recurring tasks.
- Attaching files to tasks (Documents can hold them; a link can come later).
- Private ("only me") updates or tasks.

### 12.6 Done when

- Everyone, leave-only users included, can write a daily update, tick off yesterday's plan and carry the rest over.
- The Daily Call screen and week grid show a day or a week for the whole team, with leave filled in automatically.
- Tasks can be created, assigned, moved through the statuses and found by every filter; overdue tasks stand out and the badge counts them.
- Projects can be managed by Admins, and the project page shows its tasks and timeline.
- The Excel export matches today's layout, and the July–December 2026 history is imported after you approve the name mapping.
- Backend tests cover the rights in 12.1, the leave fill-in, carry-over, task status changes and search; frontend tests cover My Day, the Daily Call screen and the task board.
- The migration passes on PostgreSQL, and the Excel checklist gains a Work Plan section.

### 12.7 Implementation notes (10 Dec 2026)

- **API, small differences from 12.4:**
  - tasks change with `PUT /tasks/{id}` (all fields) and `PATCH /tasks/{id}/status` (status only, used by the board); projects change with `PUT /projects/{id}`;
  - `GET /people` lists active users for the assignee, reviewer and person pickers, because leave-only users can't call `/api/users`;
  - `POST /import/preview` and `POST /import` (Super Admins) run the tracker import (W17).
- **Database (`V7__work_plan.sql`):** as 12.4, plus `daily_updates.imported` (true for history from the Excel tracker) and `ON DELETE` rules on PostgreSQL: deleting a task clears the task link on update lines, deleting an update removes its lines. The backend tests use H2 with Hibernate's schema, which has no such rules, so the code also clears task links itself before deleting a task.
- **Daily updates:**
  - up to 40 lines per list, 1,000 characters a line, 2,000 for blockers; dates up to 14 days ahead;
  - saving an empty update deletes it;
  - changing a past day's update marks it "Edited later";
  - My Day saves 1.2 seconds after typing stops; there is no Save button.
- **Project codes:** a line written as "CODE: text" or "Project name: text" gets that open project and loses the prefix; the screen does this when you leave the line, the backend again when saving.
- **Tasks:**
  - default order: due date (no date last), then urgent first, then newest;
  - anyone involved (creator, assignee, reviewer) or an Admin can change a task; only the creator or an Admin can delete it;
  - a task with a closed project keeps it, but a closed project can't be chosen.
- **Ticking a task line done (W6):** only when the person saving may change the task and it isn't already In review or Done. It goes to In review if the task has a reviewer other than that person, otherwise to Done.
- **Menu badge:** the number of my overdue tasks, refreshed every 2 minutes. "You haven't written today's update" shows on My Day on working days when I'm not on leave.
- **Excel export:** one sheet, row 1 the dates (merged over two columns), row 2 "Completed Tasks" / "Current and Upcoming Tasks", names in column A, lines as "• CODE: text", leave as "On leave: Annual Leave (morning)", and "Blockers: …". At most 62 days.
- **Import rules (W17):**
  - each sheet's header row is the first row containing "Completed Tasks", and the dates are in the row above; a date outside the sheet's month (stale columns) is skipped;
  - dates can be Excel dates, "7/1/2026 (Wednesday)" or ISO; names come from column A, and rows with the same name are merged;
  - a user is suggested only when exactly one user matches part of the name (split at "/"); every name must be confirmed on screen first;
  - bullets are removed; placeholder lines ("x", "xxx", a single letter) are skipped; a line that is just a project's code or name acts as a heading for the lines under it;
  - a person's day that already has an update in the system is skipped, so a second run adds nothing.
- **Mocks:** `mocks/handlers/work.ts` with invented sample projects (EX, BD, DD, a closed OLD), tasks and updates. Leave and holidays aren't modelled there, and the import answers "needs the real backend".
- **Tests:**
  - backend: `WorkPlanControllerIntegrationTests` (11 tests); `MigrationTests` expects V7;
  - frontend: `work.test.tsx` (4 tests: My Day, Daily Call with call order, tasks with the badge and board, leave-only menu).
- **Checklist:** Excel section 14 (Work Plan), 15 checks.
- **Before go-live:** the starter project list (W13) and the import name mapping (W17) are shown to Wilhelm for OK first. Neither is in the code; both are done on the live site by a Super Admin.

---

# Pipeline

## 13. Win rate over all time (requested 11 Dec 2026). Approved 11 Dec 2026, built.

Today both pipelines (Pipeline and FA Pipeline) count only Won and Lost deals **closed in the last 90 days**. That limit applies to the Win rate tile (win rate, won count and value, lost count, average days to win) and to the Won and Lost columns on the board, whose headers say "last 90 days". Wilhelm asked to remove the 90-day limit everywhere.

### 13.1 Questions (proposed answers in bold)

- **P1. Win rate tile:** **counts every Won and Lost deal, whenever it closed. The label becomes "Win rate · all time"; won count, won value, lost count and "days to win" are all-time too.**
- **P2. Board columns:** **the Won and Lost columns show every Won and Lost deal, newest closed first (as now). Their headers show the total value like the other columns, without "last 90 days".**
- **P3. Filters:** **search, owner, service and industry still apply to the tile and the columns, so "Everyone" vs one person still gives that person's all-time win rate.**
- **P4. List view:** **no change; it already shows closed deals of any date.**
- **P5. Other screens:** **no change. The Dashboard doesn't use the win rate; open pipeline, weighted forecast and stale deals never had the 90-day limit.**
- **P6. API:** **`closedWithinDays` stays as an optional parameter on `/api/opportunities`, `/board` and `/summary`, but there is no default any more: without it there is no time limit. In `/summary`, `closedWithinDays` is `null` when no limit is used. Nothing else in the API changes.**

### 13.2 Done when

- Both pipelines show "Win rate · all time", and the numbers match the cards in the Won and Lost columns for the same filters.
- A deal won or lost more than 90 days ago is counted and shown.
- Backend and frontend tests cover the all-time count (including a deal closed over 90 days ago), and the mocks behave the same way.
- The Excel checklist's pipeline checks mention all time instead of 90 days.

### 13.3 Implementation notes (11 Dec 2026)

- **Backend:** `OpportunityServiceImpl` board and summary no longer default `closedWithinDays` to 90; `PipelineSummaryResponse.closedWithinDays` is now `Integer` (null = all time). Test: `PipelineControllerIntegrationTests.winRateAndClosedColumnsCountDealsOfAnyDate` (a deal won 200 days ago and one lost 100 days ago count; `?closedWithinDays=150` still limits).
- **Frontend:** `CLOSED_WINDOW_DAYS` is gone. `summarize()` and the mocks count every closed deal unless a window is passed. The tile reads "Win rate · all time"; the Won and Lost column headers show only their total value.
- **Mock data:** the sample deal lost 150 days ago now counts, so the mock Pipeline shows 2 won, 2 lost, 50%. The FA Pipeline sample has no older closed deals and still shows 66.7%.
- **Checklist:** check 5.4 updated.
