package com.sentiexception.academic.mapper;

import com.sentiexception.academic.domain.dto.OfferingDTO;
import com.sentiexception.academic.domain.vo.TeacherVO;
import com.sentiexception.framework.jdbc.GeneratedIds;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class OfferingMapper {

    private static final String OFFERINGS_SCOPE = """
                 FROM academic_offering o JOIN academic_term t ON t.id = o.term_id
                 WHERE t.school_id = :school AND (:term IS NULL OR o.term_id = :term)
                """;
    private final JdbcClient db;

    public long insertOffering(OfferingDTO input) {
        return GeneratedIds.insert(db.sql("INSERT INTO academic_offering (term_id, course_id) VALUES (:term, :course)")
                .param("term", input.termId()).param("course", input.courseId()));
    }

    public List<TeacherVO> findTeachers(long id) {
        return db.sql("""
                SELECT t.user_id AS userId, t.name FROM academic_offering_teacher a
                JOIN teacher t ON t.user_id = a.user_id WHERE a.offering_id = :id ORDER BY t.user_id
                """).param("id", id).query(TeacherVO.class).list();
    }

    public Long countActiveTeachers(List<Long> teachers, long school) {
        return db.sql("SELECT COUNT(*) FROM `user` WHERE id IN (:ids) AND school_id = :school AND role = 2 AND status = 0")
                .param("ids", teachers).param("school", school).query(Long.class).single();
    }

    public int deleteTeachers(long offeringId) {
        return db.sql("DELETE FROM academic_offering_teacher WHERE offering_id = :offering").param("offering", offeringId).update();
    }

    public int insertTeacher(long offeringId, long teacher) {
        return db.sql("INSERT INTO academic_offering_teacher (offering_id, user_id) VALUES (:offering, :teacher)")
                    .param("offering", offeringId).param("teacher", teacher).update();
    }

    public Optional<Long> findReference(String table, long id, long schoolId) {
        return db.sql("SELECT id FROM " + table + " WHERE id = :id AND school_id = :school")
                .param("id", id).param("school", schoolId).query(Long.class).optional();
    }

    public Long countOfferings(long school, Long termId) {
        return db.sql("SELECT COUNT(*)" + OFFERINGS_SCOPE).param("school", school).param("term", termId)
                .query(Long.class).single();
    }

    public List<Long> findOfferingIds(long school, Long termId, int size, long offset) {
        return db.sql("SELECT o.id" + OFFERINGS_SCOPE + " ORDER BY o.id DESC LIMIT :size OFFSET :offset")
                .param("school", school).param("term", termId).param("size", size).param("offset", offset)
                .query(Long.class).list();
    }
}
