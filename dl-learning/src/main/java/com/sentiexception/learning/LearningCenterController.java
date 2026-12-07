package com.sentiexception.learning;

import com.sentiexception.academic.OfferingAccess;
import com.sentiexception.assignment.StudentCoursework;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.auth.CurrentUser;
import com.sentiexception.framework.auth.RequireRole;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/learning")
class LearningCenterController {
    private static final String NOTE_COLUMNS = "id, title, content, starred, version, updated_at_ms AS updatedAtMs";
    private final JdbcClient db;
    private final OfferingAccess access;
    private final StudentCoursework coursework;
    private final StudentTodos todos;

    LearningCenterController(JdbcClient db, OfferingAccess access, StudentCoursework coursework, StudentTodos todos) {
        this.db = db;
        this.access = access;
        this.coursework = coursework;
        this.todos = todos;
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/calendar")
    Result<List<CalendarDay>> calendar(@RequestParam(required = false) LocalDate weekStart) {
        LocalDate monday = LearningHomeController.monday(weekStart);
        var actor = CurrentUser.require();
        var plans = db.sql("""
                SELECT id, title, plan_date AS date, estimated_minutes AS estimatedMinutes FROM learning_plan
                WHERE user_id = :user AND plan_date >= :start AND plan_date < :end ORDER BY id
                """).param("user", actor.userId()).param("start", monday).param("end", monday.plusWeeks(1))
                .query(Plan.class).list().stream().collect(Collectors.groupingBy(Plan::date));
        var deadlines = coursework.deadlines(actor, monday.atStartOfDay(LearningHomeController.SCHOOL_ZONE).toInstant(),
                        monday.plusWeeks(1).atStartOfDay(LearningHomeController.SCHOOL_ZONE).toInstant(), false)
                .stream().collect(Collectors.groupingBy(item -> item.dueAt()
                        .atZone(LearningHomeController.SCHOOL_ZONE).toLocalDate()));
        Capacity capacity = capacityFor(actor.userId());
        return Result.success(IntStream.range(0, 7).mapToObj(monday::plusDays).map(date -> {
            var entries = plans.getOrDefault(date, List.of());
            long planned = entries.stream().mapToLong(Plan::estimatedMinutes).sum();
            int available = date.getDayOfWeek().getValue() >= DayOfWeek.SATURDAY.getValue()
                    ? capacity.weekendMinutes() : capacity.weekdayMinutes();
            return new CalendarDay(date, available, planned, planned > available, entries,
                    deadlines.getOrDefault(date, List.of()));
        }).toList());
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/plans")
    Result<Plan> createPlan(@RequestBody PlanInput input) {
        String title = checkedText(input.title(), 128);
        if (input.date() == null || input.estimatedMinutes() == null || input.estimatedMinutes() < 1
                || input.estimatedMinutes() > 1440) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        long id = insert(db.sql("""
                INSERT INTO learning_plan (user_id, title, plan_date, estimated_minutes)
                VALUES (:user, :title, :date, :minutes)
                """).param("user", user()).param("title", title).param("date", input.date())
                .param("minutes", input.estimatedMinutes()));
        return Result.success(new Plan(id, title, input.date(), input.estimatedMinutes()));
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/day-capacity")
    Result<Capacity> capacity() {
        return Result.success(capacityFor(user()));
    }

    @RequireRole(Role.STUDENT)
    @PutMapping("/day-capacity")
    Result<Capacity> saveCapacity(@RequestBody Capacity request) {
        if (!validCapacity(request.weekdayMinutes()) || !validCapacity(request.weekendMinutes())) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        db.sql("""
                INSERT INTO learning_capacity (user_id, weekday_minutes, weekend_minutes)
                VALUES (:user, :weekday, :weekend)
                ON DUPLICATE KEY UPDATE weekday_minutes = :weekday, weekend_minutes = :weekend
                """).param("user", user()).param("weekday", request.weekdayMinutes())
                .param("weekend", request.weekendMinutes()).update();
        return Result.success(request);
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/todos")
    Result<StudentTodos.TodoPage> listTodos(@RequestParam(defaultValue = "1") int page,
                                          @RequestParam(defaultValue = "20") int size) {
        return Result.success(todos.list(user(), page, size));
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/todos")
    Result<StudentTodos.Todo> createTodo(@RequestBody TodoInput request) {
        return Result.success(todos.create(user(), checkedText(request.content(), 512)));
    }

    @RequireRole(Role.STUDENT)
    @PatchMapping("/todos/{todoId}")
    Result<StudentTodos.Changed> updateTodo(@PathVariable long todoId, @RequestBody TodoChange request) {
        if (request.completed() == null) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        return Result.success(todos.update(user(), todoId, request.completed()));
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/notebooks")
    Result<Page<Notebook>> notebooks(@RequestParam(defaultValue = "1") int page,
                                    @RequestParam(defaultValue = "20") int size) {
        long offset = Page.offset(page, size);
        long user = user();
        long total = db.sql("SELECT COUNT(*) FROM learning_notebook WHERE user_id = :user")
                .param("user", user).query(Long.class).single();
        var items = notebookQuery("""
                 WHERE b.user_id = :user ORDER BY b.id DESC LIMIT :size OFFSET :offset
                """).param("user", user).param("size", size).param("offset", offset).query(Notebook.class).list();
        return Result.success(new Page<>(items, total, page, size));
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/notebooks")
    @Transactional
    Result<Notebook> createNotebook(@RequestBody NotebookInput input) {
        var actor = CurrentUser.require();
        access.requireMember(actor, input.offeringId());
        db.sql("""
                INSERT INTO learning_notebook (user_id, offering_id) VALUES (:user, :offering)
                ON DUPLICATE KEY UPDATE id = id
                """).param("user", actor.userId()).param("offering", input.offeringId()).update();
        return Result.success(notebookQuery(" WHERE b.user_id = :user AND b.offering_id = :offering")
                .param("user", actor.userId()).param("offering", input.offeringId()).query(Notebook.class).single());
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/notebooks/{notebookId}/notes")
    Result<Page<Note>> notes(@PathVariable long notebookId, @RequestParam(defaultValue = "1") int page,
                            @RequestParam(defaultValue = "20") int size) {
        requireNotebook(notebookId);
        long offset = Page.offset(page, size);
        String filter = " FROM learning_note WHERE notebook_id = :book";
        long count = db.sql("SELECT COUNT(*)" + filter).param("book", notebookId).query(Long.class).single();
        var items = db.sql("SELECT " + NOTE_COLUMNS + filter + " ORDER BY starred DESC, updated_at_ms DESC, id DESC LIMIT :size OFFSET :offset")
                .param("book", notebookId).param("size", size).param("offset", offset)
                .query(NoteRow.class).list().stream().map(NoteRow::view).toList();
        return Result.success(new Page<>(items, count, page, size));
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/notebooks/{notebookId}/notes")
    Result<Note> createNote(@PathVariable long notebookId, @RequestBody NoteInput input) {
        requireNotebook(notebookId);
        long now = System.currentTimeMillis();
        long id = insert(noteParameters(db.sql("""
                INSERT INTO learning_note (notebook_id, title, content, updated_at_ms)
                VALUES (:book, :title, :content, :now)
                """), notebookId, input, now));
        return Result.success(note(notebookId, id));
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/notebooks/{notebookId}/notes/{noteId}")
    Result<Note> getNote(@PathVariable long notebookId, @PathVariable long noteId) {
        requireNotebook(notebookId);
        return Result.success(note(notebookId, noteId));
    }

    @RequireRole(Role.STUDENT)
    @PutMapping("/notebooks/{notebookId}/notes/{noteId}")
    @Transactional
    Result<Note> saveNote(@PathVariable long notebookId, @PathVariable long noteId, @RequestBody NoteInput input) {
        requireNotebook(notebookId);
        if (input.version() == null || input.version() < 1 || input.starred() == null) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        int changed = noteParameters(db.sql("""
                UPDATE learning_note SET title = :title, content = :content, starred = :starred,
                       updated_at_ms = :now, version = version + 1
                WHERE notebook_id = :book AND id = :id AND version = :version
                """), notebookId, input, System.currentTimeMillis()).param("id", noteId)
                .param("version", input.version()).param("starred", input.starred()).update();
        Note saved = note(notebookId, noteId);
        if (changed == 0) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "笔记版本已更新，请重新读取");
        }
        return Result.success(saved);
    }

    private JdbcClient.StatementSpec notebookQuery(String suffix) {
        return db.sql("""
                SELECT b.id, b.offering_id AS offeringId, c.name AS courseName,
                       (SELECT COUNT(*) FROM learning_note n WHERE n.notebook_id = b.id) AS noteCount
                FROM learning_notebook b JOIN academic_offering o ON o.id = b.offering_id
                JOIN academic_course c ON c.id = o.course_id
                """ + suffix);
    }

    private void requireNotebook(long notebookId) {
        db.sql("SELECT id FROM learning_notebook WHERE id = :id AND user_id = :user")
                .param("id", notebookId).param("user", user()).query(Long.class).optional()
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    private Note note(long notebookId, long noteId) {
        return db.sql("SELECT " + NOTE_COLUMNS + " FROM learning_note WHERE notebook_id = :book AND id = :id")
                .param("book", notebookId).param("id", noteId).query(NoteRow.class).optional().map(NoteRow::view)
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    private Capacity capacityFor(long user) {
        return db.sql("""
                SELECT weekday_minutes AS weekdayMinutes, weekend_minutes AS weekendMinutes
                FROM learning_capacity WHERE user_id = :user
                """).param("user", user).query(Capacity.class).optional().orElse(new Capacity(120, 180));
    }

    private static JdbcClient.StatementSpec noteParameters(JdbcClient.StatementSpec sql, long notebookId,
                                                          NoteInput input, long now) {
        if (input.content() == null || input.content().length() > 200000) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        return sql.param("book", notebookId).param("title", checkedText(input.title(), 128))
                .param("content", input.content()).param("now", now);
    }

    static long insert(JdbcClient.StatementSpec sql) {
        var key = new GeneratedKeyHolder();
        sql.update(key, "id");
        return Objects.requireNonNull(key.getKey()).longValue();
    }

    static String checkedText(String text, int max) {
        if (text == null || text.isBlank() || text.length() > max) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        return text.strip();
    }

    private static boolean validCapacity(Integer minutes) {
        return minutes != null && minutes >= 0 && minutes <= 1440;
    }

    private static long user() {
        return CurrentUser.require().userId();
    }

    record CalendarDay(LocalDate date, int capacityMinutes, long plannedMinutes, boolean overCapacity,
                       List<Plan> plans, List<StudentCoursework.AssignmentItem> assignmentDeadlines) {}
    record PlanInput(String title, LocalDate date, Integer estimatedMinutes) {}
    record Plan(long id, String title, LocalDate date, int estimatedMinutes) {}
    record Capacity(Integer weekdayMinutes, Integer weekendMinutes) {}
    record TodoInput(String content) {}
    record TodoChange(Boolean completed) {}
    record NotebookInput(long offeringId) {}
    record Notebook(long id, long offeringId, String courseName, long noteCount) {}
    record NoteInput(String title, String content, Boolean starred, Long version) {}
    record Note(long id, String title, String content, boolean starred, long version, Instant updatedAt) {}
    record NoteRow(long id, String title, String content, boolean starred, long version, long updatedAtMs) {
        Note view() {
            return new Note(id, title, content, starred, version, Instant.ofEpochMilli(updatedAtMs));
        }
    }
}
