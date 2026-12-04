package com.sentiexception.file.web;

import com.sentiexception.common.result.Result;
import com.sentiexception.file.FileUploadService;
import com.sentiexception.file.domain.dto.UploadRequest;
import com.sentiexception.file.domain.vo.StartUploadResult;
import com.sentiexception.framework.auth.CurrentUser;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/files/uploads")
class FileUploadController {
    private final FileUploadService uploads;

    FileUploadController(FileUploadService uploads) {
        this.uploads = uploads;
    }

    @PostMapping
    Result<StartUploadResult> start(@RequestBody StartUpload request) {
        return Result.success(uploads.initUpload(new UploadRequest(CurrentUser.require().userId(),
                request.originalFilename(), request.sha256(), request.fileSize(), request.mimeType())));
    }

    @PostMapping("/{sessionId}/complete")
    Result<Long> complete(@PathVariable String sessionId) {
        return Result.success(uploads.completeUpload(CurrentUser.require().userId(), sessionId));
    }

    @DeleteMapping("/{sessionId}")
    Result<Void> cancel(@PathVariable String sessionId) {
        uploads.cancelUpload(CurrentUser.require().userId(), sessionId);
        return Result.ok();
    }

    record StartUpload(String originalFilename, String sha256, long fileSize, String mimeType) {
    }
}
