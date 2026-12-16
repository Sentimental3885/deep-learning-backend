package com.sentiexception.file.domain.po;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

@Getter
@RequiredArgsConstructor
public class NewUploadPO {

    @Setter
    private Long id;
    private final long userId;
    private final long assetId;
    private final String originalFilename;
    private final String sessionId;
}
