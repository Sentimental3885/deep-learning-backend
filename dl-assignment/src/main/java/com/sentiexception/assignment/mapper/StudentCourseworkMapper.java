package com.sentiexception.assignment.mapper;

import com.sentiexception.assignment.domain.query.AssignmentItemRow;
import com.sentiexception.assignment.domain.query.FeedbackItemRow;
import com.sentiexception.assignment.domain.vo.CourseworkCountsVO;
import com.sentiexception.framework.context.LoginPrincipal;
import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface StudentCourseworkMapper {

    Long pending(@Param("actor") LoginPrincipal actor, @Param("offeringId") long offeringId);

    CourseworkCountsVO counts(
            @Param("actor") LoginPrincipal actor,
            @Param("now") Instant now,
            @Param("nearUntil") Instant nearUntil);

    List<AssignmentItemRow> deadlines(
            @Param("actor") LoginPrincipal actor,
            @Param("start") Instant start,
            @Param("end") Instant end,
            @Param("unsubmittedOnly") boolean unsubmittedOnly);

    List<FeedbackItemRow> recentFeedback(@Param("actor") LoginPrincipal actor);
}
