package com.sentiexception.learning;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.auth.CurrentUser;
import com.sentiexception.framework.auth.RequireRole;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;

@RestController
class LearningSearchController {
    private static final String ENROLLED = """
             FROM academic_enrollment e JOIN academic_offering o ON o.id = e.offering_id
             JOIN academic_term t ON t.id = o.term_id AND t.school_id = :school
            """;
    private static final String COURSES = """
            SELECT 'COURSE' AS type, o.id AS id, c.name AS title, o.id AS offeringId, NULL AS assignmentId
            """ + ENROLLED + """
             JOIN academic_course c ON c.id = o.course_id
             WHERE e.user_id = :user AND (c.name LIKE :keyword ESCAPE '!' OR c.code LIKE :keyword ESCAPE '!')
            """;
    private static final String ASSIGNMENTS = """
            SELECT 'ASSIGNMENT' AS type, a.id AS id, a.title, o.id AS offeringId, a.id AS assignmentId
            """ + ENROLLED + """
             JOIN coursework_assignment a ON a.offering_id = o.id
             WHERE e.user_id = :user AND a.published_at_ms IS NOT NULL AND a.title LIKE :keyword ESCAPE '!'
            """;
    private final JdbcClient db;

    LearningSearchController(JdbcClient db) {
        this.db = db;
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/api/search")
    Result<Page<Hit>> search(@RequestParam String q, @RequestParam(required = false) Kind type,
                             @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        long offset = Page.offset(page, size);
        var actor = CurrentUser.require();
        String keyword = "%" + LearningCenterController.checkedText(q, 128)
                .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        String selected = type == null ? COURSES + " UNION ALL " + ASSIGNMENTS : type == Kind.COURSE ? COURSES : ASSIGNMENTS;
        String from = " FROM (" + selected + ") hits";
        long total = db.sql("SELECT COUNT(*)" + from).param("school", actor.schoolId()).param("user", actor.userId())
                .param("keyword", keyword).query(Long.class).single();
        var items = db.sql("SELECT *" + from + " ORDER BY type, id DESC LIMIT :size OFFSET :offset")
                .param("school", actor.schoolId()).param("user", actor.userId()).param("keyword", keyword)
                .param("size", size).param("offset", offset).query(Hit.class).list();
        return Result.success(new Page<>(items, total, page, size));
    }

    enum Kind { COURSE, ASSIGNMENT }
    record Hit(Kind type, long id, String title, long offeringId, Long assignmentId) {}
}
