alter table identity_account
    add column version bigint not null default 0;

alter table identity_account
    add column failed_login_attempts integer not null default 0;

alter table identity_account
    add column locked_until timestamp with time zone;

alter table identity_account
    add constraint ck_identity_account_failed_attempts
        check (failed_login_attempts >= 0);
