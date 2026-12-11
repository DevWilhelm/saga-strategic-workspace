-- Work Plan module (SPEC.md, section 12): projects, tasks, daily updates and the daily call order.
create table work_projects (
    id uuid not null,
    created_at timestamp(6) with time zone not null,
    updated_at timestamp(6) with time zone not null,
    name varchar(120) not null,
    code varchar(10) not null,
    client_name varchar(150),
    account_id uuid,
    status varchar(10) not null check ((status in ('ACTIVE','ON_HOLD','CLOSED'))),
    lead_id uuid,
    description text,
    primary key (id)
);
alter table if exists work_projects add constraint uk_work_projects_name unique (name);
alter table if exists work_projects add constraint uk_work_projects_code unique (code);
alter table if exists work_projects
    add constraint fk_work_projects_account foreign key (account_id) references accounts on delete set null;
alter table if exists work_projects
    add constraint fk_work_projects_lead foreign key (lead_id) references users;

create table work_tasks (
    id uuid not null,
    created_at timestamp(6) with time zone not null,
    updated_at timestamp(6) with time zone not null,
    title varchar(200) not null,
    notes text,
    project_id uuid,
    assignee_id uuid not null,
    reviewer_id uuid,
    created_by uuid not null,
    due_date date,
    status varchar(12) not null check ((status in ('TODO','IN_PROGRESS','IN_REVIEW','DONE','BLOCKED'))),
    urgent boolean default false not null,
    done_at timestamp(6) with time zone,
    primary key (id)
);
alter table if exists work_tasks add constraint fk_work_tasks_project foreign key (project_id) references work_projects;
alter table if exists work_tasks add constraint fk_work_tasks_assignee foreign key (assignee_id) references users;
alter table if exists work_tasks add constraint fk_work_tasks_reviewer foreign key (reviewer_id) references users;
alter table if exists work_tasks add constraint fk_work_tasks_created_by foreign key (created_by) references users;
create index idx_work_tasks_assignee on work_tasks (assignee_id);
create index idx_work_tasks_project on work_tasks (project_id);
create index idx_work_tasks_status on work_tasks (status);
create index idx_work_tasks_due_date on work_tasks (due_date);

create table daily_updates (
    id uuid not null,
    created_at timestamp(6) with time zone not null,
    updated_at timestamp(6) with time zone not null,
    user_id uuid not null,
    work_date date not null,
    blockers text,
    edited boolean default false not null,
    imported boolean default false not null,
    primary key (id)
);
alter table if exists daily_updates add constraint uk_daily_updates_user_date unique (user_id, work_date);
alter table if exists daily_updates add constraint fk_daily_updates_user foreign key (user_id) references users;
create index idx_daily_updates_work_date on daily_updates (work_date);

create table daily_update_items (
    id uuid not null,
    update_id uuid not null,
    kind varchar(4) not null check ((kind in ('DONE','NEXT'))),
    text varchar(1000) not null,
    project_id uuid,
    task_id uuid,
    position integer not null,
    primary key (id)
);
alter table if exists daily_update_items
    add constraint fk_daily_update_items_update foreign key (update_id) references daily_updates on delete cascade;
alter table if exists daily_update_items
    add constraint fk_daily_update_items_project foreign key (project_id) references work_projects;
alter table if exists daily_update_items
    add constraint fk_daily_update_items_task foreign key (task_id) references work_tasks on delete set null;
create index idx_daily_update_items_update on daily_update_items (update_id);
create index idx_daily_update_items_project on daily_update_items (project_id);
create index idx_daily_update_items_task on daily_update_items (task_id);

create table work_call_members (
    user_id uuid not null,
    position integer not null,
    included boolean default true not null,
    primary key (user_id)
);
alter table if exists work_call_members
    add constraint fk_work_call_members_user foreign key (user_id) references users on delete cascade;
