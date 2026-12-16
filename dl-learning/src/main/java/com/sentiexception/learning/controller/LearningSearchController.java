package com.sentiexception.learning.controller;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.annotation.RequireRole;
import com.sentiexception.learning.domain.enums.SearchType;
import com.sentiexception.learning.domain.vo.SearchHitVO;
import com.sentiexception.learning.service.LearningSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class LearningSearchController {
    private final LearningSearchService service;

    @RequireRole(Role.STUDENT)
    @GetMapping("/api/search")
    public Result<Page<SearchHitVO>> search(@RequestParam String q, @RequestParam(required = false) SearchType type,
                                            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        return Result.success(service.search(q, type, page, size));
    }
}
