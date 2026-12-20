package com.sentiexception.framework.handler;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(OutputCaptureExtension.class)
class ApiExceptionHandlerTests {
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new TestController())
            .setControllerAdvice(new ApiExceptionHandler()).build();

    @Test
    void businessErrorKeepsChallengeAndCustomMessage(CapturedOutput output) throws Exception {
        mvc.perform(get("/protected"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.code").value(40100))
                .andExpect(jsonPath("$.msg").value("请登录"));
        assertThat(output.getAll()).contains("WARN", "业务异常 | GET /protected", "code=40100")
                .doesNotContain("BizException: 请登录");
    }

    @Test
    void requestErrorsKeepStatusAndHeaders(CapturedOutput output) throws Exception {
        mvc.perform(get("/items"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(40000));
        mvc.perform(get("/items").param("id", "invalid-value"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(40000));
        mvc.perform(post("/items"))
                .andExpect(status().isMethodNotAllowed()).andExpect(header().exists(HttpHeaders.ALLOW))
                .andExpect(jsonPath("$.code").value(40500));
        mvc.perform(get("/missing"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value(40405));
        assertThat(output.getAll()).contains("WARN", "请求异常 | GET /items", "MethodArgumentTypeMismatchException")
                .doesNotContain("invalid-value");
    }

    @Test
    void unexpectedErrorLogsStackTraceAndReturnsGenericMessage(CapturedOutput output) throws Exception {
        var result = mvc.perform(get("/items?id=1&token=private-token"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value(50000))
                .andExpect(jsonPath("$.msg").value(BizCode.INTERNAL_SERVER_ERROR.getMsg()))
                .andExpect(jsonPath("$.timestamp").isNumber()).andReturn();
        assertThat(result.getResponse().getContentAsString()).doesNotContain("internal-detail");
        assertThat(output.getAll()).contains("ERROR", "系统异常 | GET /items", "IllegalStateException: internal-detail",
                "TestController.items").doesNotContain("private-token");
    }

    @RestController
    class TestController {
        @GetMapping("/protected")
        void protectedResource() {
            throw new BizException(BizCode.AUTH_REQUIRED, "请登录");
        }

        @GetMapping("/items")
        void items(@RequestParam("id") long id) {
            throw new IllegalStateException("internal-detail");
        }
    }
}
