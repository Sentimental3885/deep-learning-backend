package com.sentiexception.file.domain.model;

public final class DefaultAvatar {
    // Reserved for reads only. Never persist this value as a file_upload foreign key.
    public static final long ID = -1L;

    private DefaultAvatar() {}

    public static long resolve(Long uploadId) {
        return uploadId == null ? ID : uploadId;
    }
}
