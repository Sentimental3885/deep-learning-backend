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
