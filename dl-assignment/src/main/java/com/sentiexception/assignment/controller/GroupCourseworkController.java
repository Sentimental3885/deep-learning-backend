package com.sentiexception.assignment.controller;

import com.sentiexception.assignment.domain.dto.ArtifactDTO;
import com.sentiexception.assignment.domain.dto.GroupLeaderDTO;
import com.sentiexception.assignment.domain.dto.GroupNameDTO;
import com.sentiexception.assignment.domain.dto.GroupSubmissionDTO;
import com.sentiexception.assignment.domain.dto.TaskAssigneeDTO;
import com.sentiexception.assignment.domain.dto.TaskDTO;
import com.sentiexception.assignment.domain.dto.TaskStatusDTO;
import com.sentiexception.assignment.domain.vo.ArtifactVO;
import com.sentiexception.assignment.domain.vo.GroupSummaryVO;
import com.sentiexception.assignment.domain.vo.SubmissionVO;
import com.sentiexception.assignment.domain.vo.TaskVO;
import com.sentiexception.assignment.service.GroupArtifactService;
import com.sentiexception.assignment.service.GroupCourseworkService;
import com.sentiexception.assignment.service.GroupTaskService;
import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/academic/offerings/{offeringId}/assignments/{assignmentId}")
@RequiredArgsConstructor
public class GroupCourseworkController {
    private static final String GROUP_SCOPE = "/groups/{groupId}";
    private final GroupCourseworkService service;
    private final GroupTaskService tasks;
    private final GroupArtifactService artifacts;

    @GetMapping("/groups")
    public Result<List<GroupSummaryVO>> groups(@PathVariable long offeringId, @PathVariable long assignmentId) {
        return Result.success(service.groups(offeringId, assignmentId));
    }

    @PostMapping("/groups")
    public Result<GroupSummaryVO> create(@PathVariable long offeringId, @PathVariable long assignmentId,
                                         @RequestBody GroupNameDTO input) {
        return Result.success(service.create(offeringId, assignmentId, input));
    }

    @PutMapping(GROUP_SCOPE + "/members/{userId}")
    public Result<GroupSummaryVO> addMember(@PathVariable long offeringId, @PathVariable long assignmentId,
                                            @PathVariable long groupId, @PathVariable long userId) {
        return Result.success(service.addMember(offeringId, assignmentId, groupId, userId));
    }

    @GetMapping("/my-group")
    public Result<GroupSummaryVO> mine(@PathVariable long offeringId, @PathVariable long assignmentId) {
        return Result.success(service.mine(offeringId, assignmentId));
    }

    @GetMapping(GROUP_SCOPE + "/tasks")
    public Result<List<TaskVO>> tasks(@PathVariable long offeringId, @PathVariable long assignmentId,
                                      @PathVariable long groupId) {
        return Result.success(tasks.tasks(offeringId, assignmentId, groupId));
    }

    @PostMapping(GROUP_SCOPE + "/tasks")
    public Result<TaskVO> createTask(@PathVariable long offeringId, @PathVariable long assignmentId, @PathVariable long groupId,
                                     @RequestBody TaskDTO input) {
        return Result.success(tasks.createTask(offeringId, assignmentId, groupId, input));
    }

    @PatchMapping(GROUP_SCOPE + "/tasks/{taskId}/assignee")
    public Result<TaskVO> assign(@PathVariable long offeringId, @PathVariable long assignmentId, @PathVariable long groupId,
                                 @PathVariable long taskId, @RequestBody TaskAssigneeDTO input) {
        return Result.success(tasks.assign(offeringId, assignmentId, groupId, taskId, input));
    }

    @PatchMapping(GROUP_SCOPE + "/tasks/{taskId}/status")
    public Result<TaskVO> status(@PathVariable long offeringId, @PathVariable long assignmentId, @PathVariable long groupId,
                                 @PathVariable long taskId, @RequestBody TaskStatusDTO input) {
        return Result.success(tasks.status(offeringId, assignmentId, groupId, taskId, input));
    }

    @PutMapping(GROUP_SCOPE + "/leader")
    public Result<GroupSummaryVO> leader(@PathVariable long offeringId, @PathVariable long assignmentId, @PathVariable long groupId,
                                         @RequestBody GroupLeaderDTO input) {
        return Result.success(service.leader(offeringId, assignmentId, groupId, input));
    }

    @GetMapping(GROUP_SCOPE + "/artifacts")
    public Result<Page<ArtifactVO>> artifacts(@PathVariable long offeringId, @PathVariable long assignmentId, @PathVariable long groupId,
                                              @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        return Result.success(artifacts.artifacts(offeringId, assignmentId, groupId, page, size));
    }

    @PostMapping(GROUP_SCOPE + "/artifacts")
    public Result<ArtifactVO> addArtifact(@PathVariable long offeringId, @PathVariable long assignmentId, @PathVariable long groupId,
                                          @RequestBody ArtifactDTO input) {
        return Result.success(artifacts.addArtifact(offeringId, assignmentId, groupId, input));
    }

    @DeleteMapping(GROUP_SCOPE + "/artifacts/{artifactId}")
    public Result<Void> removeArtifact(@PathVariable long offeringId, @PathVariable long assignmentId,
                                       @PathVariable long groupId, @PathVariable long artifactId) {
        artifacts.removeArtifact(offeringId, assignmentId, groupId, artifactId);
        return Result.ok();
    }

    @GetMapping(GROUP_SCOPE + "/submission")
    public Result<SubmissionVO> submitted(@PathVariable long offeringId, @PathVariable long assignmentId,
                                          @PathVariable long groupId) {
        return Result.success(service.submitted(offeringId, assignmentId, groupId));
    }

    @PostMapping(GROUP_SCOPE + "/submission")
    public Result<SubmissionVO> submit(@PathVariable long offeringId, @PathVariable long assignmentId,
                                       @PathVariable long groupId, @RequestBody GroupSubmissionDTO input) {
        return Result.success(service.submit(offeringId, assignmentId, groupId, input));
    }
}
