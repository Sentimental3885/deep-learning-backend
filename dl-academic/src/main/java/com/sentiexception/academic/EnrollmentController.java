package com.sentiexception.academic;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.auth.CurrentUser;
import com.sentiexception.framework.auth.RequireRole;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@RestController
@RequestMapping("/api/academic")
class EnrollmentController {
    private final JdbcClient db;
    private final OfferingAccess access;
    private final AcademicAdministrationController administration;
    private final ObjectProvider<OfferingAssignmentCounts> counts;

    EnrollmentController(JdbcClient db, OfferingAccess access, AcademicAdministrationController administration,
                         ObjectProvider<OfferingAssignmentCounts> counts) {
        this.db = db;
        this.access = access;
        this.administration = administration;
        this.counts = counts;
    }

    @RequireRole(Role.TEACHER)
    @PutMapping("/offerings/{offeringId}/join-code")
    @Transactional
    Result<JoinCode> configureCode(@PathVariable long offeringId, @RequestBody JoinCodeInput input) {
        access.requireManager(CurrentUser.require(), offeringId, true);
        if (input.enabled() == null || (input.enabled() && input.expiresAt() != null
                && !input.expiresAt().isAfter(Instant.now()))) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        String code = input.enabled() ? UUID.randomUUID().toString().replace("-", "").substring(0, 12)
                .toUpperCase(Locale.ROOT) : db.sql("SELECT join_code FROM academic_offering WHERE id = :id")
                .param("id", offeringId).query(String.class).optional().orElse(null);
        Long expiry = input.enabled() && input.expiresAt() != null ? input.expiresAt().toEpochMilli() : null;
        db.sql("""
                UPDATE academic_offering SET join_code = :code, join_code_enabled = :enabled,
                       join_code_expires_ms = :expiry WHERE id = :id
                """).param("code", code).param("enabled", input.enabled()).param("expiry", expiry)
                .param("id", offeringId).update();
        return Result.success(new JoinCode(code, input.enabled(), expiry == null ? null : Instant.ofEpochMilli(expiry)));
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/enrollments")
    @Transactional
    Result<Enrollment> enroll(@RequestBody EnrollInput input) {
        var actor = CurrentUser.require();
        String code = input.joinCode() == null ? "" : input.joinCode().strip().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-F0-9]{12}")) {
            throw new BizException(BizCode.JOIN_CODE_INVALID);
        }
        var offering = db.sql("""
                SELECT o.id, o.term_id AS termId, o.join_code_enabled AS enabled, o.join_code_expires_ms AS expiresMs
                FROM academic_offering o JOIN academic_term t ON t.id = o.term_id
                WHERE o.join_code = :code AND t.school_id = :school FOR UPDATE
                """).param("code", code).param("school", actor.schoolId()).query(JoinTarget.class).optional()
                .orElseThrow(() -> new BizException(BizCode.JOIN_CODE_INVALID));
        long now = System.currentTimeMillis();
        if (!offering.enabled() || (offering.expiresMs() != null && offering.expiresMs() <= now)) {
            throw new BizException(BizCode.JOIN_CODE_INACTIVE);
        }
        var existing = db.sql("""
                SELECT enrolled_at_ms FROM academic_enrollment WHERE offering_id = :offering AND user_id = :user
                """).param("offering", offering.id()).param("user", actor.userId()).query(Long.class).optional();
        if (existing.isEmpty()) {
            db.sql("""
                    INSERT INTO academic_enrollment (offering_id, user_id, enrolled_at_ms) VALUES (:offering, :user, :now)
                    """).param("offering", offering.id()).param("user", actor.userId()).param("now", now).update();
        }
        return Result.success(new Enrollment(offering.id(), offering.termId(), Instant.ofEpochMilli(existing.orElse(now)),
                existing.isPresent()));
    }

    @RequireRole({Role.SUPER_ADMIN, Role.SCHOOL_ADMIN, Role.TEACHER})
    @GetMapping("/offerings/{offeringId}/enrollments")
    Result<Page<EnrolledStudent>> students(@PathVariable long offeringId, @RequestParam(defaultValue = "") String keyword,
                                           @RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        access.requireManager(CurrentUser.require(), offeringId, false);
        long offset = Page.offset(page, size);
        String match = "%" + keyword.strip() + "%";
        String filter = """
                 FROM academic_enrollment e JOIN student s ON e.user_id = s.user_id
                 JOIN `user` u ON u.id = e.user_id WHERE e.offering_id = :id AND (s.name LIKE :match OR u.stid LIKE :match)
                """;
        long count = db.sql("SELECT COUNT(*)" + filter).param("id", offeringId).param("match", match)
                .query(Long.class).single();
        var items = db.sql("SELECT e.user_id AS userId, u.stid, s.name" + filter
                        + " ORDER BY e.user_id LIMIT :size OFFSET :offset")
                .param("id", offeringId).param("match", match).param("size", size).param("offset", offset)
                .query(EnrolledStudent.class).list();
        return Result.success(new Page<>(items, count, page, size));
    }

    @RequireRole({Role.TEACHER, Role.STUDENT})
    @GetMapping("/my-offerings")
    Result<Page<MyOffering>> myOfferings(@RequestParam(required = false) Long termId,
                                        @RequestParam(defaultValue = "1") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        long offset = Page.offset(page, size);
        var actor = CurrentUser.require();
        boolean student = actor.role() == Role.STUDENT;
        OfferingAssignmentCounts assignmentCounts = student ? counts.getIfAvailable() : null;
        String relation = student ? "academic_enrollment" : "academic_offering_teacher";
        String filter = " FROM " + relation + """
                 r JOIN academic_offering o ON o.id = r.offering_id JOIN academic_term t ON t.id = o.term_id
                 WHERE r.user_id = :user AND t.school_id = :school AND (:term IS NULL OR o.term_id = :term)
                """;
        long count = db.sql("SELECT COUNT(*)" + filter).param("user", actor.userId()).param("school", actor.schoolId())
                .param("term", termId).query(Long.class).single();
        var items = db.sql("SELECT o.id" + filter + " ORDER BY t.start_date DESC, o.id DESC LIMIT :size OFFSET :offset")
                .param("user", actor.userId()).param("school", actor.schoolId()).param("term", termId)
                .param("size", size).param("offset", offset).query(Long.class).list().stream().map(id -> {
                    var row = administration.details(id);
                    return new MyOffering(id, row.courseName(), row.termId(), row.termName(), row.teachers(),
                            assignmentCounts == null ? null : assignmentCounts.pending(actor, id));
                }).toList();
        return Result.success(new Page<>(items, count, page, size));
    }

    record JoinCodeInput(Boolean enabled, Instant expiresAt) {}
    record JoinCode(String joinCode, boolean enabled, Instant expiresAt) {}
    record EnrollInput(String joinCode) {}
    record JoinTarget(long id, long termId, boolean enabled, Long expiresMs) {}
    record Enrollment(long offeringId, long termId, Instant enrolledAt, boolean alreadyEnrolled) {}
    record EnrolledStudent(long userId, String stid, String name) {}
    record MyOffering(long id, String courseName, long termId, String termName,
                      java.util.List<AcademicAdministrationController.Teacher> teachers, Long pendingAssignmentCount) {}
}
