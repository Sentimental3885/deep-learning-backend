package com.sentiexception.boot;

import com.sentiexception.file.FileUploadService;
import com.sentiexception.infrastructure.s3.AmazonS3Client;
import com.sentiexception.infrastructure.s3.AmazonS3Properties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = "spring.datasource.url=jdbc:mysql://127.0.0.1:1/deep_learning_test")
class DeepLearningApplicationTests {

    @Autowired
    private FileUploadService fileUploads;

    @Test
    void contextLoads() {
        assertNotNull(fileUploads);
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
            assertTrue(upload.url().contains("X-Amz-SignedHeaders=content-length%3Bcontent-type%3Bhost%3Bx-amz-checksum-sha256"));
            assertFalse(upload.headers().containsKey("host"));
            assertFalse(upload.headers().containsKey("content-length"));
        } finally {
            storage.destroy();
        }
    }
}