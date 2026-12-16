alter table users add column if not exists role varchar(20) default 'USER';
create table if not exists prompt_config (
  id bigserial primary key,
  config_key varchar(50) unique not null,
  content text,
  updated_time timestamp default now()
);
insert into prompt_config(config_key, content) values ('interviewer_extra','') on conflict (config_key) do nothing;
