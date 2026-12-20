package com.sentiexception.system.service;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.file.service.AvatarImageService;
import com.sentiexception.file.service.AvatarUrlService;
import com.sentiexception.framework.context.LoginPrincipal;
import com.sentiexception.system.domain.query.UserProfileRow;
import com.sentiexception.system.domain.dto.UpdateProfileDTO;
import com.sentiexception.system.domain.vo.UserProfileVO;
import com.sentiexception.system.mapper.UserProfileMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserProfileService {
    private final UserProfileMapper profiles;
    private final AvatarUrlService avatars;
    private final AvatarImageService images;
    private final AvatarBindingService bindings;

    public UserProfileVO profile(LoginPrincipal actor) {
        return present(load(actor));
    }

    private UserProfileVO present(UserProfileRow row) {
        return UserProfileVO.from(row, avatars.forProfile(row.avatarUploadId()));
    }

    private UserProfileRow load(LoginPrincipal actor) {
        var profile = profiles.find(actor.userId(), actor.schoolId());
        if (profile == null) throw new BizException(BizCode.SESSION_EXPIRED);
        return profile;
    }

    @Transactional
    public UserProfileVO update(LoginPrincipal actor, UpdateProfileDTO body) {
        String nickname = text(body.nickname(), 32, false);
        String bio = text(body.bio(), 255, true);
        Integer gender = body.gender();
        if (nickname == null && bio == null && gender == null) {
            throw new BizException(BizCode.INVALID_REQUEST, "请至少填写一项个人资料");
        }
        if (gender != null && (gender < 0 || gender > 2
                || actor.role() != Role.STUDENT && actor.role() != Role.TEACHER)) {
            throw new BizException(BizCode.INVALID_REQUEST, "性别仅适用于师生，取值为 0、1 或 2");
        }
        long id = actor.userId();
        if (profiles.lockUser(id, actor.schoolId(), actor.authVersion()) == null) {
            throw new BizException(BizCode.SESSION_EXPIRED);
        }
        if (gender != null) {
            if (load(actor).gender() == null) {
                throw new BizException(BizCode.ACCOUNT_CHANGED, "缺少师生档案，请联系学校管理员");
            }
            if (actor.role() == Role.STUDENT) profiles.updateStudentGender(id, gender);
            else profiles.updateTeacherGender(id, gender);
        }
        if (nickname != null || bio != null) {
            profiles.ensureProfile(id);
            profiles.updateText(id, nickname, bio);
        }
        return profile(actor);
    }

    public UserProfileVO setAvatar(LoginPrincipal actor, Long uploadId) {
        if (uploadId == null || uploadId <= 0) throw new BizException(BizCode.INVALID_REQUEST);
        var current = load(actor);
        if (uploadId.equals(current.avatarUploadId())) return present(current);
        images.validate(actor.userId(), uploadId);
        bindings.replace(actor, uploadId);
        return profile(actor);
    }

    public UserProfileVO removeAvatar(LoginPrincipal actor) {
        bindings.replace(actor, null);
        return profile(actor);
    }

    private static String text(String value, int limit, boolean multiline) {
        if (value == null) return null;
        String result = value.strip();
        if (result.codePointCount(0, result.length()) > limit || result.codePoints().anyMatch(
                c -> Character.isISOControl(c) && !(multiline && (c == '\n' || c == '\r')))) {
            throw new BizException(BizCode.INVALID_REQUEST, "个人资料超长或包含非法字符");
        }
        return result;
    }
}
