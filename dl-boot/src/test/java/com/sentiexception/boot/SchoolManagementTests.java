package com.sentiexception.boot;

import com.sentiexception.auth.component.AuthSessionStore;
import com.sentiexception.auth.component.LoginRateLimiter;
import com.sentiexception.common.auth.Role;
import com.sentiexception.framework.auth.AccessTokenAuthenticator;
import com.sentiexception.framework.context.LoginPrincipal;
import com.sentiexception.system.component.AccountPasswords;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.url=jdbc:h2:mem:schools;MODE=MySQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.schema-locations=classpath:admin-schema.sql",
        "dl.auth.jwt-secret=MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE="
})
@Transactional
class SchoolManagementTests {
    private static final String BASE = "/api/system/schools";
    private static final String ADMIN = """
            {"stid":"admin","temporaryPassword":"Temporary-2026"}
            """;
    @MockitoBean private AccessTokenAuthenticator authenticator;
    @MockitoBean private AuthSessionStore sessions;
    @MockitoBean private LoginRateLimiter limiter;
    @Autowired private JdbcTemplate db;
    @Autowired private AccountPasswords passwords;
    @Autowired private ObjectMapper json;
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        for (Role role : Role.values()) {
            when(authenticator.authenticate(role.name()))
                    .thenReturn(new LoginPrincipal(1, 1, role, "test", 1, false));
        }
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .defaultRequest(get("/").header("Authorization", "Bearer SUPER_ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)).build();
    }

    @Test
    void loginAndMeReadCurrentStudentProfileWithinSchool() throws Exception {
        db.update("INSERT INTO `user` (id,school_id,stid,password_hash,role,must_change_password) VALUES (1,1,'2025',?,3,0)",
                passwords.encode("Temporary-2026"));
        db.update("INSERT INTO major VALUES (10,1,'网络空间安全')");
        db.update("INSERT INTO clazz VALUES (20,1,10,'一班')");
        db.update("INSERT INTO student VALUES (1,'张三',20)");
        mvc.perform(post("/api/auth/login").content("""
                {"schoolId":1,"stid":"2025","password":"Temporary-2026"}
                """)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.name").value("张三"))
                .andExpect(jsonPath("$.data.user.majorName").value("网络空间安全"))
                .andExpect(jsonPath("$.data.user.clazzName").value("一班"));

        db.update("UPDATE clazz SET name='二班' WHERE id=20");
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer STUDENT"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.name").value("张三"))
                .andExpect(jsonPath("$.data.majorName").value("网络空间安全"))
                .andExpect(jsonPath("$.data.clazzName").value("二班"));

        db.update("UPDATE clazz SET school_id=2 WHERE id=20");
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer STUDENT"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.name").value("张三"))
                .andExpect(jsonPath("$.data.majorName").isEmpty())
                .andExpect(jsonPath("$.data.clazzName").isEmpty());
    }

    @Test
    void createsAndRenamesSchoolAndRejectsConflicts() throws Exception {
        long id = createSchool("山东大学");
        createSchool("同济大学");
        mvc.perform(put(BASE + "/" + id).content("{\"schoolName\":\" 同济大学 \"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(40910));
        mvc.perform(post(BASE).content("{\"schoolName\":\"山东大学\"}")).andExpect(status().isConflict());
        mvc.perform(post(BASE).content("{\"schoolName\":\"  \"}")).andExpect(status().isBadRequest());
        mvc.perform(put(BASE + "/999").content("{\"schoolName\":\"北京大学\"}")).andExpect(status().isNotFound());
        mvc.perform(put(BASE + "/" + id).content("{\"schoolName\":\" 北京大学 \"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(id));
        mvc.perform(get("/api/auth/schools")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.schoolName == '北京大学')].id").value(org.hamcrest.Matchers.contains((int) id)));
    }

    @Test
    void scopesAdminsToSchoolAndStoresOnlyPasswordHash() throws Exception {
        long id = createSchool("山东大学");
        long other = createSchool("同济大学");
        String path = BASE + "/" + id + "/admins";
        mvc.perform(post(path).content(ADMIN)).andExpect(status().isOk()).andExpect(jsonPath("$.data").isNumber());
        mvc.perform(post(path).content(ADMIN)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(40906));
        mvc.perform(post(BASE + "/" + other + "/admins").content(ADMIN)).andExpect(status().isOk());
        mvc.perform(post(path).content(ADMIN.replace("Temporary-2026", "short"))).andExpect(status().isBadRequest());
        mvc.perform(post(path).content(ADMIN.replace("admin", " "))).andExpect(status().isBadRequest());
        mvc.perform(post(BASE + "/999/admins").content(ADMIN)).andExpect(status().isNotFound());
        String hash = db.queryForObject("""
                SELECT password_hash FROM `user`
                WHERE school_id=? AND role=1 AND must_change_password=1 AND status=0
                """, String.class, id);
        assertTrue(passwords.matches("Temporary-2026", hash));
        db.update("INSERT INTO `user` (school_id, stid, password_hash, role, must_change_password) VALUES (?,?,?,?,1)",
                id, "root", hash, 0);
        mvc.perform(get(path).param("size", "1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].stid").value("admin"))
                .andExpect(jsonPath("$.data.items[0].role").value(1))
                .andExpect(jsonPath("$.data.items[0].passwordHash").doesNotExist());
        mvc.perform(get(path).param("page", "2")).andExpect(jsonPath("$.data.items").isEmpty());
        mvc.perform(get(BASE + "/999/admins")).andExpect(status().isNotFound());
    }

    @Test
    void onlySuperAdminsCanManageSchools() throws Exception {
        for (Role role : new Role[]{Role.SCHOOL_ADMIN, Role.TEACHER, Role.STUDENT}) {
            for (var request : new org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder[]{
                    post(BASE), put(BASE + "/1"), post(BASE + "/1/admins"), get(BASE + "/1/admins")}) {
                mvc.perform(request.header("Authorization", "Bearer " + role.name())).andExpect(status().isForbidden());
            }
        }
    }

    private long createSchool(String name) throws Exception {
        var response = mvc.perform(post(BASE).content("{\"schoolName\":\"" + name + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.schoolName").value(name))
                .andReturn().getResponse();
        return json.readTree(response.getContentAsByteArray()).path("data").path("id").asLong();
    }
}
