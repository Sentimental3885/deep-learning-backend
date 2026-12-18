package com.sentiexception.boot;

import com.sentiexception.system.component.AccountPasswords;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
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
        run(get(file).param("preview", "true"), "outsider").andExpect(status().isNotFound());
        String preview = data(run(get(file).param("preview", "true"), "learner").andExpect(status().isOk()))
                .path("downloadUrl").asString();
        org.junit.jupiter.api.Assertions.assertTrue(preview.contains("response-content-disposition=inline"));
        org.junit.jupiter.api.Assertions.assertTrue(preview.contains("response-content-type=application%2Fpdf"));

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
        long peer = provisionActor("peer", school, 3, clazz);
        long other = provisionActor("other", school, 3, clazz);
        long successor = provisionActor("successor", school, 3, clazz);
        body(post(ACADEMIC + "/enrollments"), "peer", join).andExpect(status().isOk());
        body(post(ACADEMIC + "/enrollments"), "other", join).andExpect(status().isOk());
        body(post(ACADEMIC + "/enrollments"), "successor", join).andExpect(status().isOk());
        verifyGroups(scope, learner, peer, other, successor);
        verifyLearningAndDiscussion(scope, offering, start);
    }

    private void verifyGroups(String scope, long learner, long peer, long other, long successor) throws Exception {
        long assignment = id(body(post(scope + "/assignments"), "teacher", Map.of("type", "GROUP",
                "title", "小组实验", "dueAt", Instant.now().plusSeconds(3600).toString(), "maxScore", 100)));
        String task = scope + "/assignments/" + assignment;
        run(post(task + "/publish"), "teacher").andExpect(status().isOk());
        long first = id(body(post(task + "/groups"), "teacher", Map.of("name", "一组")));
        long second = id(body(post(task + "/groups"), "teacher", Map.of("name", "二组")));
        String group = task + "/groups/" + first;
        String otherGroup = task + "/groups/" + second;
        run(put(group + "/members/" + learner), "teacher").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.leaderUserId").value(learner));
        run(put(group + "/members/" + peer), "teacher").andExpect(status().isOk());
        run(put(otherGroup + "/members/" + other), "teacher").andExpect(status().isOk());
        run(put(otherGroup + "/members/" + successor), "teacher").andExpect(status().isOk());
        run(put(otherGroup + "/members/" + learner), "teacher").andExpect(status().isConflict());
        long work = id(body(post(group + "/tasks"), "learner", Map.of("title", "汇总", "assigneeUserId", learner)));
        long file = draft(learner);
        long artifact = id(body(post(group + "/artifacts"), "learner", Map.of("taskId", work, "uploadId", file)));
        body(patch(group + "/tasks/" + work + "/status"), "learner", Map.of("status", "COMPLETED"))
                .andExpect(status().isOk());
        run(get(task + "/my-group"), "learner").andExpect(jsonPath("$.data.completedTasks").value(1))
                .andExpect(jsonPath("$.data.submissionStatus").value("NOT_SUBMITTED"));
        run(get(group + "/tasks"), "other").andExpect(status().isNotFound());
        String download = "/api/files/" + file + "/download?contextType=GROUP_ARTIFACT&contextId=" + artifact;
        run(get(download), "peer").andExpect(status().isOk());
        run(get(download), "other").andExpect(status().isNotFound());
        String artifacts = group + "/artifacts/";
        run(delete(artifacts + artifact), "peer").andExpect(status().isForbidden());
        run(delete(artifacts + artifact), "other").andExpect(status().isNotFound());
        run(delete(otherGroup + "/artifacts/" + artifact), "other").andExpect(status().isNotFound());
        long extraFile = draft(learner);
        var extraInput = Map.of("taskId", work, "uploadId", extraFile);
        long extra = id(body(post(group + "/artifacts"), "learner", extraInput));
        body(put(group + "/leader"), "learner", Map.of("newLeaderUserId", peer)).andExpect(status().isOk());
        run(delete(artifacts + extra), "learner").andExpect(status().isOk());
        run(delete(artifacts + extra), "learner").andExpect(status().isNotFound());
        long replacement = id(body(post(group + "/artifacts"), "learner", extraInput));
        var input = Map.of("clientRequestId", UUID.randomUUID().toString(), "artifactIds", new long[]{artifact});
        body(post(group + "/submission"), "learner", input).andExpect(status().isForbidden());
        long submissionId;
        try (var executor = Executors.newFixedThreadPool(2)) {
            var start = new CountDownLatch(1);
            java.util.concurrent.Callable<Long> submit = () -> {
                start.await();
                return id(body(post(group + "/submission"), "peer", input));
            };
            var one = executor.submit(submit);
            var two = executor.submit(submit);
            start.countDown();
            submissionId = one.get(10, TimeUnit.SECONDS);
            assertEquals(submissionId, two.get(10, TimeUnit.SECONDS));
        }
        run(delete(artifacts + artifact), "peer").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40910));
        run(delete(artifacts + replacement), "peer").andExpect(status().isOk());
        run(get(group + "/artifacts"), "learner").andExpect(jsonPath("$.data.total").value(1));
        run(get(group + "/submission"), "learner").andExpect(jsonPath("$.data.id").value(submissionId))
                .andExpect(jsonPath("$.data.attachments[0].uploadId").value(file));
        run(get(group + "/submission"), "other").andExpect(status().isNotFound());
        run(get(task), "learner").andExpect(jsonPath("$.data.submissionStatus").value("SUBMITTED"));
        String grade = task + "/submissions/" + submissionId + "/grade";
        body(put(grade), "teacher", Map.of("score", 88, "comment", "团队反馈")).andExpect(status().isOk());
        run(get(task + "/my-feedback"), "learner").andExpect(jsonPath("$.data").isEmpty());
        run(post(grade + "/publish"), "teacher").andExpect(status().isOk());
        run(post(grade + "/publish"), "teacher").andExpect(status().isOk());
        run(get(task + "/my-feedback"), "learner").andExpect(jsonPath("$.data.score").value(88));
        run(get(task + "/my-feedback"), "peer").andExpect(jsonPath("$.data.submissionId").value(submissionId));
        run(get("/api/notifications/unread-count"), "peer").andExpect(jsonPath("$.data.unreadCount").value(1));
        run(get(task + "/my-feedback"), "other").andExpect(jsonPath("$.data").isEmpty());

        var secondInput = Map.of("clientRequestId", UUID.randomUUID().toString(), "description", "第二组总提交");
        int originalStatus;
        try (var executor = Executors.newFixedThreadPool(2)) {
            var start = new CountDownLatch(1);
            var formerLeader = executor.submit(() -> {
                start.await();
                return body(post(otherGroup + "/submission"), "other", secondInput).andReturn().getResponse().getStatus();
            });
            var transfer = executor.submit(() -> {
                start.await();
                return body(put(otherGroup + "/leader"), "other", Map.of("newLeaderUserId", successor))
                        .andExpect(status().isOk()).andReturn().getResponse().getStatus();
            });
            start.countDown();
            originalStatus = formerLeader.get(10, TimeUnit.SECONDS);
            assertEquals(200, transfer.get(10, TimeUnit.SECONDS));
        }
        org.junit.jupiter.api.Assertions.assertTrue(originalStatus == 200 || originalStatus == 403);
        long secondId = id(body(post(otherGroup + "/submission"), "successor", secondInput));
        run(get(otherGroup + "/submission"), "other").andExpect(jsonPath("$.data.id").value(secondId))
                .andExpect(jsonPath("$.data.submitterUserId").value(originalStatus == 200 ? other : successor));
        body(post(otherGroup + "/submission"), "other", secondInput).andExpect(status().isForbidden());
    }

    private void verifyLearningAndDiscussion(String scope, long offering, LocalDate monday) throws Exception {
        String learning = "/api/learning";
        long todo = id(body(post(learning + "/todos"), "learner", Map.of("content", "复习")));
        run(get(learning + "/home"), "learner").andExpect(jsonPath("$.data.counts.incompleteTodo").value(1));
        body(patch(learning + "/todos/" + todo), "learner", Map.of("completed", true))
                .andExpect(jsonPath("$.data.incompleteCount").value(0));
        run(get(learning + "/home"), "learner").andExpect(jsonPath("$.data.todos[0].completed").value(true));
        body(patch(learning + "/todos/" + todo), "peer", Map.of("completed", false)).andExpect(status().isNotFound());
        body(put(learning + "/day-capacity"), "learner", Map.of("weekdayMinutes", 80, "weekendMinutes", 30))
                .andExpect(status().isOk());
        body(post(learning + "/plans"), "learner", Map.of("title", "阅读", "date", monday, "estimatedMinutes", 90))
                .andExpect(status().isOk());
        run(get(learning + "/calendar").param("weekStart", monday.toString()), "learner")
                .andExpect(jsonPath("$.data[0].overCapacity").value(true))
                .andExpect(jsonPath("$.data[0].plannedMinutes").value(90));
        run(get(learning + "/calendar").param("weekStart", monday.plusWeeks(1).toString()), "learner")
                .andExpect(jsonPath("$.data[0].plannedMinutes").value(0));
        var notebook = Map.of("offeringId", offering);
        long book = id(body(post(learning + "/notebooks"), "learner", notebook));
        assertEquals(book, id(body(post(learning + "/notebooks"), "learner", notebook)));
        String notes = learning + "/notebooks/" + book + "/notes";
        long note = id(body(post(notes), "learner", Map.of("title", "样例", "content", "初稿")));
        var revision = Map.of("title", "样例", "content", "# 第二版", "version", 1, "starred", true);
        body(put(notes + "/" + note), "learner", revision).andExpect(jsonPath("$.data.version").value(2));
        body(put(notes + "/" + note), "learner", revision).andExpect(status().isConflict());
        run(get(notes + "/" + note), "learner").andExpect(jsonPath("$.data.content").value("# 第二版"));
        run(get(notes), "peer").andExpect(status().isNotFound());
        run(get("/api/search").param("q", "小组"), "learner").andExpect(jsonPath("$.data.items[0].type").value("ASSIGNMENT"));
        run(get("/api/search").param("q", "小组"), "outsider").andExpect(jsonPath("$.data.total").value(0));

        long question = id(body(post(scope + "/questions"), "learner", Map.of("title", "如何提交", "description", "求说明")));
        String detail = scope + "/questions/" + question;
        run(get(detail), "outsider").andExpect(status().isNotFound());
        body(put(detail + "/reply"), "teacher", Map.of("content", "请先上传附件")).andExpect(jsonPath("$.data.status").value("ANSWERED"));
        body(put(detail + "/reply"), "teacher", Map.of("content", "请先上传附件")).andExpect(status().isOk());
        run(get("/api/notifications"), "learner").andExpect(jsonPath("$.data.items[0].target.questionId").value(question));
        body(post(scope + "/faqs"), "teacher", Map.of("title", "提交步骤", "answer", "确认后可查看", "sortOrder", 1))
                .andExpect(status().isOk());
        run(get(scope + "/faqs"), "learner").andExpect(jsonPath("$.data[0].title").value("提交步骤"));
        long category = id(body(post("/api/forum/categories"), "admin", Map.of("name", "交流")));
        long postId = id(body(post("/api/forum/posts"), "admin", Map.of("categoryId", category,
                "title", "课程交流", "content", "欢迎讨论")));
        run(get("/api/forum/posts").param("categoryId", "" + category), "learner").andExpect(jsonPath("$.data.total").value(1));
        run(get("/api/forum/posts/" + postId), "learner").andExpect(jsonPath("$.data.content").value("欢迎讨论"));
        run(get("/api/forum/posts/" + postId), "outsider").andExpect(status().isNotFound());
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "DEEPSEEK_API_KEY", matches = ".+")
    @EnabledIfEnvironmentVariable(named = "DL_TEST_LIVE_DEEPSEEK", matches = "true")
    void signedInStudentUsesLiveDeepSeekAndRecoversHistory() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        long school = school();
        seedActor("learner", school, 3);
        seedActor("other", school, 3);
        run(get("/api/ai/quick-prompts"), "learner").andExpect(status().isOk());
        long conversation = id(run(post("/api/ai/conversations"), "learner"));
        String messages = "/api/ai/conversations/" + conversation + "/messages";
        var request = Map.of("clientRequestId", UUID.randomUUID().toString(), "content", "请用一句话说明 HTTP 是什么。");
        var first = data(body(post(messages), "learner", request).andExpect(status().isOk()));
        assertFalse(first.path("answer").asString().isBlank());
        assertEquals(first.path("id").asLong(), id(body(post(messages), "learner", request)));
        var followUp = Map.of("clientRequestId", UUID.randomUUID().toString(), "content", "请用一句话给出一个例子。");
        long followUpId = id(body(post(messages), "learner", followUp)
                .andExpect(jsonPath("$.data.status").value("COMPLETED")));
        run(get(messages).param("limit", "1"), "learner")
                .andExpect(jsonPath("$.data.items[0].question").value("请用一句话给出一个例子。"))
                .andExpect(jsonPath("$.data.nextBeforeId").value(followUpId));
        run(get(messages).param("beforeId", "" + followUpId), "learner")
                .andExpect(jsonPath("$.data.items[0].id").value(first.path("id").asLong()));
        run(get(messages), "other").andExpect(status().isNotFound());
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
