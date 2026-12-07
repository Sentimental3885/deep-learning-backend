package com.sentiexception.academic;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import com.sentiexception.file.BusinessFiles;
import com.sentiexception.file.FileDownloadAccess;
import com.sentiexception.framework.auth.CurrentUser;
import com.sentiexception.framework.auth.LoginPrincipal;
import com.sentiexception.framework.auth.RequireRole;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/academic/offerings/{offeringId}/materials")
class MaterialController implements FileDownloadAccess {
    private static final String COLUMNS = """
            id, offering_id AS offeringId, type, title, description, teaching_week AS teachingWeek,
            question_count AS questionCount, knowledge_points AS knowledgePointsJson, published
            """;
    private final JdbcClient db;
    private final OfferingAccess access;
    private final BusinessFiles files;
    private final ObjectMapper json;

    MaterialController(JdbcClient db, OfferingAccess access, BusinessFiles files, ObjectMapper json) {
        this.db = db;
        this.access = access;
        this.files = files;
        this.json = json;
    }

    @GetMapping
    Result<Page<Material>> list(@PathVariable long offeringId, @RequestParam(required = false) MaterialType type,
                                @RequestParam(defaultValue = "1") int page,
                                @RequestParam(defaultValue = "20") int size) {
        var actor = CurrentUser.require();
        access.requireMember(actor, offeringId);
        long offset = Page.offset(page, size);
        String name = type == null ? null : type.name();
        String filter = """
                 FROM academic_material WHERE offering_id = :id
                 AND (:type IS NULL OR type = :type) AND (:manager OR published = TRUE)
                """;
        long total = db.sql("SELECT COUNT(*)" + filter).param("id", offeringId).param("type", name)
                .param("manager", actor.role() != Role.STUDENT).query(Long.class).single();
        var items = db.sql("SELECT " + COLUMNS + filter
                        + " ORDER BY teaching_week, id LIMIT :size OFFSET :offset")
                .param("id", offeringId).param("type", name).param("manager", actor.role() != Role.STUDENT)
                .param("size", size).param("offset", offset).query(MaterialRow.class).list().stream()
                .map(this::view).toList();
        return Result.success(new Page<>(items, total, page, size));
    }

    @GetMapping("/{materialId}")
    Result<Material> get(@PathVariable long offeringId, @PathVariable long materialId) {
        var actor = CurrentUser.require();
        access.requireMember(actor, offeringId);
        return Result.success(view(find(offeringId, materialId, actor.role() == Role.STUDENT)));
    }

    @RequireRole(Role.TEACHER)
    @PostMapping
    @Transactional
    Result<Material> create(@PathVariable long offeringId, @RequestBody MaterialInput input) {
        return Result.success(save(offeringId, null, input));
    }

    @RequireRole(Role.TEACHER)
    @PutMapping("/{materialId}")
    @Transactional
    Result<Material> update(@PathVariable long offeringId, @PathVariable long materialId,
                            @RequestBody MaterialInput input) {
        return Result.success(save(offeringId, materialId, input));
    }

    @RequireRole(Role.TEACHER)
    @PatchMapping("/{materialId}/visibility")
    @Transactional
    Result<Material> visibility(@PathVariable long offeringId, @PathVariable long materialId,
                                @RequestBody Visibility input) {
        access.requireManager(CurrentUser.require(), offeringId, true);
        if (input.published() == null) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        int changed = db.sql("UPDATE academic_material SET published = :value WHERE id = :id AND offering_id = :offering")
                .param("value", input.published()).param("id", materialId).param("offering", offeringId).update();
        if (changed == 0) {
            find(offeringId, materialId, false);
        }
        return Result.success(view(find(offeringId, materialId, false)));
    }

    @Override
    public String contextType() {
        return "MATERIAL";
    }

    @Override
    public void requireAccess(LoginPrincipal actor, long contextId, long uploadId) {
        long offeringId = db.sql("""
                SELECT m.offering_id FROM academic_material m JOIN academic_material_file f ON f.material_id = m.id
                WHERE m.id = :id AND f.upload_id = :upload AND (:manager OR m.published = TRUE)
                """).param("id", contextId).param("upload", uploadId)
                .param("manager", actor.role() != Role.STUDENT).query(Long.class).optional()
                .orElseThrow(() -> new BizException(BizCode.FILE_NOT_FOUND));
        access.requireMember(actor, offeringId);
    }

    private Material save(long offeringId, Long id, MaterialInput input) {
        var actor = CurrentUser.require();
        access.requireManager(actor, offeringId, true);
        String title = AcademicAdministrationController.required(input.title(), 128);
        if (input.type() == null || (input.description() != null && input.description().length() > 8000)
                || (input.type() == MaterialType.SLIDES && input.teachingWeek() == null)
                || (input.teachingWeek() != null && (input.teachingWeek() < 1 || input.teachingWeek() > 53))
                || (input.type() == MaterialType.QUESTION_BANK && input.questionCount() == null)
                || (input.questionCount() != null && input.questionCount() < 0)) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        var points = input.knowledgePoints() == null ? List.<String>of() : input.knowledgePoints();
        if (points.size() > 100 || points.stream().anyMatch(point -> point == null || point.isBlank() || point.length() > 128)) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        List<Long> uploadIds = input.uploadIds() == null ? List.of() : input.uploadIds();
        if (id != null) {
            find(offeringId, id, false);
        }
        Set<Long> previous = id == null ? Set.of() : Set.copyOf(attachments(id));
        files.bind(actor.userId(), uploadIds, previous, attachment -> {});
        var change = db.sql(id == null ? """
                INSERT INTO academic_material (offering_id, type, title, description, teaching_week, question_count, knowledge_points)
                VALUES (:offering, :type, :title, :description, :week, :count, :points)
                """ : """
                UPDATE academic_material SET type = :type, title = :title, description = :description,
                       teaching_week = :week, question_count = :count, knowledge_points = :points
                WHERE id = :id AND offering_id = :offering
                """).param("offering", offeringId).param("type", input.type().name()).param("title", title)
                .param("description", input.description()).param("week", input.teachingWeek())
                .param("count", input.questionCount()).param("points", json.writeValueAsString(points));
        if (id == null) {
            id = AcademicAdministrationController.insert(change);
        } else {
            change.param("id", id).update();
            db.sql("DELETE FROM academic_material_file WHERE material_id = :id").param("id", id).update();
            previous.stream().filter(upload -> !uploadIds.contains(upload)).sorted().forEach(files::release);
        }
        for (int position = 0; position < uploadIds.size(); position++) {
            db.sql("INSERT INTO academic_material_file (material_id, upload_id, position) VALUES (:id, :upload, :position)")
                    .param("id", id).param("upload", uploadIds.get(position)).param("position", position).update();
        }
        return view(find(offeringId, id, false));
    }

    private List<Long> attachments(long id) {
        return db.sql("SELECT upload_id FROM academic_material_file WHERE material_id = :id ORDER BY position")
                .param("id", id).query(Long.class).list();
    }

    private MaterialRow find(long offeringId, long id, boolean publishedOnly) {
        return db.sql("SELECT " + COLUMNS + """
                 FROM academic_material WHERE id = :id AND offering_id = :offering AND (NOT :only OR published = TRUE)
                """).param("id", id).param("offering", offeringId).param("only", publishedOnly)
                .query(MaterialRow.class).optional().orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    private Material view(MaterialRow row) {
        List<String> points = row.knowledgePointsJson() == null ? List.of()
                : json.readValue(row.knowledgePointsJson(), new TypeReference<List<String>>() {});
        return new Material(row.id(), row.offeringId(), row.type(), row.title(), row.description(), row.teachingWeek(),
                row.questionCount(), points, row.published(), attachments(row.id()).stream().map(files::attachment).toList());
    }

    enum MaterialType { SYLLABUS, SLIDES, QUESTION_BANK }
    record MaterialInput(MaterialType type, String title, String description, Integer teachingWeek, List<Long> uploadIds,
                         Integer questionCount, List<String> knowledgePoints) {}
    record Visibility(Boolean published) {}
    record MaterialRow(long id, long offeringId, MaterialType type, String title, String description,
                       Integer teachingWeek, Integer questionCount, String knowledgePointsJson, boolean published) {}
    record Material(long id, long offeringId, MaterialType type, String title, String description, Integer teachingWeek,
                    Integer questionCount, List<String> knowledgePoints, boolean published,
                    List<BusinessFiles.Attachment> attachments) {}
}
