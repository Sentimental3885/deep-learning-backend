CREATE TABLE school (id BIGINT PRIMARY KEY, school_name VARCHAR(128));
CREATE TABLE `user` (id BIGINT PRIMARY KEY, school_id BIGINT, role INT, status INT, create_time TIMESTAMP);
CREATE TABLE academic_course (id BIGINT PRIMARY KEY, school_id BIGINT);
CREATE TABLE academic_offering (id BIGINT PRIMARY KEY, course_id BIGINT);
CREATE TABLE coursework_assignment (id BIGINT PRIMARY KEY, offering_id BIGINT, type VARCHAR(16), published_at_ms BIGINT);
CREATE TABLE coursework_submission (id BIGINT PRIMARY KEY, assignment_id BIGINT, user_id BIGINT, group_id BIGINT, submitted_at_ms BIGINT,
 UNIQUE(assignment_id,user_id), UNIQUE(assignment_id,group_id));
CREATE TABLE coursework_grade (submission_id BIGINT PRIMARY KEY, score DECIMAL(9,2), published_at_ms BIGINT);
CREATE TABLE coursework_group_member (group_id BIGINT, user_id BIGINT, PRIMARY KEY(group_id,user_id));
CREATE TABLE file_asset (id BIGINT PRIMARY KEY, file_size BIGINT, mime_type VARCHAR(128), status INT);
CREATE TABLE file_upload (id BIGINT PRIMARY KEY, user_id BIGINT, asset_id BIGINT, status INT);
CREATE TABLE ai_conversation (id BIGINT PRIMARY KEY, user_id BIGINT);
CREATE TABLE ai_turn (id BIGINT PRIMARY KEY, conversation_id BIGINT, status VARCHAR(12), created_at_ms BIGINT);
