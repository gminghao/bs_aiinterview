alter table interview_chat add column if not exists interview_type varchar(20) default 'TECH';
alter table interview_chat add column if not exists title varchar(100);
alter table interview_chat add column if not exists message_count int default 0;
create table if not exists interview_message (
  id bigserial primary key,
  chat_id bigint not null,
  role varchar(10) not null,
  content text not null,
  created_time timestamp default now()
);
create index if not exists idx_interview_message_chat on interview_message(chat_id, id);
create table if not exists interview_report (
  id bigserial primary key,
  chat_id bigint not null unique,
  user_id bigint not null,
  overall_score int,
  summary text,
  strengths text,
  weaknesses text,
  suggestions text,
  resume_score int,
  created_time timestamp default now()
);
-- 统一为 timestamp，与实体 LocalDateTime 对应（原表为 timestamptz 会导致 MyBatis 转换失败）
alter table interview_chat alter column created_time type timestamp using created_time::timestamp;
alter table interview_chat alter column updated_time type timestamp using updated_time::timestamp;
