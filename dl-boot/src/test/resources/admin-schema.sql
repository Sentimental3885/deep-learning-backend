CREATE TABLE school (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    school_name VARCHAR(128) NOT NULL UNIQUE
);
CREATE TABLE `user` (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    school_id BIGINT NOT NULL,
    stid VARCHAR(64) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    email VARCHAR(254),
    role TINYINT NOT NULL,
    status TINYINT NOT NULL DEFAULT 0,
    auth_version BIGINT NOT NULL DEFAULT 1,
    must_change_password TINYINT NOT NULL,
    UNIQUE (school_id, stid)
);

CREATE TABLE student (user_id BIGINT PRIMARY KEY, name VARCHAR(64), clazz_id BIGINT);
CREATE TABLE teacher (user_id BIGINT PRIMARY KEY, name VARCHAR(64));
CREATE TABLE user_profile (user_id BIGINT PRIMARY KEY, nickname VARCHAR(32), avatar_upload_id BIGINT, bio VARCHAR(255));
CREATE TABLE major (id BIGINT PRIMARY KEY, school_id BIGINT, name VARCHAR(64));
CREATE TABLE clazz (id BIGINT PRIMARY KEY, school_id BIGINT, major_id BIGINT, name VARCHAR(64));
