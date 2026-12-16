package com.sentiexception.boot;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sentiexception.academic.domain.po.CoursePO;
import com.sentiexception.academic.mapper.CourseMapper;
import com.sentiexception.system.mapper.SchoolDirectoryMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "DL_AUTH_TEST_JDBC_URL", matches = ".+")
@SpringBootTest(properties = {
        "spring.datasource.url=${DL_AUTH_TEST_JDBC_URL:}",
        "spring.datasource.username=${DL_AUTH_TEST_DB_USER:root}",
        "spring.datasource.password=${DL_AUTH_TEST_DB_PASSWORD:}",
        "dl.auth.jwt-secret=MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE="
})
@Transactional
class MapperPersistenceIntegrationTests {
    @Autowired private JdbcTemplate db;
    @Autowired private CourseMapper courses;
    @Autowired private SchoolDirectoryMapper directory;

    @Test
    void generatedKeysPaginationAndScopedUpdatesUseTheSameTransaction() {
        String school = UUID.randomUUID().toString();
        db.update("INSERT INTO school (school_name) VALUES (?)", school);
        long owner = db.queryForObject("SELECT id FROM school WHERE school_name = ?", Long.class, school);
        var first = CoursePO.builder().schoolId(owner).name("数据库").code("CS1").description("简介").build();
        var second = CoursePO.builder().schoolId(owner).name("数据库实验").code("CS2").build();
        assertEquals(1, courses.insert(first));
        assertEquals(1, courses.insert(second));
        assertNotEquals(first.getId(), second.getId());
        var page = courses.findCourses(new Page<>(2, 1), owner, "%数据库%");
        assertEquals(2, page.getTotal());
        assertEquals(1, page.getRecords().size());
        assertEquals(first.getId(), page.getRecords().getFirst().id());
        assertEquals(0, courses.updateCourse(first.getId(), "CS1", "误改", null, owner + 1));
        assertEquals("简介", courses.selectById(first.getId()).getDescription());
        assertEquals(1, courses.updateCourse(first.getId(), "CS1", "数据库", null, owner));
        assertNull(courses.selectById(first.getId()).getDescription());
        long majorId = directory.insertMajor(owner, "软件工程");
        assertEquals(majorId, directory.majors(new Page<>(1, 10), owner).getRecords().getFirst().id());
        assertEquals(1, courses.deleteById(second.getId()));
        assertNull(courses.selectById(second.getId()));
    }
}
