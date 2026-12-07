package com.sentiexception.interaction;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.auth.CurrentUser;
import com.sentiexception.framework.auth.RequireRole;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/forum")
class ForumController {
    private static final String POST_SCOPE = """
             FROM interaction_forum_post p JOIN interaction_forum_category c ON c.id = p.category_id
             WHERE c.school_id = :school
            """;
    private static final String POST_FIELDS = """
            p.id, p.title, p.category_id AS categoryId, c.name AS categoryName, p.author_user_id AS authorUserId,
            p.created_at_ms
            """;
    private final JdbcClient db;

    ForumController(JdbcClient db) {
        this.db = db;
    }

    @GetMapping("/categories")
    Result<List<Category>> categories() {
        return Result.success(db.sql("SELECT id, name FROM interaction_forum_category WHERE school_id = :school ORDER BY id")
                .param("school", CurrentUser.require().schoolId()).query(Category.class).list());
    }

    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @PostMapping("/categories")
    Result<Category> createCategory(@RequestBody CategoryInput input) {
        String name = CourseDiscussionController.requireText(input.name(), 128);
        try {
            long id = CourseDiscussionController.insert(db.sql("""
                    INSERT INTO interaction_forum_category (school_id, name) VALUES (:school, :name)
                    """).param("school", CurrentUser.require().schoolId()).param("name", name));
            return Result.success(new Category(id, name));
        } catch (DuplicateKeyException exception) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "论坛分类名称已存在");
        }
    }

    @GetMapping("/posts")
    Result<Page<PostSummary>> posts(@RequestParam(required = false) Long categoryId,
                                    @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        long offset = Page.offset(page, size);
        long school = CurrentUser.require().schoolId();
        String scope = POST_SCOPE + " AND (:category IS NULL OR p.category_id = :category)";
        long total = db.sql("SELECT COUNT(*)" + scope).param("school", school).param("category", categoryId)
                .query(Long.class).single();
        var posts = db.sql("SELECT " + POST_FIELDS + scope + " ORDER BY p.id DESC LIMIT :size OFFSET :offset")
                .param("school", school).param("category", categoryId).param("size", size).param("offset", offset)
                .query((row, index) -> new PostSummary(row.getLong("id"), row.getString("title"),
                        row.getLong("categoryId"), row.getString("categoryName"), row.getLong("authorUserId"),
                        Instant.ofEpochMilli(row.getLong("created_at_ms")))).list();
        return Result.success(new Page<>(posts, total, page, size));
    }

    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @PostMapping("/posts")
    Result<Post> create(@RequestBody PostInput input) {
        var actor = CurrentUser.require();
        db.sql("SELECT id FROM interaction_forum_category WHERE id = :id AND school_id = :school")
                .param("id", input.categoryId()).param("school", actor.schoolId()).query(Long.class).optional()
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
        long id = CourseDiscussionController.insert(db.sql("""
                INSERT INTO interaction_forum_post (category_id, author_user_id, title, content, created_at_ms)
                VALUES (:category, :user, :title, :content, :now)
                """).param("category", input.categoryId()).param("user", actor.userId())
                .param("title", CourseDiscussionController.requireText(input.title(), 128))
                .param("content", CourseDiscussionController.requireText(input.content(), 50000))
                .param("now", System.currentTimeMillis()));
        return get(id);
    }

    @GetMapping("/posts/{postId}")
    Result<Post> get(@PathVariable long postId) {
        return Result.success(db.sql("SELECT " + POST_FIELDS + ", p.content" + POST_SCOPE + " AND p.id = :id")
                .param("school", CurrentUser.require().schoolId()).param("id", postId)
                .query((row, index) -> new Post(row.getLong("id"), row.getString("title"), row.getString("content"),
                        row.getLong("categoryId"), row.getString("categoryName"), row.getLong("authorUserId"),
                        Instant.ofEpochMilli(row.getLong("created_at_ms")))).optional()
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND)));
    }

    record Category(long id, String name) {}
    record CategoryInput(String name) {}
    record PostInput(long categoryId, String title, String content) {}
    record PostSummary(long id, String title, long categoryId, String categoryName, long authorUserId, Instant createdAt) {}
    record Post(long id, String title, String content, long categoryId, String categoryName, long authorUserId,
                Instant createdAt) {}
}
