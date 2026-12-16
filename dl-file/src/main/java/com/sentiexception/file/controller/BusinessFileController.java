package com.sentiexception.file.controller;

import com.sentiexception.common.result.Result;
import com.sentiexception.file.domain.vo.DownloadVO;
import com.sentiexception.file.service.BusinessFileService;
import com.sentiexception.file.service.FileDownloadService;
import com.sentiexception.framework.context.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class BusinessFileController {
    private final BusinessFileService files;
    private final FileDownloadService downloads;

    @DeleteMapping("/uploads/drafts/{uploadId}")
    public Result<Void> deleteDraft(@PathVariable long uploadId) {
        files.deleteDraft(CurrentUser.require().userId(), uploadId);
        return Result.ok();
    }

    @GetMapping("/{uploadId}/download")
    public Result<DownloadVO> download(@PathVariable long uploadId, @RequestParam String contextType,
                                       @RequestParam long contextId,
                                       @RequestParam(defaultValue = "false") boolean preview) {
        return Result.success(downloads.download(CurrentUser.require(), uploadId, contextType, contextId, preview));
    }
}
