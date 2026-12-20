package com.sentiexception.system.service;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.file.service.BusinessFileService;
import com.sentiexception.framework.context.LoginPrincipal;
import com.sentiexception.system.mapper.UserProfileMapper;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AvatarBindingService {
    private final UserProfileMapper profiles;
    private final BusinessFileService files;

    @Transactional
    public void replace(LoginPrincipal actor, Long uploadId) {
        long id = actor.userId();
        if (profiles.lockUser(id, actor.schoolId(), actor.authVersion()) == null) {
            throw new BizException(BizCode.SESSION_EXPIRED);
        }
        Long old = profiles.avatar(id);
        if (Objects.equals(old, uploadId)) return;
        if (uploadId != null) {
            files.bind(id, List.of(uploadId), Set.of(), file -> {});
            profiles.ensureProfile(id);
        }
        profiles.setAvatar(id, uploadId);
        if (old != null) files.release(old);
    }
}
