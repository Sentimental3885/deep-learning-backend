package com.sentiexception.assignment.mapper;

import com.sentiexception.assignment.domain.dto.GradeDTO;
import com.sentiexception.assignment.domain.query.GradeRow;
import com.sentiexception.assignment.domain.query.SubmissionRow;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface GradeMapper {

    int insertGrade(@Param("submissionId") long submissionId, @Param("input") GradeDTO input);

    int updateGrade(@Param("submissionId") long submissionId, @Param("input") GradeDTO input);

    int publishGrade(@Param("now") long now, @Param("submissionId") long submissionId);

    List<Long> findRecipients(@Param("submission") SubmissionRow submission);

    Optional<GradeRow> findGrade(@Param("id") long id);
}
