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
