ALTER TABLE resumes ADD COLUMN IF NOT EXISTS user_id bigint;
ALTER TABLE resumes ADD COLUMN IF NOT EXISTS title varchar(120);
ALTER TABLE resumes ADD COLUMN IF NOT EXISTS is_current boolean NOT NULL DEFAULT false;
UPDATE resumes r SET user_id=u.id FROM users u WHERE u.resume_id=r.resume_id AND r.user_id IS NULL;
UPDATE resumes SET title=coalesce(nullif(original_filename,''),'我的简历') WHERE title IS NULL;
UPDATE resumes SET is_current=true WHERE user_id IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uk_resumes_user_current ON resumes(user_id) WHERE is_current=true;
