package com.sentiexception.system.account;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.framework.auth.LoginPrincipal;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class AccountManagementService {
    private final UserMapper users;
    private final SchoolMapper schools;
    private final AccountPasswords passwords;

    public AccountManagementService(UserMapper users, SchoolMapper schools, AccountPasswords passwords) {
        this.users = users;
        this.schools = schools;
        this.passwords = passwords;
    }

    @Transactional
    public List<Long> createAccounts(LoginPrincipal actor, long schoolId, List<CreateAccount> requests) {
        checkSchoolScope(actor, schoolId);
        if (requests == null || requests.isEmpty() || requests.size() > 100) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        if (schools.lockSchool(schoolId) == null) {
            throw new BizException(BizCode.ACCOUNT_NOT_FOUND);
        }
        List<Long> ids = new ArrayList<>(requests.size());
        try {
            for (CreateAccount request : requests) {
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

    public void changePassword(LoginPrincipal principal, String currentPassword, String newPassword) {
        var account = users.findAccount(principal.userId());
        if (account == null || !account.enabled() || account.authVersion() != principal.authVersion()) {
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
        if (currentPassword.equals(newPassword)) {
            throw new BizException(BizCode.INVALID_REQUEST, "新密码必须不同于当前密码");
        }
        if (users.changePassword(account.userId(), account.authVersion(), passwords.encode(newPassword)) == 0) {
            throw new BizException(BizCode.ACCOUNT_CHANGED);
        }
    }

    private long createAccount(long schoolId, CreateAccount request) {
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
        var account = new NewAccount(schoolId, request.stid(), passwords.encode(request.temporaryPassword()), role);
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

    public record CreateAccount(String stid, String name, Integer role, Long clazzId, String temporaryPassword) {
        @Override
        public String toString() {
            return "CreateAccount[role=" + role + "]";
        }
    }
}
