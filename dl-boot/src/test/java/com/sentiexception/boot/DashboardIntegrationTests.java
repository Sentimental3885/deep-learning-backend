package com.sentiexception.boot;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.framework.auth.AccessTokenAuthenticator;
import com.sentiexception.framework.context.*;
import com.sentiexception.statistics.service.DashboardService;
import com.sentiexception.statistics.component.RequestMetricsFilter;
import java.time.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={
 "spring.datasource.driver-class-name=org.h2.Driver",
 "spring.datasource.url=jdbc:h2:mem:dashboard;MODE=MySQL;DB_CLOSE_DELAY=-1",
 "spring.datasource.username=sa", "spring.datasource.password=",
 "spring.sql.init.mode=always", "spring.sql.init.schema-locations=classpath:dashboard-schema.sql",
 "dl.statistics.cache-enabled=false", "dl.init.admin.enabled=false",
 "dl.auth.jwt-secret=MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE="
})
@Transactional
class DashboardIntegrationTests {
    private static final String BASE="/api/admin/dashboard";
    @Autowired JdbcTemplate db;
    @Autowired DashboardService service;
    @Autowired RequestMetricsFilter filter;
    @MockitoBean AccessTokenAuthenticator authenticator;
    @MockitoBean StringRedisTemplate redis;
    private MockMvc mvc;
    @BeforeEach void setup(@Autowired WebApplicationContext context) {
        for (Role role:Role.values()) when(authenticator.authenticate(role.name()))
                .thenReturn(new LoginPrincipal(1,1,role,"session",1,false));
        mvc=MockMvcBuilders.webAppContextSetup(context).addFilters(filter)
                .defaultRequest(get("/").header("Authorization","Bearer SUPER_ADMIN")).build();
    }
    @AfterEach void clear() { CurrentUser.clear(); }

    @Test void scopesTotalsAndCountsGroupSubmissionOnce() throws Exception {
        seed();
        mvc.perform(get(BASE+"/overview"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.schoolCount").value(3))
            .andExpect(jsonPath("$.data.userCount").value(5))
            .andExpect(jsonPath("$.data.courseCount").value(2))
            .andExpect(jsonPath("$.data.offeringCount").value(3))
            .andExpect(jsonPath("$.data.assignmentCount").value(3))
            .andExpect(jsonPath("$.data.submissionCount").value(3))
            .andExpect(jsonPath("$.data.storageBytes").value(750));
        mvc.perform(get(BASE+"/overview").param("schoolId","1"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.schoolCount").value(1))
            .andExpect(jsonPath("$.data.userCount").value(4))
            .andExpect(jsonPath("$.data.assignmentCount").value(2))
            .andExpect(jsonPath("$.data.submissionCount").value(2))
            .andExpect(jsonPath("$.data.storageBytes").value(300));
    }

    @Test void keepsFixedBucketsAndDistinguishesUnpublishedGrades() throws Exception {
        seed();
        mvc.perform(get(BASE+"/distributions").param("schoolId","1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.userRoles[0].metric").value("SUPER_ADMIN"))
            .andExpect(jsonPath("$.data.userRoles[1].count").value(0))
            .andExpect(jsonPath("$.data.accountStatuses[1].count").value(1))
            .andExpect(jsonPath("$.data.assignmentTypes[1].count").value(1))
            .andExpect(jsonPath("$.data.submissionTypes[1].count").value(1))
            .andExpect(jsonPath("$.data.gradingStatuses[0].count").value(0))
            .andExpect(jsonPath("$.data.gradingStatuses[1].count").value(1))
            .andExpect(jsonPath("$.data.gradingStatuses[2].count").value(1));
    }

    @Test void deduplicatesAssetsButKeepsUploadCountsAndSchoolAttribution() throws Exception {
        seed();
        mvc.perform(get(BASE+"/resources").param("schoolId","1"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.uploadCount").value(3))
            .andExpect(jsonPath("$.data.assetCount").value(2))
            .andExpect(jsonPath("$.data.storageBytes").value(300))
            .andExpect(jsonPath("$.data.fileTypes[0].count").value(2))
            .andExpect(jsonPath("$.data.fileTypes[3].count").value(1))
            .andExpect(jsonPath("$.data.aiTurnCount").value(3))
            .andExpect(jsonPath("$.data.aiStatuses[2].count").value(1));
        mvc.perform(get(BASE+"/resources").param("schoolId","2"))
            .andExpect(jsonPath("$.data.storageBytes").value(100))
            .andExpect(jsonPath("$.data.aiTurnCount").value(1));
    }

    @Test void groupsInShanghaiTimeAndFillsMissingDays() throws Exception {
        seed();
        // Exact next midnight belongs to day two; the final exclusive boundary is outside the range.
        db.update("UPDATE coursework_submission SET submitted_at_ms=? WHERE id=1", ms("2025-01-02"));
        mvc.perform(get(BASE+"/trends").param("schoolId","1")
                .param("startDate","2025-01-01").param("endDate","2025-01-03"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.timezone").value("Asia/Shanghai"))
            .andExpect(jsonPath("$.data.points.length()").value(3))
            .andExpect(jsonPath("$.data.points[0].newUsers").value(1))
            .andExpect(jsonPath("$.data.points[1].newUsers").value(2))
            .andExpect(jsonPath("$.data.points[2].newUsers").value(0))
            .andExpect(jsonPath("$.data.points[0].publishedAssignments").value(1))
            .andExpect(jsonPath("$.data.points[0].submissions").value(0))
            .andExpect(jsonPath("$.data.points[1].submissions").value(2))
            .andExpect(jsonPath("$.data.points[2].aiTurns").value(1));
    }

    @Test void paginatesStableSchoolRankingAndIncludesEmptySchools() throws Exception {
        seed();
        mvc.perform(get(BASE+"/schools").param("sortBy","submissionCount").param("page","2").param("size","1"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.schools.total").value(3))
            .andExpect(jsonPath("$.data.schools.items[0].schoolId").value(2));
        mvc.perform(get(BASE+"/schools").param("page","3").param("size","1"))
            .andExpect(jsonPath("$.data.schools.items[0].schoolId").value(3))
            .andExpect(jsonPath("$.data.schools.items[0].userCount").value(0));
        mvc.perform(get(BASE+"/schools").param("page","2147483647").param("size","100"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.schools.items").isEmpty());
    }

    @Test void interpretsUtcDatetimeHistoryWithConfiguredOffset() {
        seed();
        db.update("UPDATE `user` SET create_time=TIMESTAMPADD(HOUR,-8,create_time)");
        CurrentUser.set(new LoginPrincipal(1,1,Role.SUPER_ADMIN,"s",1,false));
        org.springframework.test.util.ReflectionTestUtils.setField(service,"userTimeOffset","+00:00");
        try {
            var result=service.trends(1L,LocalDate.of(2025,1,1),LocalDate.of(2025,1,3));
            assertEquals(1,result.points().get(0).newUsers());
            assertEquals(2,result.points().get(1).newUsers());
            assertEquals(0,result.points().get(2).newUsers());
        } finally {
            org.springframework.test.util.ReflectionTestUtils.setField(service,"userTimeOffset","+08:00");
        }
    }

    @Test void returnsZerosWithoutBusinessData() throws Exception {
        mvc.perform(get(BASE+"/overview")).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.userCount").value(0)).andExpect(jsonPath("$.data.storageBytes").value(0));
        mvc.perform(get(BASE+"/resources")).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.aiTurnCount").value(0)).andExpect(jsonPath("$.data.fileTypes.length()").value(5));
        mvc.perform(get(BASE+"/trends")).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.points.length()").value(7));
    }

    @Test void rejectsInvalidScopeRangesPaginationAndSort() throws Exception {
        mvc.perform(get(BASE+"/overview").param("schoolId","0")).andExpect(status().isBadRequest());
        mvc.perform(get(BASE+"/overview").param("schoolId","999")).andExpect(status().isNotFound());
        mvc.perform(get(BASE+"/trends").param("startDate","2025-01-01")).andExpect(status().isBadRequest());
        mvc.perform(get(BASE+"/trends").param("startDate","2025-03-02").param("endDate","2025-03-01")).andExpect(status().isBadRequest());
        mvc.perform(get(BASE+"/trends").param("startDate","2025-01-01").param("endDate","2025-04-01")).andExpect(status().isBadRequest());
        mvc.perform(get(BASE+"/trends").param("startDate","9999-01-01").param("endDate","9999-01-01")).andExpect(status().isBadRequest());
        mvc.perform(get(BASE+"/schools").param("sortBy","userCount DESC")).andExpect(status().isBadRequest());
        mvc.perform(get(BASE+"/schools").param("size","101")).andExpect(status().isBadRequest());
    }

    @Test void allRoutesRequireSuperAdminAndServiceChecksDirectCalls() throws Exception {
        String[] paths={"/overview","/trends","/distributions","/schools","/resources","/runtime"};
        for(String path:paths) {
            mvc.perform(get(BASE+path).header("Authorization","")).andExpect(status().isUnauthorized());
            for(Role role:new Role[]{Role.SCHOOL_ADMIN,Role.TEACHER,Role.STUDENT}) {
                mvc.perform(get(BASE+path).header("Authorization","Bearer "+role.name())).andExpect(status().isForbidden());
            }
        }
        CurrentUser.set(new LoginPrincipal(1,1,Role.STUDENT,"s",1,false));
        assertThrows(BizException.class, ()->service.overview(null));
        assertThrows(BizException.class, ()->service.schools(1,10,"userCount"));
    }

    @Test void runtimeSurvivesUnavailableRedisAndDoesNotExposeConnectionDetails() throws Exception {
        mvc.perform(get(BASE+"/runtime")).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.mysql.status").value("UP"))
            .andExpect(jsonPath("$.data.redis.status").value("DOWN"))
            .andExpect(jsonPath("$.data.heapUsedBytes").isNumber())
            .andExpect(jsonPath("$.data.requests.minutes").isArray())
            .andExpect(jsonPath("$.data.redis.password").doesNotExist())
            .andExpect(jsonPath("$.data.mysql.url").doesNotExist());
    }

    private static long ms(String date) {
        return LocalDate.parse(date).atStartOfDay(ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli();
    }
    private void seed() {
        db.update("INSERT INTO school VALUES (1,'Alpha'),(2,'Beta'),(3,'Empty')");
        db.update("INSERT INTO `user` VALUES (1,1,0,0,'2025-01-01 23:59:59'),(2,1,2,1,'2025-01-02 00:00:00'),(3,1,3,0,'2025-01-02 23:59:59'),(4,2,3,0,'2025-01-02 12:00:00'),(5,1,3,0,'2025-01-04 00:00:00')");
        db.update("INSERT INTO academic_course VALUES (11,1),(21,2)");
        db.update("INSERT INTO academic_offering VALUES (101,11),(102,11),(201,21)");
        db.update("INSERT INTO coursework_assignment VALUES (1,101,'INDIVIDUAL',?),(2,102,'GROUP',?),(3,101,'INDIVIDUAL',NULL),(4,201,'INDIVIDUAL',?)",
                ms("2025-01-01"),ms("2025-01-02"),ms("2025-01-03"));
        db.update("INSERT INTO coursework_submission VALUES (1,1,3,NULL,?),(2,2,3,10,?),(3,4,4,NULL,?)",
                ms("2025-01-01"),ms("2025-01-02"),ms("2025-01-03"));
        db.update("INSERT INTO coursework_group_member VALUES (10,3),(10,5)");
        db.update("INSERT INTO coursework_grade VALUES (1,80,?),(2,90,NULL)",ms("2025-01-03"));
        db.update("INSERT INTO file_asset VALUES (1,100,'image/jpeg',0),(2,200,'application/pdf',0),(3,900,'image/png',2),(4,400,'video/mp4',0),(5,50,'text/plain',0)");
        db.update("INSERT INTO file_upload VALUES (1,3,1,1),(2,3,1,0),(3,4,1,1),(4,3,2,1),(5,3,3,1),(6,3,2,2),(7,3,5,2)");
        db.update("INSERT INTO ai_conversation VALUES (1,3),(2,4)");
        db.update("INSERT INTO ai_turn VALUES (1,1,'COMPLETED',?),(2,1,'FAILED',?),(3,1,'PENDING',?),(4,2,'COMPLETED',?)",
                ms("2025-01-01"),ms("2025-01-02"),ms("2025-01-03"),ms("2025-01-02"));
    }
}
