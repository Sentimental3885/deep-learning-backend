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
