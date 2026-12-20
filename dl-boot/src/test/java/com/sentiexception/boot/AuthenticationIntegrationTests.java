package com.sentiexception.boot;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.framework.context.CurrentUser;
import com.sentiexception.infrastructure.email.HtmlEmailSender;
import com.sentiexception.infrastructure.s3.AmazonS3Client;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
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
import static org.mockito.Mockito.*;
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
        "dl.email-code.secret=test-only-email-code-secret-for-integration",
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
    @MockitoBean private HtmlEmailSender mail;
    @MockitoSpyBean private AmazonS3Client storage;

    private static final String EMAIL = AUTH + "/email";
    private static final String SECURITY = "/api/system/me/security";

    private String delivered(String recipient) {
        var html = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(mail, atLeastOnce()).send(eq(recipient), contains("验证码"), html.capture());
        var matcher = java.util.regex.Pattern.compile(">([0-9]{6})<").matcher(html.getValue());
        assertTrue(matcher.find());
        return matcher.group(1);
    }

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
        doNothing().when(storage).uploadIfAbsent(startsWith("system/avatars/"), any(), eq("image/jpeg"));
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
    void profileEditsPreserveAcademicIdentityAndRespectRoles() throws Exception {
        String path = "/api/system/me/profile";
        failure(mvc.perform(get(path)), BizCode.AUTH_REQUIRED);
        db.update("INSERT INTO student(user_id,clazz_id,name) VALUES (?,?,?)", student, clazz, "张三");
        String token = login(school, stid, PASSWORD).access();
        mvc.perform(get(path).headers(bearer(token))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("张三")).andExpect(jsonPath("$.data.nickname").isEmpty());
        send(patch(path), token, Map.of("nickname", " 小张 ", "bio", "第一行\n第二行", "gender", 2))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.nickname").value("小张"))
                .andExpect(jsonPath("$.data.gender").value(2));
        send(patch(path), token, Map.of("bio", "")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bio").isEmpty()).andExpect(jsonPath("$.data.nickname").value("小张"));
        failure(send(patch(path), token, Map.of("nickname", "x".repeat(33))), BizCode.INVALID_REQUEST);
        failure(send(patch(path), token, Map.of("gender", 3)), BizCode.INVALID_REQUEST);
        failure(send(patch(path), token, Map.of("role", 0, "name", "改名")), BizCode.INVALID_REQUEST);
        mvc.perform(get(AUTH + "/me").headers(bearer(token))).andExpect(jsonPath("$.data.name").value("张三"))
                .andExpect(jsonPath("$.data.nickname").value("小张")).andExpect(jsonPath("$.data.role").value(3));
        String hash = passwords.encode(PASSWORD);
        long teacher = user(school, "teacher", 2, hash);
        db.update("INSERT INTO teacher(user_id,name,title) VALUES (?,?,?)", teacher, "老师", "讲师");
        send(patch(path), login(school, "teacher", PASSWORD).access(), Map.of("gender", 1))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.gender").value(1))
                .andExpect(jsonPath("$.data.title").value("讲师"));
        user(school, "root", 0, hash);
        for (String id : List.of("root", adminStid)) {
            String manager = login(school, id, PASSWORD).access();
            data(send(patch(path), manager, Map.of("nickname", "管理员")));
            failure(send(patch(path), manager, Map.of("gender", 1)), BizCode.INVALID_REQUEST);
        }
    }

    @Test
    void avatarBindingChecksOwnershipImageAndCurrentReference() throws Exception {
        loginRequest(school, stid, PASSWORD).andExpect(jsonPath("$.data.user.avatarUploadId").value(-1))
                .andExpect(jsonPath("$.data.user.avatarUrl").isNotEmpty());
        String path = "/api/system/me/avatar";
        String token = login(school, stid, PASSWORD).access();
        String other = login(school, adminStid, PASSWORD).access();
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB), "png", output);
        long id = avatarDraft(output.toByteArray(), "image/png");
        var body = Map.of("uploadId", id);
        failure(send(put(path), other, body), BizCode.FILE_NOT_FOUND);
        data(send(put(path), token, body));
        data(send(put(path), token, body));
        String preview = "/api/files/" + id + "/download?contextType=AVATAR&contextId=" + student + "&preview=true";
        mvc.perform(get(preview).headers(bearer(token))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.downloadUrl").isNotEmpty());
        failure(mvc.perform(get(preview).headers(bearer(other))), BizCode.FILE_NOT_FOUND);
        failure(mvc.perform(delete(UPLOADS + "/drafts/" + id).headers(bearer(token))), BizCode.FILE_ALREADY_CONFIRMED);
        long fake = avatarDraft(new byte[]{1, 2, 3}, "image/png");
        failure(send(put(path), token, Map.of("uploadId", fake)), BizCode.FILE_UPLOAD_INVALID_OBJECT);
        loginRequest(school, stid, PASSWORD).andExpect(jsonPath("$.data.user.avatarUploadId").value(id))
                .andExpect(jsonPath("$.data.user.avatarUrl").isNotEmpty());
        mvc.perform(get(AUTH + "/me").headers(bearer(token)))
                .andExpect(jsonPath("$.data.avatarUrl").isNotEmpty());
        mvc.perform(get("/api/system/me/profile").headers(bearer(token)))
                .andExpect(jsonPath("$.data.avatarUrl").isNotEmpty());
        long next = avatarDraft(output.toByteArray(), "image/png");
        data(send(put(path), token, Map.of("uploadId", next)));
        failure(mvc.perform(get(preview).headers(bearer(token))), BizCode.FILE_NOT_FOUND);
        assertEquals(0, db.queryForObject("SELECT status FROM file_upload WHERE id=?", Integer.class, id));
        mvc.perform(delete(path).headers(bearer(token))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatarUploadId").value(-1))
                .andExpect(jsonPath("$.data.avatarUrl").isNotEmpty());
        data(mvc.perform(delete(path).headers(bearer(token))));
        assertEquals(0, db.queryForObject("SELECT status FROM file_upload WHERE id=?", Integer.class, next));
    }

    private long avatarDraft(byte[] bytes, String mime) {
        String key = UUID.randomUUID().toString();
        db.update("INSERT INTO file_asset(object_key,sha256,file_size,mime_type) VALUES (?,SHA2(?,256),?,?)",
                key, key, bytes.length, mime);
        db.update("INSERT INTO file_upload(user_id,asset_id,original_filename) SELECT ?,id,? FROM file_asset WHERE object_key=?",
                student, key, key);
        doAnswer(call -> new ResponseInputStream<>(GetObjectResponse.builder().build(), new ByteArrayInputStream(bytes)))
                .when(storage).getObjectStream(key);
        return db.queryForObject("SELECT id FROM file_upload WHERE original_filename=?", Long.class, key);
    }

    @Test
    void publicRecoveryConsumesCodeOnceAndInvalidatesEverySession() throws Exception {
        var first = login(school, stid, PASSWORD);
        var second = login(school, stid, PASSWORD);
        String email = "recover-" + student + "@example.org";
        db.update("UPDATE `user` SET email=?,email_verified_at=NOW() WHERE id IN (?,?)", email, student, otherStudent);
        requestRecovery(school, stid, " " + email.toUpperCase(java.util.Locale.ROOT) + " ");
        verify(mail, timeout(5000)).send(eq(email), contains("重置密码"), anyString());
        String code = delivered(email);
        failure(reset(otherSchool, email, code, NEW_PASSWORD), BizCode.EMAIL_CODE_INVALID);
        failure(reset(school, email, wrong(code), NEW_PASSWORD), BizCode.EMAIL_CODE_INVALID);
        failure(reset(school, email, code, "short"), BizCode.INVALID_REQUEST);
        mvc.perform(get(AUTH + "/me").headers(bearer(first.access()))).andExpect(status().isOk());
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var a = pool.submit(() -> reset(school, email, code, NEW_PASSWORD));
            var b = pool.submit(() -> reset(school, email, code, NEW_PASSWORD));
            var one = a.get();
            var two = b.get();
            boolean won = one.andReturn().getResponse().getStatus() == 200;
            data((won ? one : two).andExpect(header().string("Cache-Control", "no-store")));
            failure(won ? two : one, BizCode.EMAIL_CODE_INVALID);
        }
        failure(reset(school, email, code, NEW_PASSWORD), BizCode.EMAIL_CODE_INVALID);
        failure(mvc.perform(get(AUTH + "/me").headers(bearer(first.access()))), BizCode.SESSION_EXPIRED);
        failure(refresh(second.refresh()), BizCode.SESSION_EXPIRED);
        failure(loginRequest(school, stid, PASSWORD), BizCode.LOGIN_FAILED);
        login(school, stid, NEW_PASSWORD);
        login(otherSchool, stid, PASSWORD);
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM user_security_log WHERE user_id=? AND action='RESET_PASSWORD'",
                Integer.class, student));
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM `user` WHERE id=? AND password_changed_at IS NOT NULL AND auth_version=1",
                Integer.class, student));
    }

    @Test
    void recoveryHidesUnknownUnboundDisabledAndMismatchedAccounts() throws Exception {
        String email = "disabled-" + student + "@example.org";
        db.update("UPDATE `user` SET email=?,email_verified_at=NOW(),status=1 WHERE id=?", email, student);
        String reply = requestRecovery(school, stid, email);
        assertEquals(reply, requestRecovery(school, "unknown", email));
        assertEquals(reply, requestRecovery(school, adminStid, email));
        assertEquals(reply, requestRecovery(otherSchool, stid, email));
        failure(reset(school, email, "012345", NEW_PASSWORD), BizCode.EMAIL_CODE_INVALID);
        verify(mail, after(400).never()).send(anyString(), anyString(), anyString());
    }

    @Test
    void passwordVersionChangeInvalidatesAnOutstandingCodeAndFreshResetClearsForcedChange() throws Exception {
        String email = "version-" + student + "@example.org";
        db.update("UPDATE `user` SET email=?,email_verified_at=NOW() WHERE id=?", email, student);
        String reply = requestRecovery(school, stid, email);
        verify(mail, timeout(5000)).send(eq(email), contains("重置密码"), anyString());
        String old = delivered(email);
        var administrator = login(school, adminStid, PASSWORD);
        data(send(post(accounts(school) + "/" + student + "/reset-password"), administrator.access(),
                Map.of("temporaryPassword", "Temporary-Pass-2026")));
        failure(reset(school, email, old, NEW_PASSWORD), BizCode.EMAIL_CODE_INVALID);
        assertEquals(reply, requestRecovery(school, stid, "wrong@example.org"));
        assertEquals(reply, requestRecovery(school, stid, email));
        verify(mail, timeout(5000).times(2)).send(eq(email), contains("重置密码"), anyString());
        data(reset(school, email, delivered(email), NEW_PASSWORD));
        loginRequest(school, stid, NEW_PASSWORD).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.mustChangePassword").value(false));
    }

    private String requestRecovery(long schoolId, String id, String email) throws Exception {
        var reply = mvc.perform(post(AUTH + "/forgot-password/code").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(Map.of("schoolId", schoolId, "stid", id, "email", email))))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.code").value(0)).andReturn().getResponse();
        return json.readTree(reply.getContentAsByteArray()).path("msg").asString();
    }

    private ResultActions reset(long schoolId, String email, String code, String password) throws Exception {
        return mvc.perform(post(AUTH + "/reset-password").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(Map.of("schoolId", schoolId, "stid", stid, "email", email,
                        "code", code, "newPassword", password))));
    }

    @Test
    void bindsAndChangesEmailWithBothInboxesAndRevokesAllSessions() throws Exception {
        var first = login(school, stid, PASSWORD);
        var second = login(school, stid, PASSWORD);
        var token = first.access();
        String old = "alice@example.org";
        String next = "bob@example.org";
        failure(mvc.perform(get(SECURITY)), BizCode.AUTH_REQUIRED);
        mvc.perform(get(SECURITY).headers(bearer(token))).andExpect(jsonPath("$.data.emailBound").value(false));
        failure(send(post(EMAIL + "/change/old-code"), token, Map.of("currentPassword", PASSWORD)), BizCode.EMAIL_NOT_BOUND);
        failure(send(post(EMAIL + "/bind/code"), token, Map.of("currentPassword", "incorrect", "email", old)), BizCode.LOGIN_FAILED);
        verifyNoInteractions(mail);
        data(send(post(EMAIL + "/bind/code"), token, Map.of("currentPassword", PASSWORD, "email", " Alice@Example.org ")));
        String code = delivered(old);
        var proof = Map.of("email", old, "code", code);
        failure(send(post(EMAIL + "/bind"), second.access(), proof), BizCode.EMAIL_CODE_INVALID);
        failure(send(post(EMAIL + "/bind"), token, Map.of("email", next, "code", code)), BizCode.EMAIL_CODE_INVALID);
        data(send(post(EMAIL + "/bind"), token, proof));
        failure(send(post(EMAIL + "/bind"), token, proof), BizCode.EMAIL_ALREADY_BOUND);
        mvc.perform(get(AUTH + "/me").headers(bearer(token))).andExpect(jsonPath("$.data.emailBound").value(true));
        mvc.perform(get(SECURITY).headers(bearer(token))).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.data.maskedEmail").value("a***@example.org"));
        data(send(post(EMAIL + "/change/old-code"), token, Map.of("currentPassword", PASSWORD)));
        String original = delivered(old);
        failure(send(post(EMAIL + "/change/new-code"), token, Map.of("oldCode", original, "email", old)), BizCode.EMAIL_UNCHANGED);
        failure(send(post(EMAIL + "/change/new-code"), token, Map.of("oldCode", wrong(original), "email", next)), BizCode.EMAIL_CODE_INVALID);
        verify(mail, never()).send(eq(next), anyString(), anyString());
        data(send(post(EMAIL + "/change/new-code"), token, Map.of("oldCode", original, "email", next)));
        String replacement = delivered(next);
        failure(send(put(EMAIL), token, Map.of("code", wrong(replacement), "email", next)), BizCode.EMAIL_CODE_INVALID);
        assertEquals(old, db.queryForObject("SELECT email FROM `user` WHERE id=?", String.class, student));
        data(send(put(EMAIL), token, Map.of("code", replacement, "email", next)));
        verify(mail).send(eq(old), contains("换绑成功"), anyString());
        failure(mvc.perform(get(SECURITY).headers(bearer(token))), BizCode.SESSION_EXPIRED);
        failure(refresh(second.refresh()), BizCode.SESSION_EXPIRED);
        var fresh = login(school, stid, PASSWORD);
        mvc.perform(get(SECURITY).headers(bearer(fresh.access()))).andExpect(jsonPath("$.data.maskedEmail").value("b***@example.org"));
        assertEquals(List.of("BIND_EMAIL", "CHANGE_EMAIL"), db.queryForList(
                "SELECT action FROM user_security_log WHERE user_id=? ORDER BY id", String.class, student));
    }

    private static String wrong(String code) {
        return code.equals("000000") ? "111111" : "000000";
    }

    @Test
    void emailUniquenessIsSchoolScopedEvenWhenTwoAccountsRace() throws Exception {
        String email = "race@example.org";
        var request = Map.of("currentPassword", PASSWORD, "email", email);
        var learner = login(school, stid, PASSWORD);
        var manager = login(school, adminStid, PASSWORD);
        data(send(post(EMAIL + "/bind/code"), learner.access(), request));
        var one = Map.of("email", email, "code", delivered(email));
        data(send(post(EMAIL + "/bind/code"), manager.access(), request));
        var two = Map.of("email", email, "code", delivered(email));
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var a = pool.submit(() -> send(post(EMAIL + "/bind"), learner.access(), one));
            var b = pool.submit(() -> send(post(EMAIL + "/bind"), manager.access(), two));
            var first = a.get();
            var second = b.get();
            boolean won = first.andReturn().getResponse().getStatus() == 200;
            data(won ? first : second);
            failure(won ? second : first, BizCode.EMAIL_IN_USE);
        }
        var other = login(otherSchool, stid, PASSWORD);
        data(send(post(EMAIL + "/bind/code"), other.access(), request));
        data(send(post(EMAIL + "/bind"), other.access(), Map.of("email", email, "code", delivered(email))));
        assertEquals(2, db.queryForObject("SELECT COUNT(*) FROM `user` WHERE email=? AND email_verified_at IS NOT NULL", Integer.class, email));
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
