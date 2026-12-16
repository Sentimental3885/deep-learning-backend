package com.sentiexception.ai.domain.vo;

import java.util.List;

public record CursorPageVO<T>(List<T> items, Long nextBeforeId) {
}
