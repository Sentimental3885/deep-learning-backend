package com.sentiexception.academic;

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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/academic")
class AcademicAdministrationController {
    private static final String TERM_COLUMNS = "id, name, start_date AS startDate, end_date AS endDate, is_current AS `current`";
    private static final String COURSE_COLUMNS = "id, code, name, description";
    private final JdbcClient db;
    private final OfferingAccess access;

    AcademicAdministrationController(JdbcClient db, OfferingAccess access) {
        this.db = db;
        this.access = access;
    }

    @GetMapping("/terms")
    Result<List<Term>> terms() {
        return Result.success(db.sql("SELECT " + TERM_COLUMNS + """
                 FROM academic_term WHERE school_id = :school ORDER BY start_date DESC, id DESC
                """).param("school", school()).query(Term.class).list());
    }

    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @PostMapping("/terms")
    @Transactional
    Result<Term> createTerm(@RequestBody TermInput input) {
        return Result.success(saveTerm(null, input));
    }

    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @PutMapping("/terms/{termId}")
    @Transactional
    Result<Term> updateTerm(@PathVariable long termId, @RequestBody TermInput input) {
        return Result.success(saveTerm(termId, input));
    }

    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @GetMapping("/courses")
    Result<Page<Course>> courses(@RequestParam(defaultValue = "") String keyword,
                                 @RequestParam(defaultValue = "1") int page,
                                 @RequestParam(defaultValue = "20") int size) {
        long offset = Page.offset(page, size);
        long school = school();
        String match = "%" + keyword.strip() + "%";
        String filter = " FROM academic_course WHERE school_id = :school AND (name LIKE :match OR code LIKE :match)";
        long count = db.sql("SELECT COUNT(*)" + filter).param("school", school).param("match", match)
                .query(Long.class).single();
        List<Course> items = db.sql("SELECT " + COURSE_COLUMNS + filter + " ORDER BY id DESC LIMIT :size OFFSET :offset")
                .param("school", school).param("match", match).param("size", size).param("offset", offset)
                .query(Course.class).list();
        return Result.success(new Page<>(items, count, page, size));
    }

    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @PostMapping("/courses")
    Result<Course> createCourse(@RequestBody CourseInput input) {
        return Result.success(saveCourse(null, input));
    }

    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @PutMapping("/courses/{courseId}")
    Result<Course> updateCourse(@PathVariable long courseId, @RequestBody CourseInput input) {
        return Result.success(saveCourse(courseId, input));
    }

    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @GetMapping("/offerings")
    Result<Page<OfferingDetails>> offerings(@RequestParam(required = false) Long termId,
                                            @RequestParam(defaultValue = "1") int page,
                                            @RequestParam(defaultValue = "20") int size) {
        long offset = Page.offset(page, size);
        long school = school();
        String filter = """
                 FROM academic_offering o JOIN academic_term t ON t.id = o.term_id
                 WHERE t.school_id = :school AND (:term IS NULL OR o.term_id = :term)
                """;
        long count = db.sql("SELECT COUNT(*)" + filter).param("school", school).param("term", termId)
                .query(Long.class).single();
        var items = db.sql("SELECT o.id" + filter + " ORDER BY o.id DESC LIMIT :size OFFSET :offset")
                .param("school", school).param("term", termId).param("size", size).param("offset", offset)
                .query(Long.class).list().stream().map(this::details).toList();
        return Result.success(new Page<>(items, count, page, size));
    }

    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @PostMapping("/offerings")
    @Transactional
    Result<OfferingDetails> createOffering(@RequestBody OfferingInput input) {
        requireReference("academic_term", input.termId());
        requireReference("academic_course", input.courseId());
        long id = insert(db.sql("INSERT INTO academic_offering (term_id, course_id) VALUES (:term, :course)")
                .param("term", input.termId()).param("course", input.courseId()));
        replaceTeachers(id, school(), input.teacherIds());
        return Result.success(details(id));
    }

    @RequireRole({Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @PatchMapping("/offerings/{offeringId}")
    @Transactional
    Result<OfferingDetails> updateTeachers(@PathVariable long offeringId, @RequestBody TeachersInput input) {
        var offering = access.requireSchool(CurrentUser.require(), offeringId, true);
        replaceTeachers(offeringId, offering.schoolId(), input.teacherIds());
        return Result.success(details(offeringId));
    }

    @GetMapping("/offerings/{offeringId}")
    Result<OfferingDetails> offering(@PathVariable long offeringId) {
        return Result.success(details(offeringId));
    }

    OfferingDetails details(long id) {
        var offering = access.requireMember(CurrentUser.require(), id);
        var teachers = db.sql("""
                SELECT t.user_id AS userId, t.name FROM academic_offering_teacher a
                JOIN teacher t ON t.user_id = a.user_id WHERE a.offering_id = :id ORDER BY t.user_id
                """).param("id", id).query(Teacher.class).list();
        return new OfferingDetails(id, offering.courseId(), offering.courseName(), offering.termId(),
                offering.termName(), teachers);
    }

    private Term saveTerm(Long id, TermInput input) {
        String name = required(input.name(), 128);
        if (input.startDate() == null || input.endDate() == null || input.startDate().isAfter(input.endDate())
                || input.current() == null) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        long school = school();
        db.sql("SELECT id FROM school WHERE id = :id FOR UPDATE").param("id", school).query(Long.class)
                .optional().orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
        if (id != null) {
            requireReference("academic_term", id);
        }
        if (input.current()) {
            db.sql("UPDATE academic_term SET is_current = FALSE WHERE school_id = :school AND is_current = TRUE")
                    .param("school", school).update();
        }
        var statement = db.sql(id == null ? """
                INSERT INTO academic_term (name, start_date, end_date, is_current, school_id)
                VALUES (:name, :start, :end, :current, :school)
                """ : """
                UPDATE academic_term SET name = :name, start_date = :start, end_date = :end, is_current = :current
                WHERE id = :id AND school_id = :school
                """).param("name", name).param("start", input.startDate()).param("end", input.endDate())
                .param("current", input.current()).param("school", school);
        try {
            if (id == null) {
                id = insert(statement);
            } else {
                statement.param("id", id).update();
            }
        } catch (DuplicateKeyException duplicate) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "学期名称已存在");
        }
        return new Term(id, name, input.startDate(), input.endDate(), input.current());
    }

    private Course saveCourse(Long id, CourseInput input) {
        String name = required(input.name(), 128);
        String code = required(input.code(), 64);
        String description = input.description();
        if (description != null && description.length() > 8000) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        if (id != null) {
            requireReference("academic_course", id);
        }
        var statement = db.sql(id == null ? """
                INSERT INTO academic_course (code, name, description, school_id) VALUES (:code, :name, :description, :school)
                """ : """
                UPDATE academic_course SET code = :code, name = :name, description = :description
                WHERE id = :id AND school_id = :school
                """).param("code", code).param("name", name).param("description", description).param("school", school());
        try {
            if (id == null) {
                id = insert(statement);
            } else {
                statement.param("id", id).update();
            }
        } catch (DuplicateKeyException duplicate) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "课程编号已存在");
        }
        return new Course(id, code, name, description);
    }

    private void replaceTeachers(long offeringId, long school, List<Long> teachers) {
        if (teachers == null || teachers.isEmpty() || teachers.size() > 50 || teachers.contains(null)
                || new HashSet<>(teachers).size() != teachers.size()) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        long active = db.sql("SELECT COUNT(*) FROM `user` WHERE id IN (:ids) AND school_id = :school AND role = 2 AND status = 0")
                .param("ids", teachers).param("school", school).query(Long.class).single();
        if (active != teachers.size()) {
            throw new BizException(BizCode.INVALID_REQUEST, "授课教师必须为本校正常账号");
        }
        db.sql("DELETE FROM academic_offering_teacher WHERE offering_id = :offering").param("offering", offeringId).update();
        for (long teacher : teachers) {
            db.sql("INSERT INTO academic_offering_teacher (offering_id, user_id) VALUES (:offering, :teacher)")
                    .param("offering", offeringId).param("teacher", teacher).update();
        }
    }

    private void requireReference(String table, long id) {
        db.sql("SELECT id FROM " + table + " WHERE id = :id AND school_id = :school")
                .param("id", id).param("school", school()).query(Long.class).optional()
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    static long insert(JdbcClient.StatementSpec statement) {
        var key = new GeneratedKeyHolder();
        statement.update(key, "id");
        return Objects.requireNonNull(key.getKey()).longValue();
    }

    static String required(String text, int maxLength) {
        if (text == null || text.isBlank() || text.length() > maxLength) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        return text.strip();
    }

    private static long school() {
        return CurrentUser.require().schoolId();
    }

    record TermInput(String name, LocalDate startDate, LocalDate endDate, Boolean current) {}
    record Term(long id, String name, LocalDate startDate, LocalDate endDate, boolean current) {}
    record CourseInput(String code, String name, String description) {}
    record Course(long id, String code, String name, String description) {}
    record OfferingInput(long termId, long courseId, List<Long> teacherIds) {}
    record TeachersInput(List<Long> teacherIds) {}
    record Teacher(long userId, String name) {}
    record OfferingDetails(long id, long courseId, String courseName, long termId, String termName,
                           List<Teacher> teachers) {}
}
