package com.sentiexception.boot;

import com.sentiexception.system.account.AccountPasswords;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@EnabledIfEnvironmentVariable(named = "DL_AUTH_TEST_JDBC_URL", matches = ".+")
@SpringBootTest(properties = {
        "spring.datasource.url=${DL_AUTH_TEST_JDBC_URL:}",
        "spring.datasource.username=${DL_AUTH_TEST_DB_USER:root}",
        "spring.datasource.password=${DL_AUTH_TEST_DB_PASSWORD:}",
        "spring.data.redis.host=${DL_AUTH_TEST_REDIS_HOST:127.0.0.1}",
        "spring.data.redis.port=${DL_AUTH_TEST_REDIS_PORT:6379}",
        "spring.data.redis.password=${DL_AUTH_TEST_REDIS_PASSWORD:}",
        "spring.data.redis.database=${DL_AUTH_TEST_REDIS_DATABASE:0}",
        "dl.auth.jwt-secret=MDEyMzQ1Njc4OTkwMTIzNDU2Nzg5MDEyMzQ1Njc4OTAxMjM=",
        "dl.auth.ip-attempts=1000",
        "dl.amazon.bucket=deep-learning-test",
        "dl.amazon.access-key-id=test-access-key",
        "dl.amazon.secret-access-key=test-secret-key"
})
class TeachingWorkflowIntegrationTests {
    private static final String ACADEMIC = "/api/academic";
    private static final String INITIAL_PASSWORD = "Teaching-Fixture-2026";
    private static final String CHANGED_PASSWORD = "Teaching-Changed-2026";
    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate db;
    @Autowired private ObjectMapper json;
    @Autowired private AccountPasswords passwords;
    private final Map<String, String> accessTokens = new HashMap<>();
    private MockMvc mvc;

    @Test
    void followsTheIndividualAssignmentWorkflowWithScopedCourseMaterialsAndFeedback() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        long school = school();
        long otherSchool = school();
        seedActor("admin", school, 1);
        seedActor("outsider", otherSchool, 3);
        seedActor("classmate", school, 3);
        String system = "/api/system/schools/" + school;
        long major = id(body(post(system + "/majors"), "admin", Map.of("name", "计算机")));
        long clazz = id(body(post(system + "/classes"), "admin", Map.of(
                "majorId", major, "name", "一班", "enrollmentYear", 2026)));
        long teacher = provisionActor("teacher", school, 2, null);
        long learner = provisionActor("learner", school, 3, clazz);
        run(get(system + "/accounts"), "admin").andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(4));

        LocalDate start = LocalDate.of(2026, 9, 7);
        long term = id(body(post(ACADEMIC + "/terms"), "admin", Map.of("name", "秋季学期",
                "startDate", start, "endDate", start.plusWeeks(16), "current", true)));
        long course = id(body(post(ACADEMIC + "/courses"), "admin", Map.of("name", "Web 技术", "code", "WEB")));
        long offering = id(body(post(ACADEMIC + "/offerings"), "admin", Map.of(
                "termId", term, "courseId", course, "teacherIds", new long[]{teacher})));
        long nextTerm = id(body(post(ACADEMIC + "/terms"), "admin", Map.of("name", "春季学期",
                "startDate", start.plusWeeks(24), "endDate", start.plusWeeks(40), "current", false)));
        id(body(post(ACADEMIC + "/offerings"), "admin", Map.of(
                "termId", nextTerm, "courseId", course, "teacherIds", new long[]{teacher})));
        String scope = ACADEMIC + "/offerings/" + offering;
        String code = data(body(put(scope + "/join-code"), "teacher", Map.of("enabled", true))
                .andExpect(status().isOk())).path("joinCode").asString();
        Map<String, String> join = Map.of("joinCode", code);
        body(post(ACADEMIC + "/enrollments"), "outsider", join).andExpect(status().isBadRequest());
        body(post(ACADEMIC + "/enrollments"), "learner", join).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alreadyEnrolled").value(false));
        body(post(ACADEMIC + "/enrollments"), "learner", join).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alreadyEnrolled").value(true));
        body(post(ACADEMIC + "/enrollments"), "classmate", join).andExpect(status().isOk());
        run(get(ACADEMIC + "/my-offerings").param("termId", "" + nextTerm), "learner")
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items").isEmpty());
        body(put(scope + "/schedule"), "teacher", Map.of("slots", new Object[]{Map.of(
                "dayOfWeek", 1, "startSection", 1, "endSection", 2, "startWeek", 1, "endWeek", 15,
                "weekPattern", "ODD", "classroom", "A101")})).andExpect(status().isOk());
        run(get(ACADEMIC + "/my-timetable").param("termId", "" + term).param("weekStart", start.toString()), "learner")
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.days[0].classes[0].classroom").value("A101"));
        run(get(ACADEMIC + "/my-timetable").param("termId", "" + term)
                .param("weekStart", start.plusWeeks(1).toString()), "learner")
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.days[0].classes").isEmpty());

        long materialFile = draft(teacher);
        long material = id(body(post(scope + "/materials"), "teacher", Map.of("type", "QUESTION_BANK",
                "title", "练习", "questionCount", 10, "knowledgePoints", new String[]{"HTTP"},
                "uploadIds", new long[]{materialFile})).andExpect(jsonPath("$.data.knowledgePoints[0]").value("HTTP")));
        run(get(scope + "/materials/" + material), "learner").andExpect(status().isNotFound());
        body(patch(scope + "/materials/" + material + "/visibility"), "teacher", Map.of("published", true))
                .andExpect(status().isOk());
        String file = "/api/files/" + materialFile + "/download?contextType=MATERIAL&contextId=" + material;
        run(get(file), "learner").andExpect(status().isOk()).andExpect(jsonPath("$.data.downloadUrl").isString());
        run(get(file), "outsider").andExpect(status().isNotFound());

        long assignment = id(body(post(scope + "/assignments"), "teacher", Map.of("type", "INDIVIDUAL",
                "title", "提交实验", "dueAt", Instant.now().plusSeconds(3600).toString(), "maxScore", 100)));
        String task = scope + "/assignments/" + assignment;
        run(get(task), "learner").andExpect(status().isNotFound());
        run(post(task + "/publish"), "teacher").andExpect(status().isOk());
        run(get("/api/learning/home"), "learner").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.counts.pendingSubmission").value(1))
                .andExpect(jsonPath("$.data.upcomingAssignments[0].assignmentId").value(assignment));
        run(get(ACADEMIC + "/my-offerings").param("termId", "" + term), "learner")
                .andExpect(jsonPath("$.data.items[0].pendingAssignmentCount").value(1));
        long attachment = draft(learner);
        var submission = Map.of("clientRequestId", UUID.randomUUID().toString(), "uploadIds", new long[]{attachment});
        long submissionId;
        try (var executor = Executors.newFixedThreadPool(2)) {
            var startSubmission = new CountDownLatch(1);
            java.util.concurrent.Callable<Long> submit = () -> {
                startSubmission.await();
                return id(body(post(task + "/my-submission"), "learner", submission));
            };
            var one = executor.submit(submit);
            var two = executor.submit(submit);
            startSubmission.countDown();
            submissionId = one.get(10, TimeUnit.SECONDS);
            assertEquals(submissionId, two.get(10, TimeUnit.SECONDS));
        }
        db.update("UPDATE coursework_assignment SET due_at_ms = ? WHERE id = ?", System.currentTimeMillis(), assignment);
        body(post(task + "/my-submission"), "classmate", Map.of("clientRequestId", UUID.randomUUID().toString(),
                "description", "迟交")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(40912));
        assertEquals(submissionId, id(body(post(task + "/my-submission"), "learner", submission)));
        body(post(task + "/my-submission"), "learner", Map.of("clientRequestId", UUID.randomUUID().toString(),
                "description", "重复提交")).andExpect(status().isConflict());
        String submittedFile = "/api/files/" + attachment + "/download?contextType=SUBMISSION&contextId=" + submissionId;
        run(get(submittedFile), "classmate").andExpect(status().isNotFound());
        run(get(submittedFile), "teacher").andExpect(status().isOk());
        run(delete("/api/files/uploads/drafts/" + attachment), "learner").andExpect(status().isConflict());

        String grade = task + "/submissions/" + submissionId + "/grade";
        body(put(grade), "teacher", Map.of("score", 95, "comment", "完成良好")).andExpect(status().isOk());
        run(get(task + "/my-feedback"), "learner").andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
        run(get("/api/notifications/unread-count"), "learner").andExpect(jsonPath("$.data.unreadCount").value(0));
        run(post(grade + "/publish"), "teacher").andExpect(status().isOk());
        run(post(grade + "/publish"), "teacher").andExpect(status().isOk());
        run(get(task + "/my-feedback"), "learner").andExpect(jsonPath("$.data.score").value(95));
        run(get("/api/learning/home"), "learner").andExpect(jsonPath("$.data.counts.pendingSubmission").value(0))
                .andExpect(jsonPath("$.data.recentFeedback[0].submissionId").value(submissionId));
        run(get(ACADEMIC + "/my-offerings").param("termId", "" + term), "learner")
                .andExpect(jsonPath("$.data.items[0].pendingAssignmentCount").value(0));
        var notifications = data(run(get("/api/notifications"), "learner").andExpect(jsonPath("$.data.total").value(1)));
        long notificationId = notifications.path("items").path(0).path("id").asLong();
        run(put("/api/notifications/" + notificationId + "/read"), "classmate").andExpect(status().isNotFound());
        run(put("/api/notifications/" + notificationId + "/read"), "learner").andExpect(status().isOk());
        run(get("/api/notifications/unread-count"), "learner").andExpect(jsonPath("$.data.unreadCount").value(0));
    }

    private long school() {
        String name = "workflow-" + UUID.randomUUID();
        db.update("INSERT INTO school (school_name) VALUES (?)", name);
        return db.queryForObject("SELECT id FROM school WHERE school_name = ?", Long.class, name);
    }

    private void seedActor(String name, long school, int role) throws Exception {
        String stid = name + "-" + UUID.randomUUID();
        db.update("INSERT INTO `user` (school_id,stid,password_hash,role) VALUES (?,?,?,?)",
                school, stid, passwords.encode(INITIAL_PASSWORD), role);
        accessTokens.put(name, login(school, stid, INITIAL_PASSWORD));
    }

    private long provisionActor(String name, long school, int role, Long clazzId) throws Exception {
        String stid = name + "-" + UUID.randomUUID();
        Map<String, Object> account = new HashMap<>(Map.of("stid", stid, "name", name, "role", role,
                "temporaryPassword", INITIAL_PASSWORD));
        if (clazzId != null) {
            account.put("clazzId", clazzId);
        }
        long id = data(body(post("/api/system/schools/" + school + "/accounts"), "admin", account)
                .andExpect(status().isOk())).asLong();
        accessTokens.put(name, login(school, stid, INITIAL_PASSWORD));
        body(post("/api/auth/change-password"), name, Map.of(
                "currentPassword", INITIAL_PASSWORD, "newPassword", CHANGED_PASSWORD)).andExpect(status().isOk());
        accessTokens.put(name, login(school, stid, CHANGED_PASSWORD));
        return id;
    }

    private String login(long schoolId, String stid, String password) throws Exception {
        return data(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(Map.of("schoolId", schoolId, "stid", stid, "password", password))))
                .andExpect(status().isOk())).path("accessToken").asString();
    }

    private long draft(long owner) {
        String key = "test/" + UUID.randomUUID();
        String hash = UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
        db.update("INSERT INTO file_asset (object_key,sha256,file_size,mime_type) VALUES (?,?,?,?)", key, hash, 100,
                "application/pdf");
        long asset = db.queryForObject("SELECT id FROM file_asset WHERE object_key = ?", Long.class, key);
        String session = UUID.randomUUID().toString();
        db.update("INSERT INTO file_upload (user_id,asset_id,original_filename,session_id) VALUES (?,?,?,?)",
                owner, asset, "作业.pdf", session);
        return db.queryForObject("SELECT id FROM file_upload WHERE session_id = ?", Long.class, session);
    }

    private ResultActions run(MockHttpServletRequestBuilder request, String token) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + accessTokens.get(token)));
    }

    private ResultActions body(MockHttpServletRequestBuilder request, String token, Object body) throws Exception {
        return run(request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body)), token);
    }

    private long id(ResultActions result) throws Exception {
        return data(result.andExpect(status().isOk())).path("id").asLong();
    }

    private tools.jackson.databind.JsonNode data(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsByteArray()).path("data");
    }
}
