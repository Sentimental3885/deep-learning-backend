package com.sentiexception.assignment.domain.vo;

import java.util.List;

public record GroupSummaryVO(long id, String name, Long leaderUserId, List<MemberVO> members, long completedTasks,
                             long totalTasks, String submissionStatus) {}
