package com.sentiexception.file.web;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Result;
import com.sentiexception.file.BusinessFiles;
import com.sentiexception.file.FileDownloadAccess;
import com.sentiexception.framework.auth.CurrentUser;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/files")
class BusinessFileController {
    private final BusinessFiles files;
    private final List<FileDownloadAccess> access;

    BusinessFileController(BusinessFiles files, List<FileDownloadAccess> access) {
        this.files = files;
        this.access = access;
    }

    @DeleteMapping("/uploads/drafts/{uploadId}")
    Result<Void> deleteDraft(@PathVariable long uploadId) {
        files.deleteDraft(CurrentUser.require().userId(), uploadId);
        return Result.ok();
    }

    @GetMapping("/{uploadId}/download")
    Result<BusinessFiles.Download> download(@PathVariable long uploadId, @RequestParam String contextType,
                                             @RequestParam long contextId,
                                             @RequestParam(defaultValue = "false") boolean preview) {
        access.stream().filter(policy -> policy.contextType().equals(contextType)).findFirst()
                .orElseThrow(() -> new BizException(BizCode.FILE_NOT_FOUND))
                .requireAccess(CurrentUser.require(), contextId, uploadId);
        return Result.success(files.download(uploadId, preview));
    }
}
