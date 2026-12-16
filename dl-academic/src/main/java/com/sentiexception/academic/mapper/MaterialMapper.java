package com.sentiexception.academic.mapper;

import com.sentiexception.academic.domain.dto.MaterialDTO;
import com.sentiexception.academic.domain.dto.MaterialVisibilityDTO;
import com.sentiexception.academic.domain.query.MaterialRow;
import com.sentiexception.common.auth.Role;
import com.sentiexception.framework.auth.LoginPrincipal;
import com.sentiexception.framework.jdbc.GeneratedIds;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class MaterialMapper {
    private static final String COLUMNS = """
            id, offering_id AS offeringId, type, title, description, teaching_week AS teachingWeek,
            question_count AS questionCount, knowledge_points AS knowledgePointsJson, published
            """;
    private static final String MATERIALS_SCOPE = """
                 FROM academic_material WHERE offering_id = :id
                 AND (:type IS NULL OR type = :type) AND (:manager OR published = TRUE)
                """;
    private final JdbcClient db;

    public int updateVisibility(MaterialVisibilityDTO input, long materialId, long offeringId) {
        return db.sql("UPDATE academic_material SET published = :value WHERE id = :id AND offering_id = :offering")
                .param("value", input.published()).param("id", materialId).param("offering", offeringId).update();
    }

    public Optional<Long> findDownloadOffering(long contextId, long uploadId, LoginPrincipal actor) {
        return db.sql("""
                SELECT m.offering_id FROM academic_material m JOIN academic_material_file f ON f.material_id = m.id
                WHERE m.id = :id AND f.upload_id = :upload AND (:manager OR m.published = TRUE)
                """).param("id", contextId).param("upload", uploadId)
                .param("manager", actor.role() != Role.STUDENT).query(Long.class).optional();
    }

    public long saveMaterial(Long id, long offeringId, MaterialDTO input, String title, String pointsJson) {
        var statement = db.sql(id == null ? """
                INSERT INTO academic_material (offering_id, type, title, description, teaching_week, question_count, knowledge_points)
                VALUES (:offering, :type, :title, :description, :week, :count, :points)
                """ : """
                UPDATE academic_material SET type = :type, title = :title, description = :description,
                       teaching_week = :week, question_count = :count, knowledge_points = :points
                WHERE id = :id AND offering_id = :offering
                """).param("offering", offeringId).param("type", input.type().name()).param("title", title)
                .param("description", input.description()).param("week", input.teachingWeek())
                .param("count", input.questionCount()).param("points", pointsJson);
        if (id == null) {
            return GeneratedIds.insert(statement);
        }
        statement.param("id", id).update();
        return id;
    }

    public int deleteAttachments(Long id) {
        return db.sql("DELETE FROM academic_material_file WHERE material_id = :id").param("id", id).update();
    }

    public int insertAttachment(Long id, List<Long> uploadIds, int position) {
        return db.sql("INSERT INTO academic_material_file (material_id, upload_id, position) VALUES (:id, :upload, :position)")
                    .param("id", id).param("upload", uploadIds.get(position)).param("position", position).update();
    }

    public List<Long> findAttachmentIds(long id) {
        return db.sql("SELECT upload_id FROM academic_material_file WHERE material_id = :id ORDER BY position")
                .param("id", id).query(Long.class).list();
    }

    public Optional<MaterialRow> findMaterial(long id, long offeringId, boolean publishedOnly) {
        return db.sql("SELECT " + COLUMNS + """
                 FROM academic_material WHERE id = :id AND offering_id = :offering AND (NOT :only OR published = TRUE)
                """).param("id", id).param("offering", offeringId).param("only", publishedOnly)
                .query(MaterialRow.class).optional();
    }

    public Long countMaterials(long offeringId, String name, LoginPrincipal actor) {
        return db.sql("SELECT COUNT(*)" + MATERIALS_SCOPE).param("id", offeringId).param("type", name)
                .param("manager", actor.role() != Role.STUDENT).query(Long.class).single();
    }

    public List<MaterialRow> findMaterials(long offeringId, String name, LoginPrincipal actor, int size, long offset) {
        return db.sql("SELECT " + COLUMNS + MATERIALS_SCOPE
                        + " ORDER BY teaching_week, id LIMIT :size OFFSET :offset")
                .param("id", offeringId).param("type", name).param("manager", actor.role() != Role.STUDENT)
                .param("size", size).param("offset", offset).query(MaterialRow.class).list();
    }
}
