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
