package com.sentiexception.file.domain.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

@Getter
@RequiredArgsConstructor
public class NewUpload {

    @Setter
    private Long id;
    private final long userId;
    private final long assetId;
    private final String originalFilename;
    private final String sessionId;
}
