package com.sentiexception.interaction.mapper;

import com.sentiexception.framework.auth.LoginPrincipal;
import com.sentiexception.framework.jdbc.GeneratedIds;
import com.sentiexception.interaction.domain.dto.PostDTO;
import com.sentiexception.interaction.domain.vo.CategoryVO;
import com.sentiexception.interaction.domain.vo.PostSummaryVO;
import com.sentiexception.interaction.domain.vo.PostVO;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ForumMapper {
    private static final String POST_SCOPE = """
             FROM interaction_forum_post p JOIN interaction_forum_category c ON c.id = p.category_id
             WHERE c.school_id = :school
            """;
    private static final String POST_FIELDS = """
            p.id, p.title, p.category_id AS categoryId, c.name AS categoryName, p.author_user_id AS authorUserId,
            p.created_at_ms
            """;
    private static final String CATEGORY_FILTER = POST_SCOPE + " AND (:category IS NULL OR p.category_id = :category)";
    private final JdbcClient db;

    public List<CategoryVO> findCategories(long schoolId) {
        return db.sql("SELECT id, name FROM interaction_forum_category WHERE school_id = :school ORDER BY id")
                .param("school", schoolId).query(CategoryVO.class).list();
    }

    public long insertCategory(String name, long schoolId) {
        return GeneratedIds.insert(db.sql("""
                    INSERT INTO interaction_forum_category (school_id, name) VALUES (:school, :name)
                    """).param("school", schoolId).param("name", name));
    }

    public Optional<Long> findCategory(PostDTO input, LoginPrincipal actor) {
        return db.sql("SELECT id FROM interaction_forum_category WHERE id = :id AND school_id = :school")
                .param("id", input.categoryId()).param("school", actor.schoolId()).query(Long.class).optional();
    }

    public long insertPost(PostDTO input, LoginPrincipal actor, String title, String content) {
        return GeneratedIds.insert(db.sql("""
                INSERT INTO interaction_forum_post (category_id, author_user_id, title, content, created_at_ms)
                VALUES (:category, :user, :title, :content, :now)
                """).param("category", input.categoryId()).param("user", actor.userId())
                .param("title", title)
                .param("content", content)
                .param("now", System.currentTimeMillis()));
    }

    public Optional<PostVO> findPost(long postId, long schoolId) {
        return db.sql("SELECT " + POST_FIELDS + ", p.content" + POST_SCOPE + " AND p.id = :id")
                .param("school", schoolId).param("id", postId)
                .query((row, index) -> new PostVO(row.getLong("id"), row.getString("title"), row.getString("content"),
                        row.getLong("categoryId"), row.getString("categoryName"), row.getLong("authorUserId"),
                        Instant.ofEpochMilli(row.getLong("created_at_ms")))).optional();
    }

    public Long countPosts(long school, Long categoryId) {
        return db.sql("SELECT COUNT(*)" + CATEGORY_FILTER).param("school", school).param("category", categoryId)
                .query(Long.class).single();
    }

    public List<PostSummaryVO> findPosts(long school, Long categoryId, int size, long offset) {
        return db.sql("SELECT " + POST_FIELDS + CATEGORY_FILTER + " ORDER BY p.id DESC LIMIT :size OFFSET :offset")
                .param("school", school).param("category", categoryId).param("size", size).param("offset", offset)
                .query((row, index) -> new PostSummaryVO(row.getLong("id"), row.getString("title"),
                        row.getLong("categoryId"), row.getString("categoryName"), row.getLong("authorUserId"),
                        Instant.ofEpochMilli(row.getLong("created_at_ms")))).list();
    }
}
