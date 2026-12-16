package com.sentiexception.assignment.strategy;

import com.sentiexception.academic.service.OfferingAccessService;
import com.sentiexception.assignment.mapper.SubmissionMapper;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.file.strategy.FileDownloadAccess;
import com.sentiexception.framework.context.LoginPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SubmissionDownloadAccess implements FileDownloadAccess {
    private final SubmissionMapper mapper;
    private final OfferingAccessService access;

    @Override
    public String contextType() {
        return "SUBMISSION";
    }

    @Override
    public void requireAccess(LoginPrincipal actor, long contextId, long uploadId) {
        var target = mapper.findDownloadTarget(contextId, uploadId)
                .orElseThrow(() -> new BizException(BizCode.FILE_NOT_FOUND));
        if (actor.role() == Role.TEACHER) {
            access.requireTeacher(actor, target.offeringId());
        } else if (actor.role() == Role.STUDENT && (target.groupId() == null ? actor.userId() == target.userId()
                : mapper.findMember(target, actor).isPresent())) {
            access.requireMember(actor, target.offeringId());
        } else {
            throw new BizException(BizCode.FILE_NOT_FOUND);
        }
    }
}
