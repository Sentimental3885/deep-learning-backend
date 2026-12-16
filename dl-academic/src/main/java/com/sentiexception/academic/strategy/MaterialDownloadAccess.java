package com.sentiexception.academic.strategy;

import com.sentiexception.academic.mapper.MaterialMapper;
import com.sentiexception.academic.service.OfferingAccessService;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.file.strategy.FileDownloadAccess;
import com.sentiexception.framework.context.LoginPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MaterialDownloadAccess implements FileDownloadAccess {
    private final MaterialMapper mapper;
    private final OfferingAccessService access;

    @Override
    public String contextType() {
        return "MATERIAL";
    }

    @Override
    public void requireAccess(LoginPrincipal actor, long contextId, long uploadId) {
        long offeringId = mapper.findDownloadOffering(contextId, uploadId, actor)
                .orElseThrow(() -> new BizException(BizCode.FILE_NOT_FOUND));
        access.requireMember(actor, offeringId);
    }
}
