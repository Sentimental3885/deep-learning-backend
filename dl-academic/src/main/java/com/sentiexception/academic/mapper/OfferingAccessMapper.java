package com.sentiexception.academic.mapper;

import com.sentiexception.academic.domain.vo.OfferingVO;
import com.sentiexception.common.auth.Role;
import com.sentiexception.framework.auth.LoginPrincipal;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class OfferingAccessMapper {

    private static final String FIND_OFFERING_SCOPE = """
                SELECT o.id, t.school_id AS schoolId, o.term_id AS termId, o.course_id AS courseId,
                       c.name AS courseName, t.name AS termName
                FROM academic_offering o JOIN academic_term t ON o.term_id = t.id
                JOIN academic_course c ON o.course_id = c.id
                WHERE o.id = :id AND (:allSchools OR t.school_id = :schoolId)
                """;
    private final JdbcClient db;

    public Optional<Long> findRelation(String relation, long offeringId, long userId) {
        return db.sql("SELECT offering_id FROM " + relation + " WHERE offering_id = :offering AND user_id = :user")
                .param("offering", offeringId).param("user", userId).query(Long.class).optional();
    }

    public Optional<OfferingVO> findOffering(boolean lock, long offeringId, LoginPrincipal actor) {
        return db.sql(FIND_OFFERING_SCOPE + (lock ? " FOR UPDATE" : ""))
                .param("id", offeringId).param("allSchools", actor.role() == Role.SUPER_ADMIN)
                .param("schoolId", actor.schoolId()).query(OfferingVO.class).optional();
    }
}
