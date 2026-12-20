package com.sentiexception.system.strategy;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.file.strategy.FileDownloadAccess;
import com.sentiexception.framework.context.LoginPrincipal;
import com.sentiexception.system.mapper.UserProfileMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AvatarDownloadAccess implements FileDownloadAccess {
    private final UserProfileMapper profiles;

    @Override
    public String contextType() {
        return "AVATAR";
    }

    @Override
    public void requireAccess(LoginPrincipal actor, long contextId, long uploadId) {
        if (contextId != actor.userId() || !Long.valueOf(uploadId).equals(profiles.avatar(contextId))) {
            throw new BizException(BizCode.FILE_NOT_FOUND);
        }
    }
}
