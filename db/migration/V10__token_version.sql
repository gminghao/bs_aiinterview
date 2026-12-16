alter table users add column if not exists token_version int not null default 0;
