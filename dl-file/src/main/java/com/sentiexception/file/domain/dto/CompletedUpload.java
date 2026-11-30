package com.sentiexception.file.domain.dto;

import java.time.LocalDateTime;

public record CompletedUpload(long id, int status, LocalDateTime deleteTime) {

    public boolean deleted() {
        return status == 2 || deleteTime != null;
    }
}
