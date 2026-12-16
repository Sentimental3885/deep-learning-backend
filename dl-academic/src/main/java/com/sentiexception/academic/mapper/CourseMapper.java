package com.sentiexception.academic.mapper;

import com.sentiexception.academic.domain.vo.CourseVO;
import com.sentiexception.framework.jdbc.GeneratedIds;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CourseMapper {
    private final JdbcClient db;
    private static final String COURSE_COLUMNS = "id, code, name, description";

    private static final String COURSES_SCOPE = " FROM academic_course WHERE school_id = :school AND (name LIKE :match OR code LIKE :match)";

    public Long countCourses(long school, String match) {
        return db.sql("SELECT COUNT(*)" + COURSES_SCOPE).param("school", school).param("match", match)
                .query(Long.class).single();
    }

    public List<CourseVO> findCourses(long school, String match, int size, long offset) {
        return db.sql("SELECT " + COURSE_COLUMNS + COURSES_SCOPE + " ORDER BY id DESC LIMIT :size OFFSET :offset")
                .param("school", school).param("match", match).param("size", size).param("offset", offset)
                .query(CourseVO.class).list();
    }

    public long saveCourse(Long id, String code, String name, String description, long schoolId) {
        var statement = db.sql(id == null ? """
                INSERT INTO academic_course (code, name, description, school_id) VALUES (:code, :name, :description, :school)
                """ : """
                UPDATE academic_course SET code = :code, name = :name, description = :description
                WHERE id = :id AND school_id = :school
                """).param("code", code).param("name", name).param("description", description).param("school", schoolId);
        if (id == null) {
            return GeneratedIds.insert(statement);
        }
        statement.param("id", id).update();
        return id;
    }
}
