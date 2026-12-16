package com.sentiexception.file.strategy;

import com.sentiexception.framework.auth.LoginPrincipal;

public interface FileDownloadAccess {
    String contextType();

    void requireAccess(LoginPrincipal actor, long contextId, long uploadId);
}
