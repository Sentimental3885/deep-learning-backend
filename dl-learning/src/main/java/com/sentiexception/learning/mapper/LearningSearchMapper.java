package com.sentiexception.learning.mapper;

import com.sentiexception.framework.auth.LoginPrincipal;
import com.sentiexception.learning.domain.enums.SearchType;
import com.sentiexception.learning.domain.vo.SearchHitVO;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class LearningSearchMapper {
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

    private static String searchScope(SearchType type) {
        String selected = type == null ? COURSES + " UNION ALL " + ASSIGNMENTS : type == SearchType.COURSE ? COURSES : ASSIGNMENTS;
        return " FROM (" + selected + ") hits";
    }

    public Long countHits(SearchType type, LoginPrincipal actor, String keyword) {
        return db.sql("SELECT COUNT(*)" + searchScope(type)).param("school", actor.schoolId()).param("user", actor.userId())
                .param("keyword", keyword).query(Long.class).single();
    }

    public List<SearchHitVO> findHits(SearchType type, LoginPrincipal actor, String keyword, int size, long offset) {
        return db.sql("SELECT *" + searchScope(type) + " ORDER BY type, id DESC LIMIT :size OFFSET :offset")
                .param("school", actor.schoolId()).param("user", actor.userId()).param("keyword", keyword)
                .param("size", size).param("offset", offset).query(SearchHitVO.class).list();
    }
}
