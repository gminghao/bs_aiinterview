-- 练习界面：题库落库 + 练习记录 + 错题本扩字段（幂等，可重复执行）
create table if not exists practice_pool (
  id bigserial primary key,
  user_id bigint not null,
  resume_id varchar(64),
  question_count int not null default 0,
  category_stats text,
  created_time timestamp default now()
);
create index if not exists idx_practice_pool_user on practice_pool(user_id, created_time desc);

create table if not exists practice_question (
  id bigserial primary key,
  pool_id bigint not null references practice_pool(id),
  user_id bigint not null,
  seq int not null,
  content text not null,
  category varchar(50),
  level varchar(20),
  keywords varchar(255),
  key_points text,
  suggested_answer text,
  created_time timestamp default now()
);
create index if not exists idx_practice_question_pool on practice_question(pool_id, seq);

create table if not exists practice_attempt (
  id bigserial primary key,
  user_id bigint not null,
  question_id bigint not null references practice_question(id),
  user_answer text not null,
  correct boolean not null,
  hit_count int not null default 0,
  total_points int not null default 0,
  missed_points text,
  analysis text,
  in_mistake_book boolean not null default false,
  created_time timestamp default now()
);
create index if not exists idx_practice_attempt_user on practice_attempt(user_id, question_id, created_time desc);

alter table mistake_book alter column question_content type text;
alter table mistake_book alter column user_answer type text;
alter table mistake_book add column if not exists source varchar(20) default 'MANUAL';
alter table mistake_book add column if not exists practice_question_id bigint;
alter table mistake_book add column if not exists missed_points text;
create unique index if not exists uq_mistake_practice
  on mistake_book(user_id, practice_question_id) where practice_question_id is not null;
do $$ begin
  alter table mistake_book add constraint fk_mistake_practice_question
    foreign key (practice_question_id) references practice_question(id);
exception when duplicate_object then null; end $$;
