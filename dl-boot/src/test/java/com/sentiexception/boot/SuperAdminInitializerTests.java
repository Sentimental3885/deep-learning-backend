package com.sentiexception.boot;

import com.sentiexception.system.component.AccountPasswords;
import com.sentiexception.system.service.SuperAdminInitializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.url=jdbc:h2:mem:admin_test;MODE=MySQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.schema-locations=classpath:admin-schema.sql",
        "dl.auth.jwt-secret=MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE=",
        "dl.init.admin.enabled=true",
        "dl.init.admin.school=Demo",
        "dl.init.admin.stid=admin",
        "dl.init.admin.password=Fixture-Password-2026"
})
@Transactional
class SuperAdminInitializerTests {
    @Autowired private SuperAdminInitializer initializer;
    @Autowired private JdbcTemplate db;
    @Autowired private AccountPasswords passwords;

    @Test
    void startupCreatesAdminAndNeverResetsAnExistingDisabledAdmin() {
        String hash = db.queryForObject("""
                SELECT password_hash FROM `user` u JOIN school s ON u.school_id = s.id
                WHERE s.school_name = 'Demo' AND stid = 'admin' AND role = 0
                  AND status = 0 AND must_change_password = 1
                """, String.class);
        assertTrue(passwords.matches("Fixture-Password-2026", hash));
        db.update("UPDATE `user` SET status = 1, password_hash = 'changed', must_change_password = 0");
        db.update("UPDATE school SET school_name = 'Renamed'");
        initializer.run(null);
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM school", Integer.class));
        assertEquals("changed", db.queryForObject("SELECT password_hash FROM `user`", String.class));
    }

    @Test
    void reusesExistingSchoolAndRefusesToPromoteAnotherAccount() {
        db.update("DELETE FROM `user`");
        initializer.run(null);
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM school", Integer.class));
        db.update("UPDATE `user` SET role = 1");
        assertThrows(IllegalStateException.class, () -> initializer.run(null));
        assertEquals(1, db.queryForObject("SELECT role FROM `user`", Integer.class));
    }
}
