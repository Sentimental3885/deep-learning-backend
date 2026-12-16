package com.sentiexception.interaction.controller;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.annotation.RequireRole;
import com.sentiexception.interaction.domain.dto.CategoryDTO;
import com.sentiexception.interaction.domain.dto.PostDTO;
import com.sentiexception.interaction.domain.vo.CategoryVO;
import com.sentiexception.interaction.domain.vo.PostSummaryVO;
import com.sentiexception.interaction.domain.vo.PostVO;
import com.sentiexception.interaction.service.ForumService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/forum")
@RequiredArgsConstructor
public class ForumController {
    private final ForumService service;

    @GetMapping("/categories")
    public Result<List<CategoryVO>> categories() {
        return Result.success(service.categories());
    }

    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @PostMapping("/categories")
    public Result<CategoryVO> createCategory(@RequestBody CategoryDTO input) {
        return Result.success(service.createCategory(input));
    }

    @GetMapping("/posts")
    public Result<Page<PostSummaryVO>> posts(@RequestParam(required = false) Long categoryId,
                                             @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        return Result.success(service.posts(categoryId, page, size));
    }

    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @PostMapping("/posts")
    public Result<PostVO> create(@RequestBody PostDTO input) {
        return Result.success(service.create(input));
    }

    @GetMapping("/posts/{postId}")
    public Result<PostVO> get(@PathVariable long postId) {
        return Result.success(service.get(postId));
    }
}
