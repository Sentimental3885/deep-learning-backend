package com.sentiexception.academic.mapper;

import com.sentiexception.academic.domain.dto.JoinCodeDTO;
import com.sentiexception.academic.domain.query.JoinTarget;
import com.sentiexception.academic.domain.vo.EnrolledStudentVO;
import com.sentiexception.framework.auth.LoginPrincipal;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class EnrollmentMapper {

    private static final String STUDENTS_SCOPE = """
                 FROM academic_enrollment e JOIN student s ON e.user_id = s.user_id
                 JOIN `user` u ON u.id = e.user_id WHERE e.offering_id = :id AND (s.name LIKE :match OR u.stid LIKE :match)
                """;
    private final JdbcClient db;

    public Optional<String> findJoinCode(long offeringId) {
        return db.sql("SELECT join_code FROM academic_offering WHERE id = :id")
                .param("id", offeringId).query(String.class).optional();
    }

    public int updateJoinCode(String code, JoinCodeDTO input, Long expiry, long offeringId) {
        return db.sql("""
                UPDATE academic_offering SET join_code = :code, join_code_enabled = :enabled,
                       join_code_expires_ms = :expiry WHERE id = :id
                """).param("code", code).param("enabled", input.enabled()).param("expiry", expiry)
                .param("id", offeringId).update();
    }

    public Optional<JoinTarget> findJoinTarget(String code, LoginPrincipal actor) {
        return db.sql("""
                SELECT o.id, o.term_id AS termId, o.join_code_enabled AS enabled, o.join_code_expires_ms AS expiresMs
                FROM academic_offering o JOIN academic_term t ON t.id = o.term_id
                WHERE o.join_code = :code AND t.school_id = :school FOR UPDATE
                """).param("code", code).param("school", actor.schoolId()).query(JoinTarget.class).optional();
    }

    public Optional<Long> findEnrollment(JoinTarget offering, LoginPrincipal actor) {
        return db.sql("""
                SELECT enrolled_at_ms FROM academic_enrollment WHERE offering_id = :offering AND user_id = :user
                """).param("offering", offering.id()).param("user", actor.userId()).query(Long.class).optional();
    }

    public int enroll(JoinTarget offering, LoginPrincipal actor, long now) {
        return db.sql("""
                    INSERT INTO academic_enrollment (offering_id, user_id, enrolled_at_ms) VALUES (:offering, :user, :now)
                    """).param("offering", offering.id()).param("user", actor.userId()).param("now", now).update();
    }

    public Long countStudents(long offeringId, String match) {
        return db.sql("SELECT COUNT(*)" + STUDENTS_SCOPE).param("id", offeringId).param("match", match)
                .query(Long.class).single();
    }

    public List<EnrolledStudentVO> findStudents(long offeringId, String match, int size, long offset) {
        return db.sql("SELECT e.user_id AS userId, u.stid, s.name" + STUDENTS_SCOPE
                        + " ORDER BY e.user_id LIMIT :size OFFSET :offset")
                .param("id", offeringId).param("match", match).param("size", size).param("offset", offset)
                .query(EnrolledStudentVO.class).list();
    }

    private static String offeringScope(boolean student) {
        String relation = student ? "academic_enrollment" : "academic_offering_teacher";
        return " FROM " + relation + """
                 r JOIN academic_offering o ON o.id = r.offering_id JOIN academic_term t ON t.id = o.term_id
                 WHERE r.user_id = :user AND t.school_id = :school AND (:term IS NULL OR o.term_id = :term)
                """;
    }

    public Long countMyOfferings(boolean student, LoginPrincipal actor, Long termId) {
        return db.sql("SELECT COUNT(*)" + offeringScope(student)).param("user", actor.userId()).param("school", actor.schoolId())
                .param("term", termId).query(Long.class).single();
    }

    public List<Long> findMyOfferingIds(boolean student, LoginPrincipal actor, Long termId, int size, long offset) {
        return db.sql("SELECT o.id" + offeringScope(student) + " ORDER BY t.start_date DESC, o.id DESC LIMIT :size OFFSET :offset")
                .param("user", actor.userId()).param("school", actor.schoolId()).param("term", termId)
                .param("size", size).param("offset", offset).query(Long.class).list();
    }
}
