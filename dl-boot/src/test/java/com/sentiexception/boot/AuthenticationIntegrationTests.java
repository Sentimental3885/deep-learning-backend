package com.sentiexception.boot;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.framework.context.CurrentUser;
import com.sentiexception.infrastructure.redis.RedisClient;
import com.sentiexception.infrastructure.redis.RedisKeys;
import com.sentiexception.system.component.AccountPasswords;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;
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
        "dl.auth.jwt-secret=MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE=",
        "dl.auth.ip-attempts=1000",
        "dl.amazon.bucket=${DL_S3_TEST_BUCKET:deep-learning-test}",
        "dl.amazon.region=${DL_S3_TEST_REGION:us-east-1}",
        "dl.amazon.endpoint=${DL_S3_TEST_ENDPOINT:}",
        "dl.amazon.path-style-access=${DL_S3_TEST_PATH_STYLE:false}",
        "dl.amazon.access-key-id=${DL_S3_TEST_ACCESS_KEY_ID:test-access-key}",
        "dl.amazon.secret-access-key=${DL_S3_TEST_SECRET_ACCESS_KEY:test-secret-key}"
})
class AuthenticationIntegrationTests {
    private static final String PASSWORD = "Fixture-Password-2026";
    private static final String NEW_PASSWORD = "Fixture-Changed-2026";
    private static final String AUTH = "/api/auth";
    private static final String UPLOADS = "/api/files/uploads";

    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate db;
    @Autowired private ObjectMapper json;
    @Autowired private AccountPasswords passwords;
    @Autowired private RedisClient redis;

    private MockMvc mvc;
    private long school;
    private long otherSchool;
    private long student;
    private long otherStudent;
    private long admin;
    private long clazz;
    private String stid;
    private String adminStid;

    @BeforeEach
    void seed() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        String suffix = UUID.randomUUID().toString();
        stid = "student-" + suffix;
        adminStid = "admin-" + suffix;
        school = school("First-" + suffix);
        otherSchool = school("Second-" + suffix);
        String hash = passwords.encode(PASSWORD);
        student = user(school, stid, 3, hash);
        otherStudent = user(otherSchool, stid, 3, hash);
        admin = user(school, adminStid, 1, hash);
        db.update("INSERT INTO major (school_id,name) VALUES (?,?)", school, suffix);
        long major = db.queryForObject("SELECT id FROM major WHERE school_id = ?", Long.class, school);
        db.update("INSERT INTO clazz (school_id,major_id,name,enrollment_year) VALUES (?,?,?,?)",
                school, major, suffix, 2026);
        clazz = db.queryForObject("SELECT id FROM clazz WHERE major_id = ?", Long.class, major);
    }

    @Test
    void schoolScopedLoginRejectsWrongCredentialsAndClearsThreadIdentity() throws Exception {
        mvc.perform(get(AUTH + "/schools")).andExpect(status().isOk());
        var first = login(school, stid, PASSWORD);
        var second = login(otherSchool, stid, PASSWORD);
        mvc.perform(get(AUTH + "/me").headers(bearer(first.access())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.userId").value(student));
        assertNoCurrentUser();
        mvc.perform(get(AUTH + "/me").headers(bearer(second.access())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.userId").value(otherStudent));
        assertNoCurrentUser();
        failure(mvc.perform(get(AUTH + "/me")), BizCode.AUTH_REQUIRED);
        failure(loginRequest(school, stid, "incorrect"), BizCode.LOGIN_FAILED);
        failure(loginRequest(school, UUID.randomUUID().toString(), PASSWORD), BizCode.LOGIN_FAILED);
        failure(mvc.perform(get(AUTH + "/me").headers(bearer(first.refresh()))), BizCode.ACCESS_TOKEN_INVALID);
        failure(mvc.perform(post(AUTH + "/refresh").headers(bearer(first.access()))), BizCode.REFRESH_TOKEN_INVALID);
        failure(mvc.perform(post(AUTH + "/logout").headers(bearer(first.access()))), BizCode.REFRESH_TOKEN_INVALID);
        assertNoCurrentUser();
    }

    @Test
    void concurrentRefreshHasOneWinnerPreservesTtlAndLogoutAffectsOnlyOneDevice() throws Exception {
        var first = login(school, stid, PASSWORD);
        var second = login(school, stid, PASSWORD);
        String key = RedisKeys.build("auth", "session", first.refresh().split("\\.")[1]);
        long before = redis.ttl(key);
        assertTrue(before > 0 && before <= 604800);
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var a = executor.submit(() -> { start.await(); return refresh(first.refresh()).andReturn(); });
            var b = executor.submit(() -> { start.await(); return refresh(first.refresh()).andReturn(); });
            start.countDown();
            var replies = List.of(a.get().getResponse(), b.get().getResponse());
            assertEquals(List.of(200, 401), replies.stream().map(response -> response.getStatus()).sorted().toList());
            var winner = replies.stream().filter(response -> response.getStatus() == 200).findFirst().orElseThrow();
            var loser = replies.stream().filter(response -> response.getStatus() == 401).findFirst().orElseThrow();
            assertEquals(BizCode.REFRESH_TOKEN_INVALID.getCode().intValue(),
                    json.readTree(loser.getContentAsByteArray()).path("code").asInt());
            var replacement = tokens(json.readTree(winner.getContentAsByteArray()).path("data"));
            long remaining = redis.ttl(key);
            assertTrue(remaining > 0 && remaining <= before && before - remaining < 10);
            assertNotEquals(first.refresh(), replacement.refresh());
            mvc.perform(get(AUTH + "/me").headers(bearer(first.access()))).andExpect(status().isOk());
            failure(mvc.perform(post(AUTH + "/logout").headers(bearer(first.refresh()))), BizCode.REFRESH_TOKEN_INVALID);
            mvc.perform(post(AUTH + "/logout").headers(bearer(replacement.refresh()))).andExpect(status().isOk());
            mvc.perform(post(AUTH + "/logout").headers(bearer(replacement.refresh()))).andExpect(status().isOk());
            failure(mvc.perform(get(AUTH + "/me").headers(bearer(replacement.access()))), BizCode.SESSION_EXPIRED);
            mvc.perform(get(AUTH + "/me").headers(bearer(second.access()))).andExpect(status().isOk());
        }
    }

    @Test
    void accountVersionInvalidatesAllOldSessionsEvenAfterReenabling() throws Exception {
        var a = login(school, stid, PASSWORD);
        var b = login(school, stid, PASSWORD);
        var administrator = login(school, adminStid, PASSWORD);
        String statusPath = accounts(school) + "/" + student + "/status";
        send(patch(statusPath), administrator.access(), Map.of("status", 1)).andExpect(status().isOk());
        failure(loginRequest(school, stid, PASSWORD), BizCode.LOGIN_FAILED);
        send(patch(statusPath), administrator.access(), Map.of("status", 0)).andExpect(status().isOk());
        failure(mvc.perform(get(AUTH + "/me").headers(bearer(a.access()))), BizCode.SESSION_EXPIRED);
        failure(mvc.perform(get(AUTH + "/me").headers(bearer(b.access()))), BizCode.SESSION_EXPIRED);
        failure(refresh(b.refresh()), BizCode.SESSION_EXPIRED);
        var current = login(school, stid, PASSWORD);
        mvc.perform(get(AUTH + "/me").headers(bearer(current.access()))).andExpect(status().isOk());
    }

    @Test
    void provisioningChecksScopeAndForcesChangeBeforeBusinessRequests() throws Exception {
        var administrator = login(school, adminStid, PASSWORD);
        var learner = login(school, stid, PASSWORD);
        String newStid = "new-" + UUID.randomUUID();
        Map<String, Object> create = Map.of("stid", newStid, "name", "Provisioned", "role", 3,
                "clazzId", clazz, "temporaryPassword", PASSWORD);
        failure(send(post(accounts(school)), learner.access(), create), BizCode.FORBIDDEN);
        failure(send(post(accounts(otherSchool)), administrator.access(), create), BizCode.FORBIDDEN);
        long newId = data(send(post(accounts(school)), administrator.access(), create)).asLong();
        assertEquals(newId, db.queryForObject("SELECT user_id FROM student WHERE clazz_id = ?", Long.class, clazz));
        String rolledBackStid = "rollback-" + UUID.randomUUID();
        var freshTeacher = Map.of("stid", rolledBackStid, "name", "Teacher", "role", 2, "temporaryPassword", PASSWORD);
        failure(send(post(accounts(school) + "/import"), administrator.access(), List.of(freshTeacher, create)),
                BizCode.ACCOUNT_EXISTS);
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM `user` WHERE stid = ?", Integer.class, rolledBackStid));

        var restricted = login(school, newStid, PASSWORD);
        mvc.perform(get(AUTH + "/me").headers(bearer(restricted.access())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.mustChangePassword").value(true));
        failure(send(post(UPLOADS), restricted.access(), Map.of()), BizCode.PASSWORD_CHANGE_REQUIRED);
        var refreshed = tokens(data(refresh(restricted.refresh())));
        failure(send(post(UPLOADS), refreshed.access(), Map.of()), BizCode.PASSWORD_CHANGE_REQUIRED);
        send(post(AUTH + "/change-password"), refreshed.access(),
                Map.of("currentPassword", PASSWORD, "newPassword", NEW_PASSWORD)).andExpect(status().isOk());
        failure(mvc.perform(get(AUTH + "/me").headers(bearer(refreshed.access()))), BizCode.SESSION_EXPIRED);
        var changed = login(school, newStid, NEW_PASSWORD);
        mvc.perform(get(AUTH + "/me").headers(bearer(changed.access())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.mustChangePassword").value(false));
        failure(send(post(accounts(school) + "/" + admin + "/reset-password"), administrator.access(),
                Map.of("temporaryPassword", PASSWORD)), BizCode.ACCOUNT_NOT_FOUND);
        send(post(accounts(school) + "/" + newId + "/reset-password"), administrator.access(),
                Map.of("temporaryPassword", PASSWORD)).andExpect(status().isOk());
        failure(mvc.perform(get(AUTH + "/me").headers(bearer(changed.access()))), BizCode.SESSION_EXPIRED);
        var reset = login(school, newStid, PASSWORD);
        mvc.perform(get(AUTH + "/me").headers(bearer(reset.access())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.mustChangePassword").value(true));
    }

    @Test
    void fileRoutesDeriveUploaderFromTokenAndDenyOtherOwners() throws Exception {
        var learner = login(school, stid, PASSWORD);
        var sameSchool = login(school, adminStid, PASSWORD);
        var differentSchool = login(otherSchool, stid, PASSWORD);
        Map<String, Object> body = Map.of("userId", otherStudent, "originalFilename", "example.pdf",
                "sha256", "a".repeat(64), "fileSize", 17, "mimeType", "application/pdf");
        var upload = data(send(post(UPLOADS), learner.access(), body));
        String id = upload.path("sessionId").asText();
        assertFalse(id.isBlank());
        assertEquals(Long.toString(student), redis.hget(RedisKeys.build("file", "session", id), "userId"));
        failure(mvc.perform(post(UPLOADS + "/" + id + "/complete").headers(bearer(sameSchool.access()))),
                BizCode.FILE_UPLOAD_SESSION_INVALID);
        failure(mvc.perform(delete(UPLOADS + "/" + id).headers(bearer(differentSchool.access()))),
                BizCode.FILE_UPLOAD_SESSION_INVALID);
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "DL_S3_TEST_BUCKET", matches = ".+")
    void confirmsAFileUploadedToTheConfiguredS3TestBucket() throws Exception {
        var learner = login(school, stid, PASSWORD);
        byte[] bytes = ("S3 integration test " + UUID.randomUUID()).getBytes(StandardCharsets.UTF_8);
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        var upload = data(send(post(UPLOADS), learner.access(), Map.of("originalFilename", "fixture.pdf",
                "sha256", hash, "fileSize", bytes.length, "mimeType", "application/pdf")));
        assertTrue(upload.path("needUpload").asBoolean());
        var put = HttpRequest.newBuilder(URI.create(upload.path("uploadUrl").asString()))
                .timeout(Duration.ofSeconds(20)).PUT(HttpRequest.BodyPublishers.ofByteArray(bytes));
        upload.path("uploadHeaders").properties().forEach(entry ->
                entry.getValue().forEach(value -> put.header(entry.getKey(), value.asString())));
        try (var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()) {
            assertEquals(200, http.send(put.build(), HttpResponse.BodyHandlers.discarding()).statusCode());
        }
        String completePath = UPLOADS + "/" + upload.path("sessionId").asString() + "/complete";
        long uploadId = data(mvc.perform(post(completePath).headers(bearer(learner.access())))).asLong();
        assertTrue(uploadId > 0);
        assertEquals(uploadId, data(mvc.perform(post(completePath).headers(bearer(learner.access())))).asLong());
        assertEquals(hash, db.queryForObject("""
                SELECT a.sha256 FROM file_upload u JOIN file_asset a ON a.id = u.asset_id
                WHERE u.id = ? AND u.user_id = ? AND u.status = 0
                """, String.class, uploadId, student));
    }

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
                               String token, Object body) throws Exception {
        return mvc.perform(request.headers(bearer(token)).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(body)));
    }

    private ResultActions loginRequest(long schoolId, String id, String password) throws Exception {
        return mvc.perform(post(AUTH + "/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(Map.of("schoolId", schoolId, "stid", id, "password", password))));
    }

    private Tokens login(long schoolId, String id, String password) throws Exception {
        return tokens(data(loginRequest(schoolId, id, password).andExpect(header().string("Cache-Control", "no-store"))));
    }

    private ResultActions refresh(String token) throws Exception {
        return mvc.perform(post(AUTH + "/refresh").headers(bearer(token)));
    }

    private JsonNode data(ResultActions action) throws Exception {
        return json.readTree(action.andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray())
                .path("data");
    }

    private static void failure(ResultActions action, BizCode code) throws Exception {
        action.andExpect(status().is(code.getHttpStatus())).andExpect(jsonPath("$.code").value(code.getCode()));
    }

    private static void assertNoCurrentUser() {
        assertThrows(com.sentiexception.common.exception.BizException.class, CurrentUser::require);
    }

    private static Tokens tokens(JsonNode data) {
        return new Tokens(data.path("accessToken").asText(), data.path("refreshToken").asText());
    }

    private static HttpHeaders bearer(String token) {
        var headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    private static String accounts(long schoolId) {
        return "/api/system/schools/" + schoolId + "/accounts";
    }

    private long school(String name) {
        db.update("INSERT INTO school (school_name) VALUES (?)", name);
        return db.queryForObject("SELECT id FROM school WHERE school_name = ?", Long.class, name);
    }

    private long user(long schoolId, String id, int role, String hash) {
        db.update("INSERT INTO `user` (school_id,stid,password_hash,role) VALUES (?,?,?,?)", schoolId, id, hash, role);
        return db.queryForObject("SELECT id FROM `user` WHERE school_id = ? AND stid = ?", Long.class, schoolId, id);
    }

    private record Tokens(String access, String refresh) {
    }
}
