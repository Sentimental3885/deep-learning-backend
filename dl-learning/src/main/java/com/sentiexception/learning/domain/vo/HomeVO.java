package com.sentiexception.learning.domain.vo;

import com.sentiexception.assignment.domain.vo.AssignmentItemVO;
import com.sentiexception.assignment.domain.vo.FeedbackItemVO;
import java.time.LocalDate;
import java.util.List;

public record HomeVO(LocalDate weekStart, List<LearningDayVO> days, LearningCountsVO counts, List<AssignmentItemVO> upcomingAssignments,
                     List<TodoVO> todos, List<FeedbackItemVO> recentFeedback) {}
