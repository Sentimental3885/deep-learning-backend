package com.sentiexception.system.mapper;

import com.sentiexception.common.result.Page;
import com.sentiexception.framework.jdbc.GeneratedIds;
import com.sentiexception.system.domain.dto.ClassDTO;
import com.sentiexception.system.domain.vo.DirectoryAccountVO;
import com.sentiexception.system.domain.vo.MajorVO;
import com.sentiexception.system.domain.vo.SchoolClassVO;
import java.util.OptionalLong;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class SchoolDirectoryMapper {
    private final JdbcClient db;

    public Page<DirectoryAccountVO> accounts(long schoolId, Integer role, Integer status, String keyword, int page,
                                             int size) {
        String fields = "u.id AS userId, u.stid, COALESCE(s.name, t.name) AS name, u.role, s.clazz_id AS clazzId, u.status";
        String filter = """
                 FROM `user` u LEFT JOIN student s ON s.user_id = u.id LEFT JOIN teacher t ON t.user_id = u.id
                 WHERE u.school_id = :school AND (:role IS NULL OR u.role = :role)
                 AND (:status IS NULL OR u.status = :status)
                 AND (u.stid LIKE :keyword OR COALESCE(s.name, t.name) LIKE :keyword)
                """;
        return page(new DirectoryQuery<>(fields, filter, DirectoryAccountVO.class, query -> query.param("school", schoolId)
                .param("role", role).param("status", status).param("keyword", "%" + keyword.strip() + "%")),
                "u.id", page, size);
    }

    public Page<MajorVO> majors(long schoolId, int page, int size) {
        return page(new DirectoryQuery<>("id, name", " FROM major WHERE school_id = :school", MajorVO.class,
                query -> query.param("school", schoolId)), "id", page, size);
    }

    public Page<SchoolClassVO> classes(long schoolId, Long majorId, int page, int size) {
        return page(new DirectoryQuery<>("id, major_id AS majorId, name, enrollment_year AS enrollmentYear",
                " FROM clazz WHERE school_id = :school AND (:major IS NULL OR major_id = :major)", SchoolClassVO.class,
                query -> query.param("school", schoolId).param("major", majorId)), "id", page, size);
    }

    public OptionalLong saveMajor(long schoolId, Long id, String name) {
        var statement = db.sql(id == null ? "INSERT INTO major (school_id, name) VALUES (:school, :name)"
                : "UPDATE major SET name = :name WHERE id = :id AND school_id = :school")
                .param("school", schoolId).param("name", name);
        return write(statement, id, "major", schoolId);
    }

    public OptionalLong saveClass(long schoolId, Long id, ClassDTO input, String name) {
        var statement = db.sql(id == null ? """
                INSERT INTO clazz (school_id, major_id, name, enrollment_year) VALUES (:school, :major, :name, :year)
                """ : """
                UPDATE clazz SET major_id = :major, name = :name, enrollment_year = :year
                WHERE id = :id AND school_id = :school
                """).param("school", schoolId).param("major", input.majorId()).param("name", name)
                .param("year", input.enrollmentYear());
        return write(statement, id, "clazz", schoolId);
    }

    public boolean schoolExists(long schoolId) {
        return db.sql("SELECT id FROM school WHERE id = :id").param("id", schoolId)
                .query(Long.class).optional().isPresent();
    }

    public boolean majorExists(long schoolId, long id) {
        return rowExists("major", schoolId, id);
    }

    private OptionalLong write(JdbcClient.StatementSpec query, Long id, String table, long schoolId) {
        if (id == null) {
            return OptionalLong.of(GeneratedIds.insert(query));
        }
        if (query.param("id", id).update() == 0 && !rowExists(table, schoolId, id)) {
            return OptionalLong.empty();
        }
        return OptionalLong.of(id);
    }

    private boolean rowExists(String table, long schoolId, long id) {
        return db.sql("SELECT id FROM " + table + " WHERE school_id = :school AND id = :id")
                .param("school", schoolId).param("id", id).query(Long.class).optional().isPresent();
    }

    private <T> Page<T> page(DirectoryQuery<T> query, String order, int page, int size) {
        long offset = Page.offset(page, size);
        long count = query.parameters().apply(db.sql("SELECT COUNT(*)" + query.filter())).query(Long.class).single();
        var items = query.parameters().apply(db.sql("SELECT " + query.fields() + query.filter()
                        + " ORDER BY " + order + " LIMIT :size OFFSET :offset"))
                .param("size", size).param("offset", offset).query(query.type()).list();
        return new Page<>(items, count, page, size);
    }

    private record DirectoryQuery<T>(String fields, String filter, Class<T> type,
                                     java.util.function.UnaryOperator<JdbcClient.StatementSpec> parameters) {}
}
