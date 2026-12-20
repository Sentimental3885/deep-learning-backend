package com.sentiexception.system.controller;

import com.sentiexception.common.result.Result;
import com.sentiexception.framework.context.CurrentUser;
import com.sentiexception.system.domain.dto.SetAvatarDTO;
import com.sentiexception.system.domain.dto.UpdateProfileDTO;
import com.sentiexception.system.domain.vo.UserProfileVO;
import com.sentiexception.system.service.UserProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/system/me")
@RequiredArgsConstructor
public class UserProfileController {
    private final UserProfileService profiles;

    @GetMapping("/profile")
    public ResponseEntity<Result<UserProfileVO>> profile() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Result.success(profiles.profile(CurrentUser.require())));
    }

    @PatchMapping("/profile")
    public Result<UserProfileVO> update(@RequestBody UpdateProfileDTO body) {
        return Result.success(profiles.update(CurrentUser.require(), body));
    }

    @PutMapping("/avatar")
    public Result<UserProfileVO> setAvatar(@RequestBody SetAvatarDTO body) {
        return Result.success(profiles.setAvatar(CurrentUser.require(), body.uploadId()));
    }

    @DeleteMapping("/avatar")
    public Result<UserProfileVO> removeAvatar() {
        return Result.success(profiles.removeAvatar(CurrentUser.require()));
    }
}
