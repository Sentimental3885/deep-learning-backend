package com.sentiexception.file.domain.query;

import com.sentiexception.file.domain.vo.AttachmentVO;

public record StoredFile(long uploadId, String filename, String mimeType, long fileSize, String objectKey) {
    public AttachmentVO attachment() {
        return new AttachmentVO(uploadId, filename, mimeType, fileSize);
    }
}
