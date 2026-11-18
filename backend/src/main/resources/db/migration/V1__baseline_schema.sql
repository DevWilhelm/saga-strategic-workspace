-- Baseline schema, generated from the JPA entities with Hibernate's PostgreSQL dialect.
-- New databases start here. Databases created earlier by ddl-auto=update are baselined
-- at version 1 instead (spring.flyway.baseline-on-migrate), so this file never runs on them.
-- Never edit an applied migration: add a new V<n>__description.sql file instead.

    create table account_notes (
        id uuid not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        author_name varchar(255) not null,
        created_date date not null,
        text TEXT not null,
        account_id uuid not null,
        primary key (id)
    );

    create table accounts (
        id uuid not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        business_line varchar(255),
        contact_mapping bigint,
        country varchar(255),
        created_date date,
        deal_side varchar(255) check ((deal_side in ('BUY_SIDE','SELL_SIDE'))),
        fund_info varchar(255),
        name varchar(255) not null,
        note TEXT,
        source_ref varchar(255),
        stage varchar(20),
        status varchar(255) check ((status in ('ACTIVE','INACTIVE'))),
        tier varchar(255) check ((tier in ('TIER_1','TIER_2','TIER_3'))),
        updated_date date,
        website_url varchar(255),
        business_line_id uuid,
        category_id uuid,
        created_by uuid,
        owner_id uuid,
        service_id uuid,
        sub_category_id uuid,
        updated_by uuid,
        primary key (id)
    );

    create table business_lines (
        id uuid not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        description TEXT,
        has_deal_side boolean not null,
        name varchar(100) not null unique,
        status varchar(20) not null check ((status in ('ACTIVE','INACTIVE'))),
        uses_fa_pipeline boolean default false not null,
        created_by uuid,
        updated_by uuid,
        primary key (id)
    );

    create table categories (
        id uuid not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        description TEXT,
        name varchar(255) not null,
        status varchar(255) not null check ((status in ('ACTIVE','INACTIVE'))),
        primary key (id)
    );

    create table contacts (
        id uuid not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        country varchar(100),
        created_date date,
        department varchar(150),
        email varchar(255),
        interview_date date,
        is_closed boolean not null,
        linkedin_profile_url varchar(255),
        linkedin_search_name varchar(255),
        name varchar(255) not null,
        next_step varchar(255),
        note TEXT,
        persona_category varchar(255),
        phone varchar(255),
        phone_no varchar(255),
        relationship_status varchar(255) check ((relationship_status in ('HOT','WARM','COLD'))),
        remark TEXT,
        role_keyword varchar(255),
        stage varchar(20),
        status varchar(255) check ((status in ('ACTIVE','INACTIVE'))),
        target_angle varchar(255),
        target_role varchar(255),
        tier varchar(255) check ((tier in ('TIER_1','TIER_2','TIER_3'))),
        updated_date date,
        company_id uuid,
        created_by uuid,
        owner_id uuid,
        updated_by uuid,
        primary key (id)
    );

    create table files (
        id uuid not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        content_type varchar(255),
        file_name varchar(255) not null,
        file_size bigint,
        file_url varchar(255) not null,
        storage_path varchar(255),
        account_id uuid,
        contact_id uuid,
        user_id uuid not null,
        primary key (id)
    );

    create table follow_ups (
        id uuid not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        action varchar(255),
        description_remark TEXT,
        done_date date,
        due_date date,
        is_done boolean not null,
        last_contacted_date date,
        period integer,
        result_note TEXT,
        contact_id uuid not null,
        owner_id uuid,
        primary key (id)
    );

    create table opportunities (
        id uuid not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        closed_date date,
        commission_percent numeric(5,2),
        created_date date,
        estimated_value numeric(18,2) not null,
        expected_close_date date,
        final_value numeric(18,2),
        lost_reason varchar(20) check ((lost_reason in ('PRICE','TIMING','COMPETITOR','NO_BUDGET','NO_DECISION','OTHER'))),
        name varchar(200) not null,
        note TEXT,
        pipeline varchar(20) default 'GENERAL' not null check ((pipeline in ('GENERAL','FA'))),
        probability integer,
        project_fee numeric(18,2),
        project_value numeric(18,2),
        proposal_date date,
        stage varchar(20) not null check ((stage in ('OUTREACH','CALL_SETUP','MEETING','QUALIFIED','PROPOSAL','NEGOTIATION','WON','LOST'))),
        stage_changed_date date not null,
        updated_date date,
        account_id uuid not null,
        business_line_id uuid,
        contact_id uuid not null,
        created_by uuid,
        owner_id uuid not null,
        service_id uuid,
        updated_by uuid,
        primary key (id)
    );

    create table opportunity_stage_history (
        id uuid not null,
        changed_date timestamp(6) with time zone not null,
        from_stage varchar(20) check ((from_stage in ('OUTREACH','CALL_SETUP','MEETING','QUALIFIED','PROPOSAL','NEGOTIATION','WON','LOST'))),
        note TEXT,
        to_stage varchar(20) not null check ((to_stage in ('OUTREACH','CALL_SETUP','MEETING','QUALIFIED','PROPOSAL','NEGOTIATION','WON','LOST'))),
        changed_by uuid,
        opportunity_id uuid not null,
        primary key (id)
    );

    create table services (
        id uuid not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        description TEXT,
        name varchar(255) not null,
        status varchar(255) not null check ((status in ('ACTIVE','INACTIVE'))),
        primary key (id)
    );

    create table sub_categories (
        id uuid not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        description TEXT,
        name varchar(255) not null,
        status varchar(255) not null check ((status in ('ACTIVE','INACTIVE'))),
        category_id uuid not null,
        primary key (id)
    );

    create table users (
        id uuid not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        code varchar(255),
        display_name varchar(255),
        email varchar(255) not null unique,
        manager_id uuid,
        name varchar(255) not null,
        password varchar(255) not null,
        phone varchar(255),
        phone_no varchar(255),
        photo_url varchar(255),
        role varchar(255) not null check ((role in ('SUPER_ADMIN','ADMIN','MEMBER'))),
        status varchar(255) not null check ((status in ('ACTIVE','INACTIVE'))),
        username varchar(255),
        primary key (id)
    );

    create index idx_account_notes_account
       on account_notes (account_id);

    create index idx_accounts_owner
       on accounts (owner_id);

    create index idx_accounts_business_line
       on accounts (business_line_id);

    create index idx_accounts_category
       on accounts (category_id);

    create index idx_accounts_updated_date
       on accounts (updated_date);

    create index idx_contacts_company
       on contacts (company_id);

    create index idx_contacts_owner
       on contacts (owner_id);

    create index idx_contacts_updated_date
       on contacts (updated_date);

    create index idx_files_account
       on files (account_id);

    create index idx_files_contact
       on files (contact_id);

    create index idx_files_user
       on files (user_id);

    create index idx_follow_ups_contact_open
       on follow_ups (contact_id, is_done, due_date);

    create index idx_follow_ups_owner
       on follow_ups (owner_id);

    create index idx_follow_ups_due_date
       on follow_ups (due_date);

    create index idx_opportunities_account
       on opportunities (account_id);

    create index idx_opportunities_contact
       on opportunities (contact_id);

    create index idx_opportunities_owner
       on opportunities (owner_id);

    create index idx_opportunities_pipeline_stage
       on opportunities (pipeline, stage);

    alter table if exists account_notes
       add constraint FKatjv04mpftwc1u68o2dh4ed6k
       foreign key (account_id)
       references accounts;

    alter table if exists accounts
       add constraint FKf90phn2hdwcvkib5jk3seq4gn
       foreign key (business_line_id)
       references business_lines;

    alter table if exists accounts
       add constraint FKektesvc3p4g497ivxch649m84
       foreign key (category_id)
       references categories;

    alter table if exists accounts
       add constraint FK5sgyirkr3gauvf052hm7x5jix
       foreign key (created_by)
       references users;

    alter table if exists accounts
       add constraint FKjln86358moqf5k5pw89oiq8ur
       foreign key (owner_id)
       references users;

    alter table if exists accounts
       add constraint FKgvg9htlvs8b0x2kbp3lu7fo8c
       foreign key (service_id)
       references services;

    alter table if exists accounts
       add constraint FKef8amh1oeq02h8w9o8ylwp3t3
       foreign key (sub_category_id)
       references sub_categories;

    alter table if exists accounts
       add constraint FK4oyasjxav6awna038o7wdv852
       foreign key (updated_by)
       references users;

    alter table if exists business_lines
       add constraint FK5ej16tn50mxm3yrnvl91pylcc
       foreign key (created_by)
       references users;

    alter table if exists business_lines
       add constraint FK4d4wcbed3xogqo4r6g62g52v
       foreign key (updated_by)
       references users;

    alter table if exists contacts
       add constraint FK8pnrqgqcg18roqrdhnk4fmhfn
       foreign key (company_id)
       references accounts;

    alter table if exists contacts
       add constraint FKh8a6pr4c001xghvvt5lgmqbad
       foreign key (created_by)
       references users;

    alter table if exists contacts
       add constraint FKspu9vhmjqtqa0x4lf3orn48x2
       foreign key (owner_id)
       references users;

    alter table if exists contacts
       add constraint FKp9ffflpban8laetrnma2qs4uv
       foreign key (updated_by)
       references users;

    alter table if exists files
       add constraint FK9fo3ttiuk9hw3bon4dysrbmmc
       foreign key (account_id)
       references accounts;

    alter table if exists files
       add constraint FKl5d780d6osk6sc6agwefvk28u
       foreign key (contact_id)
       references contacts;

    alter table if exists files
       add constraint FKdgr5hx49828s5vhjo1s8q3wdp
       foreign key (user_id)
       references users;

    alter table if exists follow_ups
       add constraint FKaquvo8fyb8b4eiaca65guk7dq
       foreign key (contact_id)
       references contacts;

    alter table if exists follow_ups
       add constraint FK8exupxww6t00dutrosood31wb
       foreign key (owner_id)
       references users;

    alter table if exists opportunities
       add constraint FKeyutus9ng4fxunsxib6elbxrt
       foreign key (account_id)
       references accounts;

    alter table if exists opportunities
       add constraint FK2xkn4j1qe07tdxb5lc6jhbeyk
       foreign key (business_line_id)
       references business_lines;

    alter table if exists opportunities
       add constraint FK5gqptcylo65yohtvwxgxoiks2
       foreign key (contact_id)
       references contacts;

    alter table if exists opportunities
       add constraint FKsgycqtn9twt7l9gnr8vt3jlsg
       foreign key (created_by)
       references users;

    alter table if exists opportunities
       add constraint FKoiutkp49h48d50yr005tf2klm
       foreign key (owner_id)
       references users;

    alter table if exists opportunities
       add constraint FK2dy0xlihao46bisad5s2kss4u
       foreign key (service_id)
       references services;

    alter table if exists opportunities
       add constraint FK6c53bv4fh9pvqif7wvx9mdtvr
       foreign key (updated_by)
       references users;

    alter table if exists opportunity_stage_history
       add constraint FKjaldqplb3hhf33q0jmra8mgpx
       foreign key (changed_by)
       references users;

    alter table if exists opportunity_stage_history
       add constraint FKj690si2vwm007tnx13jde4t2o
       foreign key (opportunity_id)
       references opportunities;

    alter table if exists sub_categories
       add constraint FKjwy7imy3rf6r99x48ydq45otw
       foreign key (category_id)
       references categories;
