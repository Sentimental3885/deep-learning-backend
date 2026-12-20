package com.sentiexception.file.service;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.file.domain.model.DefaultAvatar;
import com.sentiexception.file.domain.vo.DownloadVO;
import com.sentiexception.file.strategy.FileDownloadAccess;
import com.sentiexception.framework.context.LoginPrincipal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FileDownloadService {
    private final BusinessFileService files;
    private final DefaultAvatarService defaultAvatar;
    private final List<FileDownloadAccess> access;

    public DownloadVO download(LoginPrincipal actor, long uploadId, String contextType, long contextId, boolean preview) {
        access.stream().filter(policy -> policy.contextType().equals(contextType)).findFirst()
                .orElseThrow(() -> new BizException(BizCode.FILE_NOT_FOUND))
                .requireAccess(actor, contextId, uploadId);
        if ("AVATAR".equals(contextType) && uploadId == DefaultAvatar.ID) {
            return defaultAvatar.download(preview);
        }
        return files.download(uploadId, preview);
    }
}
