-- 简历原文件元数据与解析状态（优化分支第一批）
alter table resumes add column if not exists original_filename varchar(255);
alter table resumes add column if not exists file_type varchar(32);
alter table resumes add column if not exists file_size bigint;
alter table resumes add column if not exists parse_status varchar(20) default 'SUCCESS';
alter table resumes add column if not exists parse_error text;
alter table resumes add column if not exists stored_file_name varchar(255);
