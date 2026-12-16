package com.sentiexception.file.controller;

import com.sentiexception.common.result.Result;
import com.sentiexception.file.domain.dto.StartUploadDTO;
import com.sentiexception.file.domain.dto.UploadRequestDTO;
import com.sentiexception.file.domain.vo.StartUploadVO;
import com.sentiexception.file.service.FileUploadService;
import com.sentiexception.framework.context.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/files/uploads")
@RequiredArgsConstructor
public class FileUploadController {
    private final FileUploadService uploads;

    @PostMapping
    public Result<StartUploadVO> start(@RequestBody StartUploadDTO request) {
        return Result.success(uploads.initUpload(new UploadRequestDTO(CurrentUser.require().userId(),
                request.originalFilename(), request.sha256(), request.fileSize(), request.mimeType())));
    }

    @PostMapping("/{sessionId}/complete")
    public Result<Long> complete(@PathVariable String sessionId) {
        return Result.success(uploads.completeUpload(CurrentUser.require().userId(), sessionId));
    }

    @DeleteMapping("/{sessionId}")
    public Result<Void> cancel(@PathVariable String sessionId) {
        uploads.cancelUpload(CurrentUser.require().userId(), sessionId);
        return Result.ok();
    }
}
