package com.sentiexception.boot;

import com.sentiexception.common.auth.Role;
import com.sentiexception.framework.auth.AccessTokenAuthenticator;
import com.sentiexception.framework.context.LoginPrincipal;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.sql.DataSource;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.url=jdbc:h2:mem:ai_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "dl.auth.jwt-secret=MDEyMzQ1Njc4OTkwMTIzNDU2Nzg5MDEyMzQ1Njc4OTAxMjM=",
        "dl.ai.deepseek.api-key=local-test-key",
        "dl.ai.deepseek.model=test-custom-model",
        "dl.ai.deepseek.max-output-tokens=321",
        "dl.ai.deepseek.context-turns=1",
        "dl.ai.deepseek.connect-timeout=1s",
        "dl.ai.deepseek.request-timeout=2s"
})
class AiConversationIntegrationTests {
    private static final String AI = "/api/ai";
    private static final String LEFT = "Bearer student-left";
    private static final String RIGHT = "Bearer student-right";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final ConcurrentLinkedQueue<JsonNode> REQUESTS = new ConcurrentLinkedQueue<>();
    private static final AtomicInteger RETRIES = new AtomicInteger();
    private static final AtomicInteger TIMEOUT_ATTEMPTS = new AtomicInteger();
    private static final CountDownLatch TIMEOUT_RELEASE = new CountDownLatch(1);
    private static final CountDownLatch PROVIDER_RECEIVED = new CountDownLatch(1);
    private static final CountDownLatch PROVIDER_RELEASE = new CountDownLatch(1);
    private static final HttpServer PROVIDER = stubProvider();

    @Autowired private WebApplicationContext context;
    @MockitoBean private AccessTokenAuthenticator authenticator;

    @DynamicPropertySource
    static void deepSeekAddress(DynamicPropertyRegistry registry) {
        registry.add("dl.ai.deepseek.base-url", () -> "http://127.0.0.1:" + PROVIDER.getAddress().getPort() + "/v1/");
    }

    @BeforeAll
    static void prepareDatabase(@Autowired DataSource dataSource) {
        Path migration = Path.of("docs/migrations/002_ai_conversations.sql");
        if (!Files.exists(migration)) {
            migration = Path.of("..").resolve(migration);
        }
        new ResourceDatabasePopulator(new FileSystemResource(migration)).execute(dataSource);
    }

    @AfterAll
    static void stopProvider() {
        PROVIDER.stop(0);
    }

    @Test
    void appliesConfiguredProviderAndRestoresOnlyTheOwnersHistory() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).build();
        authenticateStudents();
        when(authenticator.authenticate("teacher")).thenReturn(new LoginPrincipal(3, 1, Role.TEACHER, "t", 0, false));

        mvc.perform(get(AI + "/quick-prompts").header(HttpHeaders.AUTHORIZATION, LEFT))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0]").isString());
        mvc.perform(get(AI + "/conversations").header(HttpHeaders.AUTHORIZATION, "Bearer teacher"))
                .andExpect(status().isForbidden());
        long id = readId(mvc.perform(post(AI + "/conversations").header(HttpHeaders.AUTHORIZATION, LEFT))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.title").value("新对话")));
        String history = AI + "/conversations/" + id + "/messages";
        UUID requestId = UUID.randomUUID();
        String first = message(requestId, "第一个问题");
        long turnId = readId(mvc.perform(post(history).header(HttpHeaders.AUTHORIZATION, LEFT)
                        .contentType(MediaType.APPLICATION_JSON).content(first))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.answer").value("DeepSeek 测试回复"))
                .andExpect(jsonPath("$.data.model").value("test-custom-model")));
        assertEquals(turnId, readId(mvc.perform(post(history).header(HttpHeaders.AUTHORIZATION, LEFT)
                        .contentType(MediaType.APPLICATION_JSON).content(first)).andExpect(status().isOk())));
        mvc.perform(post(history).header(HttpHeaders.AUTHORIZATION, LEFT).contentType(MediaType.APPLICATION_JSON)
                        .content(message(requestId, "不同问题")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(40909));
        mvc.perform(post(history).header(HttpHeaders.AUTHORIZATION, LEFT).contentType(MediaType.APPLICATION_JSON)
                        .content(message(UUID.randomUUID(), "继续提问")))
                .andExpect(status().isOk());

        assertEquals(1, REQUESTS.stream().filter(request -> lastQuestion(request).equals("第一个问题")).count());
        JsonNode followUp = REQUESTS.stream().filter(request -> lastQuestion(request).equals("继续提问"))
                .findFirst().orElseThrow();
        assertEquals("test-custom-model", followUp.path("model").asString());
        assertEquals(321, followUp.path("max_tokens").asInt());
        assertFalse(followUp.path("stream").asBoolean());
        assertEquals("第一个问题", followUp.path("messages").path(1).path("content").asString());
        assertEquals("assistant", followUp.path("messages").path(2).path("role").asString());
        mvc.perform(get(history).param("limit", "1").header(HttpHeaders.AUTHORIZATION, LEFT))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].question").value("继续提问"))
                .andExpect(jsonPath("$.data.nextBeforeId").isNumber());
        mvc.perform(get(AI + "/conversations").header(HttpHeaders.AUTHORIZATION, LEFT))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].title").value("第一个问题"));
        mvc.perform(get(history).header(HttpHeaders.AUTHORIZATION, RIGHT))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value(40404));
        mvc.perform(get(AI + "/conversations").header(HttpHeaders.AUTHORIZATION, RIGHT))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items").isEmpty());
    }

    @Test
    void retriesProviderFailureWithoutCreatingADuplicateTurn() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).build();
        authenticateStudents();
        long id = readId(mvc.perform(post(AI + "/conversations").header(HttpHeaders.AUTHORIZATION, LEFT))
                .andExpect(status().isOk()));
        String history = AI + "/conversations/" + id + "/messages";
        String request = message(UUID.randomUUID(), "测试重试");
        mvc.perform(post(history).header(HttpHeaders.AUTHORIZATION, LEFT).contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value(50303));
        mvc.perform(get(history).header(HttpHeaders.AUTHORIZATION, LEFT))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].status").value("FAILED"));
        mvc.perform(post(history).header(HttpHeaders.AUTHORIZATION, LEFT).contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("COMPLETED"));
        mvc.perform(get(history).header(HttpHeaders.AUTHORIZATION, LEFT))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items.length()").value(1));
        assertEquals(2, RETRIES.get());
    }

    @Test
    void rejectsConcurrentMessagesWhileTheProviderIsGenerating() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).build();
        authenticateStudents();
        long id = readId(mvc.perform(post(AI + "/conversations").header(HttpHeaders.AUTHORIZATION, LEFT))
                .andExpect(status().isOk()));
        String history = AI + "/conversations/" + id + "/messages";
        String request = message(UUID.randomUUID(), "测试并发");
        try (var executor = Executors.newSingleThreadExecutor()) {
            var first = executor.submit(() -> mvc.perform(post(history).header(HttpHeaders.AUTHORIZATION, LEFT)
                    .contentType(MediaType.APPLICATION_JSON).content(request)));
            try {
                assertTrue(PROVIDER_RECEIVED.await(5, TimeUnit.SECONDS));
                mvc.perform(post(history).header(HttpHeaders.AUTHORIZATION, LEFT)
                                .contentType(MediaType.APPLICATION_JSON).content(request))
                        .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(40908));
            } finally {
                PROVIDER_RELEASE.countDown();
            }
            first.get(5, TimeUnit.SECONDS).andExpect(status().isOk());
        }
        assertEquals(1, REQUESTS.stream().filter(requestBody -> lastQuestion(requestBody).equals("测试并发")).count());
    }

    @Test
    void timesOutAndKeepsTheOriginalQuestionForRetry() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).build();
        authenticateStudents();
        long id = readId(mvc.perform(post(AI + "/conversations").header(HttpHeaders.AUTHORIZATION, LEFT))
                .andExpect(status().isOk()));
        String messages = AI + "/conversations/" + id + "/messages";
        String request = message(UUID.randomUUID(), "模拟上游超时");
        try {
            mvc.perform(post(messages).header(HttpHeaders.AUTHORIZATION, LEFT)
                            .contentType(MediaType.APPLICATION_JSON).content(request))
                    .andExpect(status().isGatewayTimeout()).andExpect(jsonPath("$.code").value(50400));
        } finally {
            TIMEOUT_RELEASE.countDown();
        }
        var failed = mvc.perform(get(messages).header(HttpHeaders.AUTHORIZATION, LEFT))
                .andExpect(jsonPath("$.data.items[0].status").value("FAILED"))
                .andExpect(jsonPath("$.data.items[0].question").value("模拟上游超时")).andReturn();
        long turnId = JSON.readTree(failed.getResponse().getContentAsByteArray()).path("data").path("items").path(0).path("id").asLong();
        assertEquals(turnId, readId(mvc.perform(post(messages).header(HttpHeaders.AUTHORIZATION, LEFT)
                        .contentType(MediaType.APPLICATION_JSON).content(request)).andExpect(status().isOk())));
        assertEquals(2, TIMEOUT_ATTEMPTS.get());
    }

    private void authenticateStudents() {
        when(authenticator.authenticate("student-left"))
                .thenReturn(new LoginPrincipal(1, 1, Role.STUDENT, "left", 0, false));
        when(authenticator.authenticate("student-right"))
                .thenReturn(new LoginPrincipal(2, 1, Role.STUDENT, "right", 0, false));
    }

    private static long readId(ResultActions result) throws Exception {
        return JSON.readTree(result.andReturn().getResponse().getContentAsByteArray()).path("data").path("id").asLong();
    }

    private static String message(UUID requestId, String question) {
        return JSON.writeValueAsString(Map.of("clientRequestId", requestId, "content", question));
    }

    private static String lastQuestion(JsonNode request) {
        JsonNode messages = request.path("messages");
        return messages.path(messages.size() - 1).path("content").asString();
    }

    private static HttpServer stubProvider() {
        try {
            var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/v1/chat/completions", exchange -> {
                try (exchange) {
                    if (!"Bearer local-test-key".equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
                        exchange.sendResponseHeaders(401, -1);
                        return;
                    }
                    JsonNode request = JSON.readTree(exchange.getRequestBody());
                    REQUESTS.add(request);
                    if (lastQuestion(request).equals("模拟上游超时") && TIMEOUT_ATTEMPTS.getAndIncrement() == 0) {
                        try {
                            TIMEOUT_RELEASE.await(5, TimeUnit.SECONDS);
                        } catch (InterruptedException exception) {
                            Thread.currentThread().interrupt();
                        }
                        return;
                    }
                    if (lastQuestion(request).equals("测试并发")) {
                        PROVIDER_RECEIVED.countDown();
                        try {
                            if (!PROVIDER_RELEASE.await(10, TimeUnit.SECONDS)) {
                                exchange.sendResponseHeaders(504, -1);
                                return;
                            }
                        } catch (InterruptedException exception) {
                            Thread.currentThread().interrupt();
                            return;
                        }
                    }
                    if (lastQuestion(request).equals("测试重试") && RETRIES.getAndIncrement() == 0) {
                        exchange.sendResponseHeaders(429, -1);
                        return;
                    }
                    byte[] body = """
                            {"choices":[{"message":{"role":"assistant","content":"DeepSeek 测试回复"}}]}
                            """.getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("Content-Type", "application/json");
                    exchange.sendResponseHeaders(200, body.length);
                    exchange.getResponseBody().write(body);
                }
            });
            server.start();
            return server;
        } catch (IOException exception) {
            throw new IllegalStateException("无法启动本地 DeepSeek 测试服务", exception);
        }
    }
}
