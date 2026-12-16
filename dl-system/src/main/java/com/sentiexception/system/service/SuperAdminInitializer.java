package com.sentiexception.system.service;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.system.component.AccountPasswords;
import com.sentiexception.system.domain.po.NewAccountPO;
import com.sentiexception.system.mapper.SchoolMapper;
import com.sentiexception.system.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "dl.init.admin.enabled", havingValue = "true")
public class SuperAdminInitializer implements ApplicationRunner {
    private final UserMapper users;
    private final SchoolMapper schools;
    private final AccountPasswords passwords;
    private final Environment environment;

    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public void run(ApplicationArguments args) {
        int role = Role.SUPER_ADMIN.code();
        // InnoDB 在可重复读下锁定查询范围，防止并发启动时重复创建。
        if (users.lockFirstByRole(role) != null) {
            log.info("已存在超级管理员，跳过初始化");
            return;
        }
        String school = environment.getProperty("dl.init.admin.school", "");
        String stid = environment.getProperty("dl.init.admin.stid", "");
        if (school.isBlank() || !school.equals(school.strip()) || school.length() > 128) {
            throw new IllegalStateException("DL_INIT_ADMIN_SCHOOL 需为 1–128 个字符，首尾不能有空白");
        }
        if (stid.isBlank() || !stid.equals(stid.strip()) || stid.length() > 64) {
            throw new IllegalStateException("DL_INIT_ADMIN_STID 需为 1–64 个字符，首尾不能有空白");
        }
        String hash;
        try {
            hash = passwords.encode(environment.getProperty("dl.init.admin.password"));
        } catch (BizException ex) {
            throw new IllegalStateException("DL_INIT_ADMIN_PASSWORD 不能为空，至少 12 个字符且最多 72 个 UTF-8 字节", ex);
        }
        Long schoolId = schools.findIdByName(school);
        if (schoolId == null) {
            schools.insertSchool(school);
            schoolId = schools.findIdByName(school);
        }
        try {
            users.insert(new NewAccountPO(schoolId, stid, hash, role));
        } catch (DuplicateKeyException ex) {
            throw new IllegalStateException("该校学工号已被占用，请更换 DL_INIT_ADMIN_STID", ex);
        }
        log.info("已创建超级管理员，首次登录后需修改密码");
    }
}
