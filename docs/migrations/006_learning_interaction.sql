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
