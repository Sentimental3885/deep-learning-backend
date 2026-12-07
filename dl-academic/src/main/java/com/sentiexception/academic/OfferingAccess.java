package com.sentiexception.academic;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.framework.auth.LoginPrincipal;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

@Service
public class OfferingAccess {
    private final JdbcClient db;

    OfferingAccess(JdbcClient db) {
        this.db = db;
    }

    public Offering requireMember(LoginPrincipal actor, long offeringId) {
        Offering offering = requireSchool(actor, offeringId, false);
        switch (actor.role()) {
            case STUDENT -> requireRelation("academic_enrollment", offeringId, actor.userId());
            case TEACHER -> requireRelation("academic_offering_teacher", offeringId, actor.userId());
            case SCHOOL_ADMIN, SUPER_ADMIN -> { }
        }
        return offering;
    }

    public Offering requireTeacher(LoginPrincipal actor, long offeringId) {
        if (actor.role() != Role.TEACHER) {
            throw new BizException(BizCode.FORBIDDEN);
        }
        return requireMember(actor, offeringId);
    }

    public Offering requireManager(LoginPrincipal actor, long offeringId, boolean lock) {
        if (actor.role() == Role.STUDENT) {
            throw new BizException(BizCode.FORBIDDEN);
        }
        Offering offering = requireSchool(actor, offeringId, lock);
        if (actor.role() == Role.TEACHER) {
            requireRelation("academic_offering_teacher", offeringId, actor.userId());
        }
        return offering;
    }

    public Offering requireSchool(LoginPrincipal actor, long offeringId, boolean lock) {
        String sql = """
                SELECT o.id, t.school_id AS schoolId, o.term_id AS termId, o.course_id AS courseId,
                       c.name AS courseName, t.name AS termName
                FROM academic_offering o JOIN academic_term t ON o.term_id = t.id
                JOIN academic_course c ON o.course_id = c.id
                WHERE o.id = :id AND (:allSchools OR t.school_id = :schoolId)
                """;
        return db.sql(sql + (lock ? " FOR UPDATE" : ""))
                .param("id", offeringId).param("allSchools", actor.role() == Role.SUPER_ADMIN)
                .param("schoolId", actor.schoolId()).query(Offering.class).optional()
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    private void requireRelation(String relation, long offeringId, long userId) {
        if (db.sql("SELECT offering_id FROM " + relation + " WHERE offering_id = :offering AND user_id = :user")
                .param("offering", offeringId).param("user", userId).query(Long.class).optional().isEmpty()) {
            throw new BizException(BizCode.RESOURCE_NOT_FOUND);
        }
    }

    public record Offering(long id, long schoolId, long termId, long courseId, String courseName, String termName) {
    }
}
