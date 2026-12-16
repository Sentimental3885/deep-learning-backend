package com.sentiexception.boot;

import com.sentiexception.academic.mapper.TermMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "DL_AUTH_TEST_JDBC_URL", matches = ".+")
@SpringBootTest(properties = {
        "spring.datasource.url=${DL_AUTH_TEST_JDBC_URL:}",
        "spring.datasource.username=${DL_AUTH_TEST_DB_USER:root}",
        "spring.datasource.password=${DL_AUTH_TEST_DB_PASSWORD:}",
        "dl.auth.jwt-secret=MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE="
})
class MapperConcurrencyIntegrationTests {
    @Autowired private JdbcTemplate db;
    @Autowired private TermMapper terms;
    @Autowired private PlatformTransactionManager transactions;

    @Test
    void schoolLockExcludesAnotherTransactionUntilCommit() {
        String school = UUID.randomUUID().toString();
        db.update("INSERT INTO school (school_name) VALUES (?)", school);
        try {
            long id = db.queryForObject("SELECT id FROM school WHERE school_name = ?", Long.class, school);
            var other = new TransactionTemplate(transactions);
            other.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            String probe = "SELECT id FROM school WHERE id = ? FOR UPDATE NOWAIT";
            new TransactionTemplate(transactions).executeWithoutResult(tx -> {
                assertEquals(id, terms.lockSchool(id).orElseThrow());
                var error = assertThrows(DataAccessException.class, () ->
                        other.execute(status -> db.queryForObject(probe, Long.class, id)));
                var sql = assertInstanceOf(SQLException.class, error.getMostSpecificCause());
                assertEquals(3572, sql.getErrorCode(), "MySQL NOWAIT lock conflict");
            });
            Long acquired = other.execute(status -> db.queryForObject(probe, Long.class, id));
            assertEquals(id, acquired);
        } finally {
            db.update("DELETE FROM school WHERE school_name = ?", school);
        }
    }
}
