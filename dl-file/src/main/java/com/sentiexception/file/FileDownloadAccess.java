package com.sentiexception.file;

import com.sentiexception.framework.auth.LoginPrincipal;

public interface FileDownloadAccess {
    String contextType();

    void requireAccess(LoginPrincipal actor, long contextId, long uploadId);
}
