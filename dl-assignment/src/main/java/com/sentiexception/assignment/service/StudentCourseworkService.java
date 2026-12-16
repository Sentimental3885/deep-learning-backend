package com.sentiexception.assignment.service;

import com.sentiexception.academic.api.OfferingAssignmentCounts;
import com.sentiexception.assignment.domain.query.AssignmentItemRow;
import com.sentiexception.assignment.domain.query.FeedbackItemRow;
import com.sentiexception.assignment.domain.vo.AssignmentItemVO;
import com.sentiexception.assignment.domain.vo.CourseworkCountsVO;
import com.sentiexception.assignment.domain.vo.FeedbackItemVO;
import com.sentiexception.assignment.mapper.StudentCourseworkMapper;
import com.sentiexception.framework.context.LoginPrincipal;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class StudentCourseworkService implements OfferingAssignmentCounts {
    private final StudentCourseworkMapper mapper;

    @Override
    public long pending(LoginPrincipal actor, long offeringId) {
        return mapper.pending(actor, offeringId);
    }

    public CourseworkCountsVO counts(LoginPrincipal actor, Instant now, Instant nearUntil) {
        return mapper.counts(actor, now, nearUntil);
    }

    public List<AssignmentItemVO> deadlines(LoginPrincipal actor, Instant start, Instant end, boolean unsubmittedOnly) {
        return mapper.deadlines(actor, start, end, unsubmittedOnly).stream().map(AssignmentItemRow::view).toList();
    }

    public List<FeedbackItemVO> recentFeedback(LoginPrincipal actor) {
        return mapper.recentFeedback(actor).stream().map(FeedbackItemRow::view).toList();
    }
}
