-- Leave requests (SPEC.md, "Leave Requests").
-- Users get employment details; leave requests, leave settings and public holidays get their own tables.

ALTER TABLE users ADD COLUMN employment_type varchar(20) check ((employment_type in ('EMPLOYEE','INTERN')));
ALTER TABLE users ADD COLUMN start_date date;
ALTER TABLE users ADD COLUMN probation_end_date date;

create table leave_requests (
    id uuid not null,
    created_at timestamp(6) with time zone not null,
    updated_at timestamp(6) with time zone not null,
    user_id uuid not null,
    leave_type varchar(20) not null check ((leave_type in ('PERSONAL','ANNUAL','SICK'))),
    start_date date not null,
    end_date date not null,
    part_of_day varchar(10) not null check ((part_of_day in ('FULL','MORNING','AFTERNOON'))),
    working_days numeric(4,1) not null,
    reason text,
    status varchar(20) not null check ((status in ('PENDING','APPROVED','REJECTED','CANCELLED','RECORDED'))),
    approver_id uuid,
    decided_at timestamp(6) with time zone,
    decision_note text,
    attachment_file_id uuid,
    created_by uuid,
    updated_by uuid,
    primary key (id)
);

alter table if exists leave_requests
    add constraint fk_leave_requests_user foreign key (user_id) references users;
alter table if exists leave_requests
    add constraint fk_leave_requests_approver foreign key (approver_id) references users;
alter table if exists leave_requests
    add constraint fk_leave_requests_attachment foreign key (attachment_file_id) references files;

create index idx_leave_requests_user_start on leave_requests (user_id, start_date);
create index idx_leave_requests_status on leave_requests (status);

create table leave_settings (
    setting_key varchar(60) not null,
    setting_value integer not null,
    updated_at timestamp(6) with time zone not null,
    primary key (setting_key)
);

-- Defaults from the approved policy. Super Admins can change them on the Leave Settings screen.
insert into leave_settings (setting_key, setting_value, updated_at) values ('PERSONAL_DAYS', 3, CURRENT_TIMESTAMP);
insert into leave_settings (setting_key, setting_value, updated_at) values ('ANNUAL_DAYS', 6, CURRENT_TIMESTAMP);
insert into leave_settings (setting_key, setting_value, updated_at) values ('ANNUAL_WAIT_MONTHS_AFTER_PROBATION', 6, CURRENT_TIMESTAMP);
insert into leave_settings (setting_key, setting_value, updated_at) values ('NOTICE_WORKING_DAYS', 3, CURRENT_TIMESTAMP);
insert into leave_settings (setting_key, setting_value, updated_at) values ('SICK_BACKDATE_DAYS', 30, CURRENT_TIMESTAMP);

create table public_holidays (
    id uuid not null,
    created_at timestamp(6) with time zone not null,
    updated_at timestamp(6) with time zone not null,
    holiday_date date not null unique,
    name varchar(120) not null,
    primary key (id)
);
