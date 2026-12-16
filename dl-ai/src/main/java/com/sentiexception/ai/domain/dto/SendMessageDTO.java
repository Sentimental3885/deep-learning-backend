package com.sentiexception.ai.domain.dto;

import java.util.UUID;

public record SendMessageDTO(UUID clientRequestId, String content) {
}
