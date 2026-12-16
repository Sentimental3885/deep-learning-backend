package com.sentiexception.system.service;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.framework.context.CurrentUser;
import com.sentiexception.system.component.AccountPasswords;
import com.sentiexception.system.domain.dto.CreateSchoolAdminDTO;
import com.sentiexception.system.domain.dto.SchoolDTO;
import com.sentiexception.system.domain.po.NewAccountPO;
import com.sentiexception.system.domain.vo.DirectoryAccountVO;
import com.sentiexception.system.domain.vo.SchoolOptionVO;
import com.sentiexception.system.mapper.SchoolDirectoryMapper;
import com.sentiexception.system.mapper.SchoolMapper;
import com.sentiexception.system.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SchoolManagementService {
    private final SchoolMapper schools;
    private final SchoolDirectoryMapper directory;
    private final SchoolDirectoryService directoryService;
    private final UserMapper users;
    private final AccountPasswords passwords;

    public SchoolOptionVO create(SchoolDTO input) {
        requireSuperAdmin();
        String name = schoolName(input);
        try {
            return new SchoolOptionVO(schools.insertSchool(name), name);
        } catch (DuplicateKeyException exception) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "学校名称已存在");
        }
    }

    public SchoolOptionVO rename(long schoolId, SchoolDTO input) {
        requireSuperAdmin();
        String name = schoolName(input);
        try {
            if (schools.rename(schoolId, name) == 0 && !directory.schoolExists(schoolId)) {
                throw new BizException(BizCode.RESOURCE_NOT_FOUND);
            }
            return new SchoolOptionVO(schoolId, name);
        } catch (DuplicateKeyException exception) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "学校名称已存在");
        }
    }

    @Transactional
    public long createAdmin(long schoolId, CreateSchoolAdminDTO input) {
        requireSuperAdmin();
        if (!directory.schoolExists(schoolId)) {
            throw new BizException(BizCode.RESOURCE_NOT_FOUND);
        }
        String stid = input.stid();
        if (stid == null || stid.isBlank() || stid.length() > 64 || !stid.equals(stid.strip())) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        var admin = new NewAccountPO(schoolId, stid, passwords.encode(input.temporaryPassword()),
                Role.SCHOOL_ADMIN.code());
        try {
            users.insert(admin);
            return admin.getId();
        } catch (DuplicateKeyException exception) {
            throw new BizException(BizCode.ACCOUNT_EXISTS, exception);
        }
    }

    public Page<DirectoryAccountVO> admins(long schoolId, int page, int size) {
        requireSuperAdmin();
        return directoryService.accounts(schoolId, Role.SCHOOL_ADMIN.code(), null, "", page, size);
    }

    private static String schoolName(SchoolDTO input) {
        String name = input.schoolName();
        if (name == null || name.isBlank() || name.length() > 128) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        return name.strip();
    }

    private static void requireSuperAdmin() {
        if (CurrentUser.require().role() != Role.SUPER_ADMIN) {
            throw new BizException(BizCode.FORBIDDEN);
        }
    }
}
