package com.sentiexception.system.web;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.auth.CurrentUser;
import com.sentiexception.framework.auth.RequireRole;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.web.bind.annotation.*;

import java.util.Objects;

@RestController
@RequestMapping("/api/system/schools/{schoolId}")
class SchoolDirectoryController {
    private final JdbcClient db;

    SchoolDirectoryController(JdbcClient db) {
        this.db = db;
    }

    @RequireRole({Role.SUPER_ADMIN, Role.SCHOOL_ADMIN})
    @GetMapping("/accounts")
    Result<Page<Account>> accounts(@PathVariable long schoolId, @RequestParam(required = false) Integer role,
                                   @RequestParam(required = false) Integer status,
                                   @RequestParam(defaultValue = "") String keyword,
                                   @RequestParam(defaultValue = "1") int page,
                                   @RequestParam(defaultValue = "20") int size) {
        requireSchool(schoolId);
        if ((role != null && (role < 0 || role > 3)) || (status != null && status != 0 && status != 1)) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        String fields = "u.id AS userId, u.stid, COALESCE(s.name, t.name) AS name, u.role, s.clazz_id AS clazzId, u.status";
        String filter = """
                 FROM `user` u LEFT JOIN student s ON s.user_id = u.id LEFT JOIN teacher t ON t.user_id = u.id
                 WHERE u.school_id = :school AND (:role IS NULL OR u.role = :role)
                 AND (:status IS NULL OR u.status = :status)
                 AND (u.stid LIKE :keyword OR COALESCE(s.name, t.name) LIKE :keyword)
                """;
        return page(new DirectoryQuery<>(fields, filter, Account.class, query -> query.param("school", schoolId)
                .param("role", role).param("status", status).param("keyword", "%" + keyword.strip() + "%")),
                "u.id", page, size);
    }

    @RequireRole({Role.SUPER_ADMIN, Role.SCHOOL_ADMIN})
    @GetMapping("/majors")
    Result<Page<Major>> majors(@PathVariable long schoolId, @RequestParam(defaultValue = "1") int page,
                                @RequestParam(defaultValue = "20") int size) {
        requireSchool(schoolId);
        return page(new DirectoryQuery<>("id, name", " FROM major WHERE school_id = :school", Major.class,
                query -> query.param("school", schoolId)), "id", page, size);
    }

    @RequireRole({Role.SUPER_ADMIN, Role.SCHOOL_ADMIN})
    @PostMapping("/majors")
    Result<Major> createMajor(@PathVariable long schoolId, @RequestBody MajorInput input) {
        return Result.success(saveMajor(schoolId, null, input));
    }

    @RequireRole({Role.SUPER_ADMIN, Role.SCHOOL_ADMIN})
    @PutMapping("/majors/{majorId}")
    Result<Major> updateMajor(@PathVariable long schoolId, @PathVariable long majorId, @RequestBody MajorInput input) {
        return Result.success(saveMajor(schoolId, majorId, input));
    }

    @RequireRole({Role.SUPER_ADMIN, Role.SCHOOL_ADMIN})
    @GetMapping("/classes")
    Result<Page<SchoolClass>> classes(@PathVariable long schoolId, @RequestParam(required = false) Long majorId,
                                      @RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "20") int size) {
        requireSchool(schoolId);
        return page(new DirectoryQuery<>("id, major_id AS majorId, name, enrollment_year AS enrollmentYear",
                " FROM clazz WHERE school_id = :school AND (:major IS NULL OR major_id = :major)", SchoolClass.class,
                query -> query.param("school", schoolId).param("major", majorId)), "id", page, size);
    }

    @RequireRole({Role.SUPER_ADMIN, Role.SCHOOL_ADMIN})
    @PostMapping("/classes")
    Result<SchoolClass> createClass(@PathVariable long schoolId, @RequestBody ClassInput input) {
        return Result.success(saveClass(schoolId, null, input));
    }

    @RequireRole({Role.SUPER_ADMIN, Role.SCHOOL_ADMIN})
    @PutMapping("/classes/{clazzId}")
    Result<SchoolClass> updateClass(@PathVariable long schoolId, @PathVariable long clazzId, @RequestBody ClassInput input) {
        return Result.success(saveClass(schoolId, clazzId, input));
    }

    private Major saveMajor(long schoolId, Long id, MajorInput input) {
        requireSchool(schoolId);
        String name = name(input.name(), 128);
        var statement = db.sql(id == null ? "INSERT INTO major (school_id, name) VALUES (:school, :name)"
                : "UPDATE major SET name = :name WHERE id = :id AND school_id = :school")
                .param("school", schoolId).param("name", name);
        return new Major(write(statement, id, "major", schoolId), name);
    }

    private SchoolClass saveClass(long schoolId, Long id, ClassInput input) {
        requireSchool(schoolId);
        String name = name(input.name(), 64);
        if (input.enrollmentYear() < 1900 || input.enrollmentYear() > 9999) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        requireRow("major", schoolId, input.majorId());
        var statement = db.sql(id == null ? """
                INSERT INTO clazz (school_id, major_id, name, enrollment_year) VALUES (:school, :major, :name, :year)
                """ : """
                UPDATE clazz SET major_id = :major, name = :name, enrollment_year = :year
                WHERE id = :id AND school_id = :school
                """).param("school", schoolId).param("major", input.majorId()).param("name", name)
                .param("year", input.enrollmentYear());
        return new SchoolClass(write(statement, id, "clazz", schoolId), input.majorId(), name, input.enrollmentYear());
    }

    private long write(JdbcClient.StatementSpec query, Long id, String table, long schoolId) {
        try {
            if (id == null) {
                var key = new GeneratedKeyHolder();
                query.update(key, "id");
                return Objects.requireNonNull(key.getKey()).longValue();
            }
            if (query.param("id", id).update() == 0) {
                requireRow(table, schoolId, id);
            }
            return id;
        } catch (DuplicateKeyException exception) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "组织记录已存在");
        }
    }

    private void requireRow(String table, long schoolId, long id) {
        db.sql("SELECT id FROM " + table + " WHERE school_id = :school AND id = :id")
                .param("school", schoolId).param("id", id).query(Long.class).optional()
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    private void requireSchool(long schoolId) {
        var actor = CurrentUser.require();
        if (actor.role() != Role.SUPER_ADMIN && actor.schoolId() != schoolId) {
            throw new BizException(BizCode.FORBIDDEN);
        }
        db.sql("SELECT id FROM school WHERE id = :id").param("id", schoolId).query(Long.class).optional()
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    private <T> Result<Page<T>> page(DirectoryQuery<T> query, String order, int page, int size) {
        long offset = Page.offset(page, size);
        long count = query.parameters().apply(db.sql("SELECT COUNT(*)" + query.filter())).query(Long.class).single();
        var items = query.parameters().apply(db.sql("SELECT " + query.fields() + query.filter()
                        + " ORDER BY " + order + " LIMIT :size OFFSET :offset"))
                .param("size", size).param("offset", offset).query(query.type()).list();
        return Result.success(new Page<>(items, count, page, size));
    }

    private static String name(String name, int max) {
        if (name == null || name.isBlank() || name.length() > max) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        return name.strip();
    }

    private record DirectoryQuery<T>(String fields, String filter, Class<T> type,
                                     java.util.function.UnaryOperator<JdbcClient.StatementSpec> parameters) {}
    record Account(long userId, String stid, String name, int role, Long clazzId, int status) {}
    record Major(long id, String name) {}
    record MajorInput(String name) {}
    record SchoolClass(long id, long majorId, String name, int enrollmentYear) {}
    record ClassInput(long majorId, String name, int enrollmentYear) {}
}
