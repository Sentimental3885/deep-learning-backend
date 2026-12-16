package com.sentiexception.interaction.service;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.framework.context.CurrentUser;
import com.sentiexception.interaction.domain.dto.CategoryDTO;
import com.sentiexception.interaction.domain.dto.PostDTO;
import com.sentiexception.interaction.domain.query.PostRow;
import com.sentiexception.interaction.domain.query.PostSummaryRow;
import com.sentiexception.interaction.domain.vo.CategoryVO;
import com.sentiexception.interaction.domain.vo.PostSummaryVO;
import com.sentiexception.interaction.domain.vo.PostVO;
import com.sentiexception.interaction.mapper.ForumMapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ForumService {
    private final ForumMapper mapper;

    public List<CategoryVO> categories() {
        return mapper.findCategories(CurrentUser.require().schoolId());
    }

    public CategoryVO createCategory(CategoryDTO input) {
        String name = CourseDiscussionService.requireText(input.name(), 128);
        try {
            long id = mapper.insertCategory(name, CurrentUser.require().schoolId());
            return new CategoryVO(id, name);
        } catch (DuplicateKeyException exception) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "论坛分类名称已存在");
        }
    }

    public Page<PostSummaryVO> posts(Long categoryId, int page, int size) {
        long offset = Page.offset(page, size);
        long school = CurrentUser.require().schoolId();
        long total = mapper.countPosts(school, categoryId);
        var posts = mapper.findPosts(school, categoryId, size, offset).stream().map(PostSummaryRow::view).toList();
        return new Page<>(posts, total, page, size);
    }

    public PostVO create(PostDTO input) {
        var actor = CurrentUser.require();
        mapper.findCategory(input, actor)
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
        long id = mapper.insertPost(input, actor, CourseDiscussionService.requireText(input.title(), 128), CourseDiscussionService.requireText(input.content(), 50000), System.currentTimeMillis());
        return get(id);
    }

    public PostVO get(long postId) {
        return mapper.findPost(postId, CurrentUser.require().schoolId()).map(PostRow::view)
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }
}
