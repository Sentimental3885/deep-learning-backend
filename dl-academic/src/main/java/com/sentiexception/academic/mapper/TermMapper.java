package com.sentiexception.academic.mapper;

import com.sentiexception.academic.domain.dto.TermDTO;
import com.sentiexception.academic.domain.vo.TermVO;
import com.sentiexception.framework.jdbc.GeneratedIds;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class TermMapper {
    private final JdbcClient db;
    private static final String TERM_COLUMNS = "id, name, start_date AS startDate, end_date AS endDate, is_current AS `current`";

    public List<TermVO> findTerms(long schoolId) {
        return db.sql("SELECT " + TERM_COLUMNS + """
                 FROM academic_term WHERE school_id = :school ORDER BY start_date DESC, id DESC
                """).param("school", schoolId).query(TermVO.class).list();
    }

    public Optional<Long> lockSchool(long school) {
        return db.sql("SELECT id FROM school WHERE id = :id FOR UPDATE").param("id", school).query(Long.class)
                .optional();
    }

    public int clearCurrentTerm(long school) {
        return db.sql("UPDATE academic_term SET is_current = FALSE WHERE school_id = :school AND is_current = TRUE")
                    .param("school", school).update();
    }

    public long saveTerm(Long id, String name, TermDTO input, long school) {
        var statement = db.sql(id == null ? """
                INSERT INTO academic_term (name, start_date, end_date, is_current, school_id)
                VALUES (:name, :start, :end, :current, :school)
                """ : """
                UPDATE academic_term SET name = :name, start_date = :start, end_date = :end, is_current = :current
                WHERE id = :id AND school_id = :school
                """).param("name", name).param("start", input.startDate()).param("end", input.endDate())
                .param("current", input.current()).param("school", school);
        if (id == null) {
            return GeneratedIds.insert(statement);
        }
        statement.param("id", id).update();
        return id;
    }
}
