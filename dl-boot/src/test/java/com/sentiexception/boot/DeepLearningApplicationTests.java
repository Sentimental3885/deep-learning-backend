package com.sentiexception.boot;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.file.FileUploadService;
import com.sentiexception.infrastructure.s3.AmazonS3Client;
import com.sentiexception.infrastructure.s3.AmazonS3Properties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import io.jsonwebtoken.Jwts;

import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://127.0.0.1:1/deep_learning_test",
        "dl.auth.jwt-secret=MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE="
})
class DeepLearningApplicationTests {
    private static final String TEST_KEY = "MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE=";

    @Autowired
    private FileUploadService fileUploads;

    @Autowired
    private WebApplicationContext webContext;

    @Test
    void contextLoads() {
        assertNotNull(fileUploads);
    }

    @Test
    void distinguishesExpiredAccessTokenFromInvalidPurpose() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(webContext).build();
        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredJwt("access")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(BizCode.ACCESS_TOKEN_EXPIRED.getCode()));
        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredJwt("refresh")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(BizCode.ACCESS_TOKEN_INVALID.getCode()));
    }

    private static String expiredJwt(String purpose) {
        var key = new SecretKeySpec(Base64.getDecoder().decode(TEST_KEY), "HmacSHA256");
        var expired = Instant.now().minusSeconds(60);
        return Jwts.builder().subject("1").issuer("deep-learning").audience().add("deep-learning-web").and()
                .claim("sid", UUID.randomUUID().toString()).claim("token_use", purpose)
                .issuedAt(Date.from(expired.minusSeconds(15))).expiration(Date.from(expired))
                .signWith(key, Jwts.SIG.HS256).compact();
    }
    @Test
    void presignedPutBindsChecksumAndMetadata() {
        AmazonS3Client storage = new AmazonS3Client(new AmazonS3Properties(
                null, "test-access-key", "test-secret-key", "deep-learning-test", "us-east-1", false));
        try {
            var upload = storage.presignUpload("temp/test", 3, "text/plain",
                    "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Duration.ofMinutes(15));

            assertEquals(List.of("ungWv48Bz+pBQUDeXa4iI7ADYaOWF3qctBD/YfIAFa0="),
                    upload.headers().get("x-amz-checksum-sha256"));
            assertEquals(List.of("text/plain"), upload.headers().get("content-type"));
            assertEquals(List.of("SHA256"), upload.headers().get("x-amz-sdk-checksum-algorithm"));
            assertTrue(upload.url().contains(
                    "X-Amz-SignedHeaders=content-length%3Bcontent-type%3Bhost%3Bx-amz-checksum-sha256%3Bx-amz-sdk-checksum-algorithm"));
            assertFalse(upload.headers().containsKey("host"));
            assertFalse(upload.headers().containsKey("content-length"));
        } finally {
            storage.destroy();
        }
    }
}
