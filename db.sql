-- 当前项目的完整建表脚本，请在选定的空数据库中执行。
-- 已纳入 docs/migrations 中 001–007 的表结构和索引。

CREATE TABLE school (
                        id BIGINT NOT NULL AUTO_INCREMENT COMMENT '学校ID',
                        school_name VARCHAR(128) NOT NULL COMMENT '学校名称',

                        create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
                            COMMENT '创建时间',
                        update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
                            ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

                        PRIMARY KEY (id),
                        UNIQUE KEY uk_school_name (school_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学校表';

CREATE TABLE major (
                       id BIGINT NOT NULL AUTO_INCREMENT COMMENT '专业ID',
                       school_id BIGINT NOT NULL COMMENT '所属学校ID',
                       name VARCHAR(128) NOT NULL COMMENT '专业名称',

                       create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
                           COMMENT '创建时间',
                       update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
                           ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

                       PRIMARY KEY (id),
                       UNIQUE KEY uk_school_name (school_id, name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='专业表';

CREATE TABLE clazz (
                       id BIGINT NOT NULL AUTO_INCREMENT COMMENT '班级ID',
                       school_id BIGINT NOT NULL COMMENT '所属学校ID',
                       major_id BIGINT NOT NULL COMMENT '所属专业ID',
                       name VARCHAR(64) NOT NULL COMMENT '班级名称',
                       enrollment_year SMALLINT NOT NULL COMMENT '入学年份',

                       create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
                           COMMENT '创建时间',
                       update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
                           ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

                       PRIMARY KEY (id),

                       UNIQUE KEY uk_major_year_name (
                                                      major_id, enrollment_year, name
                           ),

                       KEY idx_school_id (school_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='班级表';

CREATE TABLE `user` (
                        id BIGINT NOT NULL AUTO_INCREMENT COMMENT '用户ID',

                        school_id BIGINT NOT NULL COMMENT '所属学校ID',
                        stid VARCHAR(64) NOT NULL COMMENT '学工号',
                        password_hash VARCHAR(255) NOT NULL COMMENT '密码哈希摘要',

                        role TINYINT NOT NULL COMMENT
                            '用户角色：0-超级管理员 1-学校管理员 2-教师 3-学生',

                        status TINYINT NOT NULL DEFAULT 0 COMMENT
                            '账号状态：0-正常 1-禁用',
                        auth_version BIGINT NOT NULL DEFAULT 0 COMMENT '账户认证版本号',
                        must_change_password TINYINT NOT NULL DEFAULT 0 COMMENT '是否必须修改密码',

                        create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
                            COMMENT '创建时间',
                        update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
                            ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

                        PRIMARY KEY (id),

                        UNIQUE KEY uk_school_stid (school_id, stid),

                        KEY idx_school_role (school_id, role),

                        CHECK (role IN (0, 1, 2, 3)),
                        CHECK (status IN (0, 1)),
                        CHECK (must_change_password IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

CREATE TABLE student (
                         id BIGINT NOT NULL AUTO_INCREMENT COMMENT '学生ID',
                         user_id BIGINT NOT NULL COMMENT '关联用户ID',
                         clazz_id BIGINT NOT NULL COMMENT '所属班级ID',

                         name VARCHAR(64) NOT NULL COMMENT '学生姓名',

                         gender TINYINT NOT NULL DEFAULT 0 COMMENT
                             '性别：0-未知 1-男 2-女',

                         avatar VARCHAR(512) DEFAULT NULL COMMENT '头像对象Key',

                         create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
                             COMMENT '创建时间',
                         update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
                             ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

                         PRIMARY KEY (id),

                         UNIQUE KEY uk_user_id (user_id),
                         KEY idx_clazz_id (clazz_id),

                         CHECK (gender IN (0, 1, 2))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生表';

CREATE TABLE teacher (
                         id BIGINT NOT NULL AUTO_INCREMENT COMMENT '教师ID',
                         user_id BIGINT NOT NULL COMMENT '关联用户ID',

                         name VARCHAR(64) NOT NULL COMMENT '教师姓名',

                         gender TINYINT NOT NULL DEFAULT 0 COMMENT
                             '性别：0-未知 1-男 2-女',

                         title VARCHAR(64) DEFAULT NULL COMMENT '教师职称',
                         avatar VARCHAR(512) DEFAULT NULL COMMENT '头像对象Key',

                         create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
                             COMMENT '创建时间',
                         update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
                             ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

                         PRIMARY KEY (id),

                         UNIQUE KEY uk_user_id (user_id),

                         CHECK (gender IN (0, 1, 2))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='教师表';

CREATE TABLE file_asset (
                            id BIGINT NOT NULL AUTO_INCREMENT,
                            object_key VARCHAR(512) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
                            sha256 CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
                            file_size BIGINT NOT NULL COMMENT '字节',
                            mime_type VARCHAR(128) NOT NULL COMMENT '与上传声明核对过的对象 Content-Type',
                            status TINYINT NOT NULL DEFAULT 0 COMMENT '0 正常，1 已物理删除，2 正在物理删除',
                            create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            PRIMARY KEY (id),
                            UNIQUE KEY uk_file_asset_object_key (object_key),
                            UNIQUE KEY uk_file_asset_sha256_size (sha256, file_size)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE file_upload (
                             id BIGINT NOT NULL AUTO_INCREMENT,
                             user_id BIGINT NOT NULL,
                             asset_id BIGINT NOT NULL,
                             original_filename VARCHAR(255) NOT NULL,
                             session_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL,
                             status TINYINT NOT NULL DEFAULT 0 COMMENT '0 草稿，1 已关联，2 已删除',
                             create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                             update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                             delete_time DATETIME NULL,
                             PRIMARY KEY (id),
                             UNIQUE KEY uk_file_upload_session_id (session_id),
                             KEY idx_file_upload_asset_user (asset_id, user_id, status),
                             CONSTRAINT fk_file_upload_asset FOREIGN KEY (asset_id) REFERENCES file_asset (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE ai_conversation (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    title VARCHAR(80),
    created_at_ms BIGINT NOT NULL,
    updated_at_ms BIGINT NOT NULL,
    PRIMARY KEY (id),
    KEY idx_ai_conversation_owner (user_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE ai_turn (
    id BIGINT NOT NULL AUTO_INCREMENT,
    conversation_id BIGINT NOT NULL,
    client_request_id CHAR(36) NOT NULL,
    question TEXT NOT NULL,
    answer MEDIUMTEXT,
    model VARCHAR(128),
    status VARCHAR(12) NOT NULL,
    attempt_id CHAR(36),
    pending_until_ms BIGINT,
    created_at_ms BIGINT NOT NULL,
    updated_at_ms BIGINT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_turn_request (conversation_id, client_request_id),
    KEY idx_ai_turn_status (conversation_id, status, id),
    CONSTRAINT fk_ai_turn_conversation FOREIGN KEY (conversation_id) REFERENCES ai_conversation (id),
    CHECK (status IN ('PENDING', 'COMPLETED', 'FAILED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE academic_term (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    school_id BIGINT NOT NULL,
    name VARCHAR(128) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    is_current BOOLEAN NOT NULL DEFAULT FALSE,
    UNIQUE KEY uk_academic_term_name (school_id, name),
    FOREIGN KEY (school_id) REFERENCES school (id),
    CHECK (start_date <= end_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE academic_course (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    school_id BIGINT NOT NULL,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(128) NOT NULL,
    description TEXT,
    UNIQUE KEY uk_academic_course_code (school_id, code),
    FOREIGN KEY (school_id) REFERENCES school (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE academic_offering (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    term_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    join_code CHAR(12) CHARACTER SET ascii COLLATE ascii_bin,
    join_code_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    join_code_expires_ms BIGINT,
    UNIQUE KEY uk_academic_join_code (join_code),
    FOREIGN KEY (term_id) REFERENCES academic_term (id),
    FOREIGN KEY (course_id) REFERENCES academic_course (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE academic_offering_teacher (
    offering_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    PRIMARY KEY (offering_id, user_id),
    KEY idx_academic_teacher_user (user_id, offering_id),
    FOREIGN KEY (offering_id) REFERENCES academic_offering (id),
    FOREIGN KEY (user_id) REFERENCES `user` (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE academic_enrollment (
    offering_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    enrolled_at_ms BIGINT NOT NULL,
    PRIMARY KEY (offering_id, user_id),
    KEY idx_academic_enrollment_user (user_id, offering_id),
    FOREIGN KEY (offering_id) REFERENCES academic_offering (id),
    FOREIGN KEY (user_id) REFERENCES `user` (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE academic_schedule_slot (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    offering_id BIGINT NOT NULL,
    day_of_week TINYINT NOT NULL,
    start_section TINYINT NOT NULL,
    end_section TINYINT NOT NULL,
    start_week SMALLINT NOT NULL,
    end_week SMALLINT NOT NULL,
    week_pattern VARCHAR(4) NOT NULL,
    classroom VARCHAR(128) NOT NULL,
    FOREIGN KEY (offering_id) REFERENCES academic_offering (id),
    CHECK (day_of_week BETWEEN 1 AND 7),
    CHECK (start_section BETWEEN 1 AND 12 AND end_section BETWEEN start_section AND 12),
    CHECK (start_week BETWEEN 1 AND 53 AND end_week BETWEEN start_week AND 53),
    CHECK (week_pattern IN ('ALL', 'ODD', 'EVEN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE academic_material (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    offering_id BIGINT NOT NULL,
    type VARCHAR(16) NOT NULL,
    title VARCHAR(128) NOT NULL,
    description TEXT,
    teaching_week SMALLINT,
    question_count INT,
    knowledge_points JSON,
    published BOOLEAN NOT NULL DEFAULT FALSE,
    KEY idx_academic_material_list (offering_id, type, id),
    FOREIGN KEY (offering_id) REFERENCES academic_offering (id),
    CHECK (type IN ('SYLLABUS', 'SLIDES', 'QUESTION_BANK'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE academic_material_file (
    material_id BIGINT NOT NULL,
    upload_id BIGINT NOT NULL,
    position SMALLINT NOT NULL,
    PRIMARY KEY (material_id, upload_id),
    UNIQUE KEY uk_academic_material_position (material_id, position),
    FOREIGN KEY (material_id) REFERENCES academic_material (id),
    FOREIGN KEY (upload_id) REFERENCES file_upload (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_file_upload_expiration ON file_upload (status, update_time, id);

CREATE TABLE coursework_assignment (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    offering_id BIGINT NOT NULL,
    title VARCHAR(128) NOT NULL,
    requirements TEXT,
    submission_instructions TEXT,
    grading_instructions TEXT,
    due_at_ms BIGINT NOT NULL,
    max_score DECIMAL(9,2) NOT NULL,
    published_at_ms BIGINT,
    KEY idx_coursework_offering (offering_id, published_at_ms, due_at_ms),
    FOREIGN KEY (offering_id) REFERENCES academic_offering (id),
    CHECK (max_score > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE coursework_submission (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    assignment_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    client_request_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    description TEXT,
    submitted_at_ms BIGINT NOT NULL,
    UNIQUE KEY uk_coursework_submission (assignment_id, user_id),
    FOREIGN KEY (assignment_id) REFERENCES coursework_assignment (id),
    FOREIGN KEY (user_id) REFERENCES `user` (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE coursework_submission_file (
    submission_id BIGINT NOT NULL,
    upload_id BIGINT NOT NULL,
    position SMALLINT NOT NULL,
    PRIMARY KEY (submission_id, upload_id),
    UNIQUE KEY uk_coursework_submission_position (submission_id, position),
    FOREIGN KEY (submission_id) REFERENCES coursework_submission (id),
    FOREIGN KEY (upload_id) REFERENCES file_upload (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE coursework_grade (
    submission_id BIGINT NOT NULL PRIMARY KEY,
    score DECIMAL(9,2) NOT NULL,
    comment TEXT,
    published_at_ms BIGINT,
    FOREIGN KEY (submission_id) REFERENCES coursework_submission (id),
    CHECK (score >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE interaction_notification (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    type VARCHAR(32) NOT NULL,
    title VARCHAR(255) NOT NULL,
    offering_id BIGINT NOT NULL,
    assignment_id BIGINT NOT NULL,
    submission_id BIGINT NOT NULL,
    created_at_ms BIGINT NOT NULL,
    read_at_ms BIGINT,
    UNIQUE KEY uk_interaction_notification_event (user_id, type, submission_id),
    KEY idx_interaction_notification_recipient (user_id, read_at_ms, id),
    FOREIGN KEY (user_id) REFERENCES `user` (id),
    FOREIGN KEY (submission_id) REFERENCES coursework_submission (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE coursework_group (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    assignment_id BIGINT NOT NULL,
    name VARCHAR(128) NOT NULL,
    leader_user_id BIGINT,
    UNIQUE KEY uk_coursework_group_name (assignment_id, name),
    UNIQUE KEY uk_coursework_group_assignment (id, assignment_id),
    FOREIGN KEY (assignment_id) REFERENCES coursework_assignment (id),
    FOREIGN KEY (leader_user_id) REFERENCES `user` (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE coursework_group_member (
    group_id BIGINT NOT NULL,
    assignment_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    PRIMARY KEY (group_id, user_id),
    UNIQUE KEY uk_coursework_group_member (assignment_id, user_id),
    FOREIGN KEY (group_id, assignment_id) REFERENCES coursework_group (id, assignment_id),
    FOREIGN KEY (user_id) REFERENCES `user` (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE coursework_group_task (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    group_id BIGINT NOT NULL,
    title VARCHAR(128) NOT NULL,
    assignee_user_id BIGINT NOT NULL,
    status VARCHAR(12) NOT NULL DEFAULT 'PENDING',
    UNIQUE KEY uk_coursework_task_group (id, group_id),
    FOREIGN KEY (group_id, assignee_user_id) REFERENCES coursework_group_member (group_id, user_id),
    CHECK (status IN ('PENDING', 'COMPLETED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE coursework_group_artifact (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    group_id BIGINT NOT NULL,
    task_id BIGINT NOT NULL,
    uploader_user_id BIGINT NOT NULL,
    upload_id BIGINT NOT NULL,
    created_at_ms BIGINT NOT NULL,
    UNIQUE KEY uk_coursework_artifact_upload (upload_id),
    KEY idx_coursework_artifact_group (group_id, id),
    FOREIGN KEY (task_id, group_id) REFERENCES coursework_group_task (id, group_id),
    FOREIGN KEY (group_id, uploader_user_id) REFERENCES coursework_group_member (group_id, user_id),
    FOREIGN KEY (upload_id) REFERENCES file_upload (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE coursework_assignment
    ADD COLUMN type VARCHAR(16) NOT NULL DEFAULT 'INDIVIDUAL' AFTER offering_id,
    ADD CHECK (type IN ('INDIVIDUAL', 'GROUP'));

ALTER TABLE coursework_submission
    ADD COLUMN group_id BIGINT NULL AFTER user_id,
    ADD UNIQUE KEY uk_coursework_group_submission (assignment_id, group_id),
    ADD FOREIGN KEY (group_id, assignment_id) REFERENCES coursework_group (id, assignment_id);

CREATE TABLE learning_plan (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(128) NOT NULL,
    plan_date DATE NOT NULL,
    estimated_minutes SMALLINT NOT NULL,
    KEY idx_learning_plan_date (user_id, plan_date, id),
    FOREIGN KEY (user_id) REFERENCES `user` (id),
    CHECK (estimated_minutes BETWEEN 1 AND 1440)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE learning_capacity (
    user_id BIGINT NOT NULL PRIMARY KEY,
    weekday_minutes SMALLINT NOT NULL,
    weekend_minutes SMALLINT NOT NULL,
    FOREIGN KEY (user_id) REFERENCES `user` (id),
    CHECK (weekday_minutes BETWEEN 0 AND 1440 AND weekend_minutes BETWEEN 0 AND 1440)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE learning_todo (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    content VARCHAR(512) NOT NULL,
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    created_at_ms BIGINT NOT NULL,
    KEY idx_learning_todo_user (user_id, completed, id),
    FOREIGN KEY (user_id) REFERENCES `user` (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE learning_notebook (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    offering_id BIGINT NOT NULL,
    UNIQUE KEY uk_learning_notebook (user_id, offering_id),
    FOREIGN KEY (offering_id, user_id) REFERENCES academic_enrollment (offering_id, user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE learning_note (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    notebook_id BIGINT NOT NULL,
    title VARCHAR(128) NOT NULL,
    content MEDIUMTEXT NOT NULL,
    starred BOOLEAN NOT NULL DEFAULT FALSE,
    version BIGINT NOT NULL DEFAULT 1,
    updated_at_ms BIGINT NOT NULL,
    KEY idx_learning_note_directory (notebook_id, starred, updated_at_ms, id),
    FOREIGN KEY (notebook_id) REFERENCES learning_notebook (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE interaction_question (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    offering_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    title VARCHAR(128) NOT NULL,
    description TEXT NOT NULL,
    reply TEXT,
    replied_by BIGINT,
    created_at_ms BIGINT NOT NULL,
    replied_at_ms BIGINT,
    KEY idx_interaction_question_offering (offering_id, id),
    FOREIGN KEY (offering_id, user_id) REFERENCES academic_enrollment (offering_id, user_id),
    FOREIGN KEY (replied_by) REFERENCES `user` (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE interaction_faq (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    offering_id BIGINT NOT NULL,
    title VARCHAR(128) NOT NULL,
    answer TEXT NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    KEY idx_interaction_faq_order (offering_id, sort_order, id),
    FOREIGN KEY (offering_id) REFERENCES academic_offering (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE interaction_forum_category (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    school_id BIGINT NOT NULL,
    name VARCHAR(128) NOT NULL,
    UNIQUE KEY uk_interaction_category_name (school_id, name),
    FOREIGN KEY (school_id) REFERENCES school (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE interaction_forum_post (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    category_id BIGINT NOT NULL,
    author_user_id BIGINT NOT NULL,
    title VARCHAR(128) NOT NULL,
    content MEDIUMTEXT NOT NULL,
    created_at_ms BIGINT NOT NULL,
    KEY idx_interaction_post_category (category_id, id),
    FOREIGN KEY (category_id) REFERENCES interaction_forum_category (id),
    FOREIGN KEY (author_user_id) REFERENCES `user` (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE interaction_notification
    MODIFY assignment_id BIGINT NULL,
    MODIFY submission_id BIGINT NULL,
    ADD COLUMN question_id BIGINT NULL,
    ADD UNIQUE KEY uk_interaction_question_notification (user_id, type, question_id),
    ADD FOREIGN KEY (question_id) REFERENCES interaction_question (id);

ALTER TABLE `user`
    ADD COLUMN email VARCHAR(254) NULL COMMENT '已验证邮箱，统一小写',
    ADD COLUMN email_verified_at DATETIME NULL,
    ADD COLUMN last_login_at DATETIME NULL,
    ADD COLUMN password_changed_at DATETIME NULL,
    ADD UNIQUE KEY uk_user_school_email (school_id, email),
    ADD CONSTRAINT ck_user_verified_email CHECK (
        (email IS NULL AND email_verified_at IS NULL) OR
        (email IS NOT NULL AND email_verified_at IS NOT NULL)
    );

CREATE TABLE user_profile (
    user_id BIGINT NOT NULL PRIMARY KEY,
    nickname VARCHAR(32) NULL,
    avatar_upload_id BIGINT NULL,
    bio VARCHAR(255) NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES `user` (id),
    FOREIGN KEY (avatar_upload_id) REFERENCES file_upload (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE registration_invitation (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    school_id BIGINT NOT NULL,
    stid VARCHAR(64) NOT NULL,
    name VARCHAR(64) NOT NULL,
    role TINYINT NOT NULL COMMENT '2 教师，3 学生',
    clazz_id BIGINT NULL,
    email VARCHAR(254) NOT NULL,
    status TINYINT NOT NULL DEFAULT 0 COMMENT '0 待注册，1 已注册，2 已撤销',
    created_by BIGINT NOT NULL,
    user_id BIGINT NULL,
    expires_at DATETIME NOT NULL,
    registered_at DATETIME NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_invitation_school_stid (school_id, stid),
    UNIQUE KEY uk_invitation_user (user_id),
    KEY idx_invitation_status (school_id, status, expires_at),
    FOREIGN KEY (school_id) REFERENCES school (id),
    FOREIGN KEY (clazz_id) REFERENCES clazz (id),
    FOREIGN KEY (created_by) REFERENCES `user` (id),
    FOREIGN KEY (user_id) REFERENCES `user` (id),
    CHECK ((role = 2 AND clazz_id IS NULL) OR (role = 3 AND clazz_id IS NOT NULL)),
    CHECK ((status = 1 AND user_id IS NOT NULL AND registered_at IS NOT NULL)
        OR (status IN (0, 2) AND user_id IS NULL AND registered_at IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE user_security_log (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    school_id BIGINT NULL,
    user_id BIGINT NULL COMMENT '目标账号，无法识别时为空',
    operator_id BIGINT NULL,
    action VARCHAR(64) NOT NULL,
    result TINYINT NOT NULL COMMENT '0 失败，1 成功',
    ip_address VARCHAR(45) NULL,
    user_agent VARCHAR(512) NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_security_school_time (school_id, create_time),
    KEY idx_security_user_time (user_id, create_time),
    FOREIGN KEY (school_id) REFERENCES school (id),
    FOREIGN KEY (user_id) REFERENCES `user` (id),
    FOREIGN KEY (operator_id) REFERENCES `user` (id),
    CHECK (result IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Super-admin dashboard query indexes (migration 008).
CREATE INDEX idx_statistics_user_created ON `user` (create_time);
CREATE INDEX idx_statistics_user_school_created ON `user` (school_id, create_time);
CREATE INDEX idx_statistics_assignment_published ON coursework_assignment (published_at_ms);
CREATE INDEX idx_statistics_submission_created ON coursework_submission (submitted_at_ms);
CREATE INDEX idx_statistics_ai_created ON ai_turn (created_at_ms);
CREATE INDEX idx_statistics_upload_owner ON file_upload (user_id, status, asset_id);
