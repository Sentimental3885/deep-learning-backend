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
