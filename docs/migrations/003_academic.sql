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
