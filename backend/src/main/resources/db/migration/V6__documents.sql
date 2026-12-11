-- Documents module (SPEC.md, section 11): work files for everyone, not tied to CRM records.
create table documents (
    id uuid not null,
    created_at timestamp(6) with time zone not null,
    updated_at timestamp(6) with time zone not null,
    title varchar(200) not null,
    description text,
    project varchar(120),
    tags text,
    visibility varchar(10) not null check ((visibility in ('EVERYONE','ONLY_ME'))),
    file_name varchar(255) not null,
    content_type varchar(150) not null,
    file_type varchar(20) not null,
    file_size bigint not null,
    storage_path varchar(500) not null,
    uploaded_by uuid not null,
    file_updated_at timestamp(6) with time zone not null,
    primary key (id)
);
alter table if exists documents
    add constraint fk_documents_uploaded_by foreign key (uploaded_by) references users;
create index idx_documents_project on documents (project);
create index idx_documents_uploaded_by on documents (uploaded_by);
create index idx_documents_created_at on documents (created_at);
