-- Run once on an existing database after migrations 001-007.
-- Indexes only: no data changes, no additional business tables.
CREATE INDEX idx_statistics_user_created ON `user` (create_time);
CREATE INDEX idx_statistics_user_school_created ON `user` (school_id, create_time);
CREATE INDEX idx_statistics_assignment_published ON coursework_assignment (published_at_ms);
CREATE INDEX idx_statistics_submission_created ON coursework_submission (submitted_at_ms);
CREATE INDEX idx_statistics_ai_created ON ai_turn (created_at_ms);
CREATE INDEX idx_statistics_upload_owner ON file_upload (user_id, status, asset_id);
