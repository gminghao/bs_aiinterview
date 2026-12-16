-- 简历动态分析结果（规则检查+评分+AI建议，JSON）
alter table resumes add column if not exists analysis_json text;
