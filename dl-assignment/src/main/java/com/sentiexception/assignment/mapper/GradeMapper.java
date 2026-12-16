package com.sentiexception.assignment.mapper;

import com.sentiexception.assignment.domain.dto.GradeDTO;
import com.sentiexception.assignment.domain.po.GradePO;
import com.sentiexception.assignment.domain.query.SubmissionRow;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class GradeMapper {
    private final JdbcClient db;

    public int saveGrade(GradePO old, long submissionId, GradeDTO input) {
        return db.sql(old == null ? """
                INSERT INTO coursework_grade (submission_id, score, comment) VALUES (:id, :score, :comment)
                """ : "UPDATE coursework_grade SET score = :score, comment = :comment WHERE submission_id = :id")
                .param("id", submissionId).param("score", input.score()).param("comment", input.comment()).update();
    }

    public int publishGrade(long now, long submissionId) {
        return db.sql("UPDATE coursework_grade SET published_at_ms = :now WHERE submission_id = :id")
                    .param("now", now).param("id", submissionId).update();
    }

    public List<Long> findRecipients(SubmissionRow submission) {
        return db.sql("SELECT user_id FROM coursework_group_member WHERE group_id = :group ORDER BY user_id")
                            .param("group", submission.groupId()).query(Long.class).list();
    }

    public Optional<GradePO> findGrade(long id) {
        return db.sql("SELECT score, comment, published_at_ms AS publishedAtMs FROM coursework_grade WHERE submission_id = :id")
                .param("id", id).query(GradePO.class).optional();
    }
}
