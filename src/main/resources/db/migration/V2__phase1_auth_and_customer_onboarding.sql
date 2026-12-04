-- Phase 1: Identity onboarding, refresh token history, and customer profile schema.

alter table identity.account
    add column registration_completed_at timestamp with time zone;

alter table identity.otp_challenge
    add column created_at timestamp with time zone not null default now();

create index ix_otp_challenge_destination_created_at
    on identity.otp_challenge(destination, created_at desc);

create table identity.registration_token (
    id uuid primary key,
    account_id uuid not null,
    token_hash varchar(255) not null,
    expires_at timestamp with time zone not null,
    consumed_at timestamp with time zone,
    created_at timestamp with time zone not null default now(),
    constraint fk_registration_token_account
        foreign key (account_id) references identity.account(id),
    constraint uq_registration_token_hash
        unique (token_hash),
    constraint ck_registration_token_hash_not_blank
        check (btrim(token_hash) <> '')
);

create index ix_registration_token_account_id
    on identity.registration_token(account_id);

alter table identity.session
    add column created_at timestamp with time zone not null default now(),
    add column revocation_reason varchar(64);

create table identity.refresh_token (
    id uuid primary key,
    session_id uuid not null,
    token_hash varchar(255) not null,
    issued_at timestamp with time zone not null default now(),
    expires_at timestamp with time zone not null,
    consumed_at timestamp with time zone,
    replaced_by_token_id uuid,
    constraint fk_refresh_token_session
        foreign key (session_id) references identity.session(id),
    constraint fk_refresh_token_replaced_by
        foreign key (replaced_by_token_id) references identity.refresh_token(id),
    constraint uq_refresh_token_hash
        unique (token_hash),
    constraint ck_refresh_token_hash_not_blank
        check (btrim(token_hash) <> '')
);

create index ix_refresh_token_session_id
    on identity.refresh_token(session_id);

-- Customer module schema (no cross-module foreign keys).
create schema if not exists customer;

create table customer.customer (
    id uuid primary key,
    account_id uuid not null,
    first_name varchar(100) not null,
    last_name varchar(100),
    profile_image_url varchar(512),
    date_of_birth date not null,
    status varchar(32) not null default 'ACTIVE',
    created_at timestamp with time zone not null default now(),
    updated_at timestamp with time zone not null default now(),
    constraint uq_customer_account_id
        unique (account_id),
    constraint ck_customer_first_name_not_blank
        check (btrim(first_name) <> ''),
    constraint ck_customer_last_name_not_blank
        check (last_name is null or btrim(last_name) <> ''),
    constraint ck_customer_status
        check (status in ('ACTIVE', 'INACTIVE', 'SUSPENDED'))
);
