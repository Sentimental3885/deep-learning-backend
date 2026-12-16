package com.sentiexception.interaction.mapper;

import com.sentiexception.common.result.GeneratedKey;
import com.sentiexception.framework.context.LoginPrincipal;
import com.sentiexception.interaction.domain.dto.PostDTO;
import com.sentiexception.interaction.domain.query.PostRow;
import com.sentiexception.interaction.domain.query.PostSummaryRow;
import com.sentiexception.interaction.domain.vo.CategoryVO;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ForumMapper {

    List<CategoryVO> findCategories(@Param("schoolId") long schoolId);

    int insertCategoryWithKey(
            @Param("name") String name,
            @Param("schoolId") long schoolId,
            @Param("key") GeneratedKey key);

    default long insertCategory(String name, long schoolId) {
        var key = new GeneratedKey();
        insertCategoryWithKey(name, schoolId, key);
        return key.getId();
    }

    Optional<Long> findCategory(@Param("input") PostDTO input, @Param("actor") LoginPrincipal actor);

    int insertPostWithKey(
            @Param("input") PostDTO input,
            @Param("actor") LoginPrincipal actor,
            @Param("title") String title,
            @Param("content") String content,
            @Param("now") long now,
            @Param("key") GeneratedKey key);

    default long insertPost(PostDTO input, LoginPrincipal actor, String title, String content, long now) {
        var key = new GeneratedKey();
        insertPostWithKey(input, actor, title, content, now, key);
        return key.getId();
    }

    Optional<PostRow> findPost(@Param("postId") long postId, @Param("schoolId") long schoolId);

    Long countPosts(@Param("schoolId") long schoolId, @Param("categoryId") Long categoryId);

    List<PostSummaryRow> findPosts(
            @Param("schoolId") long schoolId,
            @Param("categoryId") Long categoryId,
            @Param("size") int size,
            @Param("offset") long offset);
}
