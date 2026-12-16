package com.sentiexception.assignment.strategy;

import com.sentiexception.academic.service.OfferingAccessService;
import com.sentiexception.assignment.mapper.GroupCourseworkMapper;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.file.strategy.FileDownloadAccess;
import com.sentiexception.framework.context.LoginPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class GroupArtifactDownloadAccess implements FileDownloadAccess {
    private final GroupCourseworkMapper mapper;
    private final OfferingAccessService access;

    @Override
    public String contextType() {
        return "GROUP_ARTIFACT";
    }

    @Override
    public void requireAccess(LoginPrincipal actor, long contextId, long uploadId) {
        var target = mapper.findDownloadTarget(contextId, uploadId)
                .orElseThrow(() -> new BizException(BizCode.FILE_NOT_FOUND));
        if (actor.role() != Role.STUDENT) {
            throw new BizException(BizCode.FORBIDDEN);
        }
        access.requireMember(actor, target.offeringId());
        if (mapper.findMember(target.groupId(), actor.userId()).isEmpty()) {
            throw new BizException(BizCode.RESOURCE_NOT_FOUND);
        }
    }
}
