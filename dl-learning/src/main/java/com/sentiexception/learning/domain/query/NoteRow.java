package com.sentiexception.learning.domain.query;

import com.sentiexception.learning.domain.vo.NoteVO;
import java.time.Instant;

public record NoteRow(long id, String title, String content, boolean starred, long version, long updatedAtMs) {
    public NoteVO view() {
        return new NoteVO(id, title, content, starred, version, Instant.ofEpochMilli(updatedAtMs));
    }
}
