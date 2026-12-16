package com.sentiexception.learning.service;

import com.sentiexception.common.result.Page;
import com.sentiexception.framework.context.CurrentUser;
import com.sentiexception.learning.domain.enums.SearchType;
import com.sentiexception.learning.domain.vo.SearchHitVO;
import com.sentiexception.learning.mapper.LearningSearchMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LearningSearchService {
    private final LearningSearchMapper mapper;

    public Page<SearchHitVO> search(String q, SearchType type, int page, int size) {
        long offset = Page.offset(page, size);
        var actor = CurrentUser.require();
        String keyword = "%" + LearningPlanService.checkedText(q, 128)
                .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        long total = mapper.countHits(type, actor, keyword);
        var items = mapper.findHits(type, actor, keyword, size, offset);
        return new Page<>(items, total, page, size);
    }
}
