package com.sentiexception.learning.domain.vo;

import java.util.List;

public record TodoPageVO(List<TodoVO> items, long total, int page, int size, long incompleteCount) {}
