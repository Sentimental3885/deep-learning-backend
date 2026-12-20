package com.sentiexception.system.service;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.framework.context.LoginPrincipal;
import com.sentiexception.system.component.AccountPasswords;
import com.sentiexception.system.domain.dto.CreateAccountDTO;
import com.sentiexception.system.domain.model.AccountSnapshot;
import com.sentiexception.system.domain.po.NewAccountPO;
import com.sentiexception.system.mapper.SchoolMapper;
import com.sentiexception.system.mapper.UserMapper;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountManagementService {
    private final UserMapper users;
    private final SchoolMapper schools;
    private final AccountPasswords passwords;

    @Transactional
    public List<Long> createAccounts(LoginPrincipal actor, long schoolId, List<CreateAccountDTO> requests) {
        checkSchoolScope(actor, schoolId);
        if (requests == null || requests.isEmpty() || requests.size() > 100) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        if (schools.lockSchool(schoolId) == null) {
            throw new BizException(BizCode.ACCOUNT_NOT_FOUND);
        }
        List<Long> ids = new ArrayList<>(requests.size());
        try {
            for (CreateAccountDTO request : requests) {
                ids.add(createAccount(schoolId, request));
            }
        } catch (DuplicateKeyException exception) {
            throw new BizException(BizCode.ACCOUNT_EXISTS, exception);
        }
        return ids;
    }

    public void resetPassword(LoginPrincipal actor, long schoolId, long userId, String temporaryPassword) {
        checkSchoolScope(actor, schoolId);
        if (users.resetPassword(schoolId, userId, passwords.encode(temporaryPassword)) == 0) {
            throw new BizException(BizCode.ACCOUNT_NOT_FOUND);
        }
    }

    public void setStatus(LoginPrincipal actor, long schoolId, long userId, Integer status) {
        checkSchoolScope(actor, schoolId);
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        if (users.setStatus(schoolId, userId, status) == 0) {
            throw new BizException(BizCode.ACCOUNT_NOT_FOUND);
        }
    }

    public void validateNewPassword(String password) {
        passwords.validateNew(password);
    }

    @Transactional
    public void recoverPassword(AccountSnapshot account, String email, String newPassword, String ip) {
        var credentials = users.findCredentials(account.schoolId(), account.stid());
        if (credentials == null || credentials.userId() != account.userId()
                || credentials.authVersion() != account.authVersion()) {
            throw new BizException(BizCode.EMAIL_CODE_INVALID);
        }
        if (passwords.matches(newPassword, credentials.passwordHash())) {
            throw new BizException(BizCode.INVALID_REQUEST, "新密码必须不同于当前密码，请重新获取验证码");
        }
        if (users.recoverPassword(account, email, passwords.encode(newPassword)) != 1) {
            throw new BizException(BizCode.EMAIL_CODE_INVALID);
        }
        users.logSecurityAction(account.userId(), account.schoolId(), "RESET_PASSWORD", ip);
    }

    public void changePassword(LoginPrincipal principal, String currentPassword, String newPassword) {
        verifyPassword(principal, currentPassword);
        if (currentPassword.equals(newPassword)) {
            throw new BizException(BizCode.INVALID_REQUEST, "新密码必须不同于当前密码");
        }
        if (users.changePassword(principal.userId(), principal.authVersion(), passwords.encode(newPassword)) == 0) {
            throw new BizException(BizCode.ACCOUNT_CHANGED);
        }
    }

    public void verifyPassword(LoginPrincipal principal, String currentPassword) {
        var account = users.findAccount(principal.userId());
        if (account == null || !account.enabled() || account.schoolId() != principal.schoolId()
                || account.authVersion() != principal.authVersion()) {
            throw new BizException(BizCode.SESSION_EXPIRED);
        }
        var credentials = users.findCredentials(account.schoolId(), account.stid());
        if (credentials == null || credentials.userId() != principal.userId()
                || credentials.authVersion() != principal.authVersion()) {
            throw new BizException(BizCode.SESSION_EXPIRED);
        }
        if (!passwords.matches(currentPassword, credentials.passwordHash())) {
            throw new BizException(BizCode.LOGIN_FAILED);
        }
    }

    private long createAccount(long schoolId, CreateAccountDTO request) {
        if (request == null || request.role() == null || request.stid() == null || request.stid().isBlank()
                || request.stid().length() > 64 || !request.stid().equals(request.stid().strip())
                || request.name() == null || request.name().isBlank() || request.name().length() > 64) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        int role = request.role();
        if (role == Role.STUDENT.code()) {
            if (request.clazzId() == null || users.findClassInSchool(request.clazzId(), schoolId) == null) {
                throw new BizException(BizCode.INVALID_REQUEST, "班级不存在或不属于该学校");
            }
        } else if (role != Role.TEACHER.code() || request.clazzId() != null) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        var account = new NewAccountPO(schoolId, request.stid(), passwords.encode(request.temporaryPassword()), role);
        users.insert(account);
        if (role == Role.STUDENT.code()) {
            users.insertStudent(account.getId(), request.clazzId(), request.name());
        } else {
            users.insertTeacher(account.getId(), request.name());
        }
        return account.getId();
    }

    private static void checkSchoolScope(LoginPrincipal actor, long schoolId) {
        if (schoolId <= 0) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        if (actor.role() == Role.SUPER_ADMIN
                || (actor.role() == Role.SCHOOL_ADMIN && actor.schoolId() == schoolId)) {
            return;
        }
        throw new BizException(BizCode.FORBIDDEN);
    }
}
