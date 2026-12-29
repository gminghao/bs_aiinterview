-- 管理端重构（最小真实版）：用户禁用、提示词多 key+版本、AI 调用埋点
alter table users add column if not exists status varchar(20) default 'ENABLED';
update users set status='ENABLED' where status is null;

alter table prompt_config add column if not exists updated_by varchar(100);
alter table prompt_config add column if not exists version int default 1;

create table if not exists prompt_config_version (
  id bigserial primary key,
  config_key varchar(50) not null,
  version int not null,
  content text,
  updated_by varchar(100),
  created_time timestamp default now()
);
create index if not exists idx_prompt_version_key on prompt_config_version(config_key, version desc);

create table if not exists ai_call_log (
  id bigserial primary key,
  scene varchar(50) not null,
  user_id bigint,
  duration_ms bigint,
  success boolean not null default true,
  error_message text,
  prompt_tokens int,
  completion_tokens int,
  total_tokens int,
  created_time timestamp default now()
);
create index if not exists idx_ai_call_log_time on ai_call_log(created_time desc);
create index if not exists idx_ai_call_log_scene on ai_call_log(scene, created_time desc);
