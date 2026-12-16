package com.sentiexception.assignment.service;

import com.sentiexception.academic.service.OfferingAccessService;
import com.sentiexception.assignment.domain.dto.SubmissionDTO;
import com.sentiexception.assignment.domain.enums.AssignmentType;
import com.sentiexception.assignment.domain.po.SubmissionPO;
import com.sentiexception.assignment.domain.query.AssignmentRow;
import com.sentiexception.assignment.domain.query.GradeRow;
import com.sentiexception.assignment.domain.query.SubmissionRow;
import com.sentiexception.assignment.domain.vo.GradeDetailsVO;
import com.sentiexception.assignment.domain.vo.SubmissionVO;
import com.sentiexception.assignment.mapper.GradeMapper;
import com.sentiexception.assignment.mapper.SubmissionMapper;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.file.domain.vo.AttachmentVO;
import com.sentiexception.file.service.BusinessFileService;
import com.sentiexception.framework.context.CurrentUser;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SubmissionService {

    private static final Set<String> ATTACHMENT_TYPES = Set.of(
            "application/pdf", "application/zip", "application/x-zip-compressed",
            "application/msword", "application/vnd.ms-excel", "application/vnd.ms-powerpoint",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation");
    private final AssignmentService assignments;
    private final SubmissionMapper mapper;
    private final OfferingAccessService access;
    private final BusinessFileService files;
    private final GradeMapper grades;
    private final long maxFileBytes;

    SubmissionService(AssignmentService assignments, SubmissionMapper mapper, OfferingAccessService access, BusinessFileService files, GradeMapper grades,
                         @Value("${dl.assignment.max-file-bytes:20971520}") long maxFileBytes) {
        this.mapper = mapper;
        this.assignments = assignments;
        this.access = access;
        this.files = files;
        this.grades = grades;
        this.maxFileBytes = maxFileBytes;
    }

    public SubmissionVO mine(long offeringId, long assignmentId) {
        var actor = CurrentUser.require();
        access.requireMember(actor, offeringId);
        assignments.require(offeringId, assignmentId, true, false);
        return findMine(assignmentId, actor.userId()).map(row -> view(row, false)).orElse(null);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SubmissionVO submit(long offeringId, long assignmentId, SubmissionDTO input) {
        var actor = CurrentUser.require();
        access.requireMember(actor, offeringId);
        var assignment = assignments.require(offeringId, assignmentId, true, true);
        if (assignment.type() != AssignmentType.INDIVIDUAL) {
            throw new BizException(BizCode.INVALID_REQUEST, "小组作业须由组长发起总提交");
        }
        List<Long> uploads = input.uploadIds() == null ? List.of() : input.uploadIds();
        return save(actor.userId(), assignment, null, input.clientRequestId(),
                input.description(), uploads, Set.of());
    }

    public SubmissionVO save(long userId, AssignmentRow assignment, Long groupId, UUID clientRequestId,
                             String content, List<Long> uploads, Set<Long> sharedUploads) {
        String description = content == null ? "" : content.strip();
        if (clientRequestId == null || uploads.size() > 3 || AssignmentService.tooLong(description)
                || (description.isEmpty() && uploads.isEmpty())) {
            throw new BizException(BizCode.INVALID_REQUEST, "请提供提交说明或附件，附件最多三个");
        }
        String requestId = clientRequestId.toString();
        long assignmentId = assignment.id();
        var existing = groupId == null ? findMine(assignmentId, userId) : findGroup(assignmentId, groupId);
        if (existing.isPresent()) {
            var row = existing.get();
            if (row.requestId().equals(requestId) && row.description().equals(description)
                    && attachmentIds(row.id()).equals(uploads)) {
                return view(row, false);
            }
            throw new BizException(BizCode.BUSINESS_CONFLICT, "该作业已有正式提交");
        }
        long now = System.currentTimeMillis();
        if (now >= assignment.dueAtMs()) {
            throw new BizException(BizCode.SUBMISSION_CLOSED);
        }
        files.bind(userId, uploads, sharedUploads, this::validateAttachment);
        sharedUploads.forEach(id -> validateAttachment(files.attachment(id)));
        var entity = SubmissionPO.builder()
                .assignmentId(assignmentId)
                .userId(userId)
                .groupId(groupId)
                .clientRequestId(requestId)
                .description(description)
                .submittedAtMs(now)
                .build();
        mapper.insert(entity);
        long id = entity.getId();
        for (int position = 0; position < uploads.size(); position++) {
            mapper.insertAttachment(id, uploads.get(position), position);
        }
        return view(new SubmissionRow(id, assignmentId, userId, groupId, requestId, description, now), false);
    }

    public Page<SubmissionVO> list(long offeringId, long assignmentId, int page, int size) {
        access.requireTeacher(CurrentUser.require(), offeringId);
        assignments.require(offeringId, assignmentId, false, false);
        long offset = Page.offset(page, size);
        long count = mapper.countSubmissions(assignmentId);
        var items = mapper.findSubmissions(assignmentId, size, offset).stream().map(row -> view(row, true)).toList();
        return new Page<>(items, count, page, size);
    }

    public SubmissionVO get(long offeringId, long assignmentId, long submissionId) {
        access.requireTeacher(CurrentUser.require(), offeringId);
        assignments.require(offeringId, assignmentId, false, false);
        return view(requireSubmission(assignmentId, submissionId), true);
    }

    java.util.Optional<SubmissionRow> findMine(long assignmentId, long userId) {
        return mapper.findMine(assignmentId, userId);
    }

    public java.util.Optional<SubmissionRow> findGroup(long assignmentId, long groupId) {
        return mapper.findGroup(assignmentId, groupId);
    }

    SubmissionRow requireSubmission(long assignmentId, long submissionId) {
        return mapper.findSubmission(assignmentId, submissionId)
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    private List<Long> attachmentIds(long id) {
        return mapper.attachmentIds(id);
    }

    public SubmissionVO view(SubmissionRow row, boolean forTeacher) {
        GradeRow grade = forTeacher ? grades.findGrade(row.id()).orElse(null) : null;
        String gradeStatus = grade == null ? "UNSCORED" : grade.publishedAtMs() == null ? "DRAFT" : "PUBLISHED";
        var attachments = attachmentIds(row.id()).stream().map(files::attachment).toList();
        return new SubmissionVO(row.id(), row.assignmentId(), row.userId(), row.groupId(), row.description(), attachments,
                Instant.ofEpochMilli(row.submittedMs()), forTeacher ? gradeStatus : null, grade == null ? null
                        : new GradeDetailsVO(grade.score(), grade.comment(), grade.publishedAtMs() == null ? null
                        : Instant.ofEpochMilli(grade.publishedAtMs())));
    }

    private void validateAttachment(AttachmentVO file) {
        if (file.fileSize() > maxFileBytes
                || (!file.mimeType().startsWith("image/") && !ATTACHMENT_TYPES.contains(file.mimeType()))) {
            throw new BizException(BizCode.FILE_UPLOAD_INVALID_REQUEST, "作业附件类型或大小不符合要求");
        }
    }
}
