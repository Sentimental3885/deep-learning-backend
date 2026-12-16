package com.sentiexception.learning.controller;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.annotation.RequireRole;
import com.sentiexception.learning.domain.vo.HomeVO;
import com.sentiexception.learning.service.LearningHomeService;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/learning")
@RequiredArgsConstructor
public class LearningHomeController {
    private final LearningHomeService service;

    @RequireRole(Role.STUDENT)
    @GetMapping("/home")
    public Result<HomeVO> home(@RequestParam(required = false) LocalDate weekStart) {
        return Result.success(service.home(weekStart));
    }
}
