ALTER TABLE `user`
    ADD COLUMN auth_version BIGINT NOT NULL DEFAULT 0 COMMENT '账户认证版本号' AFTER status,
    ADD COLUMN must_change_password TINYINT NOT NULL DEFAULT 0 COMMENT '是否必须修改密码' AFTER auth_version,
    ADD CHECK (must_change_password IN (0, 1));
