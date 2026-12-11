-- Two-step approval for Personal and Annual Leave (SPEC.md, section 9).
-- PENDING = waiting for the first approver, PENDING_FINAL = waiting for the final approver.

ALTER TABLE leave_requests DROP CONSTRAINT IF EXISTS leave_requests_status_check;
ALTER TABLE leave_requests ADD CONSTRAINT leave_requests_status_check
    check ((status in ('PENDING','PENDING_FINAL','APPROVED','REJECTED','CANCELLED','RECORDED')));

-- The first approval; the existing approver columns hold the final decision (or the rejection).
ALTER TABLE leave_requests ADD COLUMN first_approver_id uuid;
ALTER TABLE leave_requests ADD COLUMN first_decided_at timestamp(6) with time zone;
ALTER TABLE leave_requests ADD COLUMN first_decision_note text;
alter table if exists leave_requests
    add constraint fk_leave_requests_first_approver foreign key (first_approver_id) references users;

-- Who approves, chosen on Leave Settings. With no row, the default email from
-- app.leave.first-approver-email / final-approver-email is used.
create table leave_approvers (
    step varchar(10) not null check ((step in ('FIRST','FINAL'))),
    user_id uuid not null,
    updated_at timestamp(6) with time zone not null,
    primary key (step)
);
alter table if exists leave_approvers
    add constraint fk_leave_approvers_user foreign key (user_id) references users;
