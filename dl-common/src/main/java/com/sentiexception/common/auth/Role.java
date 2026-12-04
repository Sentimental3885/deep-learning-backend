package com.sentiexception.common.auth;

public enum Role {
    SUPER_ADMIN(0), SCHOOL_ADMIN(1), TEACHER(2), STUDENT(3);

    private final int code;

    Role(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static Role fromCode(int code) {
        return switch (code) {
            case 0 -> SUPER_ADMIN;
            case 1 -> SCHOOL_ADMIN;
            case 2 -> TEACHER;
            case 3 -> STUDENT;
            default -> throw new IllegalArgumentException("Invalid role: " + code);
        };
    }
}
