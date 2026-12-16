package com.sentiexception.learning.domain.vo;

import com.sentiexception.assignment.domain.vo.AssignmentItemVO;
import java.time.LocalDate;
import java.util.List;

public record CalendarDayVO(LocalDate date, int capacityMinutes, long plannedMinutes, boolean overCapacity,
                            List<PlanVO> plans, List<AssignmentItemVO> assignmentDeadlines) {}
