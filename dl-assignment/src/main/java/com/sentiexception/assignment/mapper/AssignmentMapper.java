package com.sentiexception.assignment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sentiexception.assignment.domain.dto.AssignmentSaveDTO;
import com.sentiexception.assignment.domain.po.AssignmentPO;
import com.sentiexception.assignment.domain.query.AssignmentDetailRow;
import com.sentiexception.assignment.domain.query.AssignmentRow;
import com.sentiexception.framework.context.LoginPrincipal;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AssignmentMapper extends BaseMapper<AssignmentPO> {

    Long countAssignments(
            @Param("offeringId") long offeringId,
            @Param("student") boolean student,
            @Param("kind") String kind);

    List<AssignmentDetailRow> findAssignments(
            @Param("student") boolean student,
            @Param("actor") LoginPrincipal actor,
            @Param("offeringId") long offeringId,
            @Param("kind") String kind,
            @Param("size") int size,
            @Param("offset") long offset);

    Optional<AssignmentDetailRow> findAssignment(
            @Param("actor") LoginPrincipal actor,
            @Param("offeringId") long offeringId,
            @Param("assignmentId") long assignmentId);

    int updateAssignment(@Param("assignmentId") long assignmentId, @Param("input") AssignmentSaveDTO input);

    int publish(@Param("assignmentId") long assignmentId, @Param("now") long now);

    Optional<AssignmentRow> findById(
            @Param("lock") boolean lock,
            @Param("id") long id,
            @Param("offeringId") long offeringId,
            @Param("published") boolean published);
}
