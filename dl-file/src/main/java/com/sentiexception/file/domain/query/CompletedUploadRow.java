package com.sentiexception.file.domain.query;

import java.time.LocalDateTime;

public record CompletedUploadRow(long id, int status, LocalDateTime deleteTime) {

    public boolean deleted() {
        return status == 2 || deleteTime != null;
    }
}
