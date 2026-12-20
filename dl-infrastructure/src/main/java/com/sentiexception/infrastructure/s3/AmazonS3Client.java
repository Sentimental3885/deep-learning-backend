package com.sentiexception.infrastructure.s3;


import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class AmazonS3Client {

    private static final Duration UPLOAD_OPERATION_TIMEOUT = Duration.ofMinutes(1);

    private final AmazonS3Properties properties;
    private final S3Client s3Client;
    private final S3Presigner s3Presigner;

    public AmazonS3Client(AmazonS3Properties properties) {
        this.properties = properties;

        S3Configuration configuration = S3Configuration.builder()
                .pathStyleAccessEnabled(properties.pathStyleAccess())
                .chunkedEncodingEnabled(false)
                .build();

        Region region = Region.of(properties.region());
        var clientBuilder = S3Client.builder().region(region).serviceConfiguration(configuration);
        var presignerBuilder = S3Presigner.builder().region(region).serviceConfiguration(configuration);
        if (properties.endpoint() != null && !properties.endpoint().isBlank()) {
            URI endpoint = URI.create(properties.endpoint());
            clientBuilder.endpointOverride(endpoint);
            presignerBuilder.endpointOverride(endpoint);
        }

        boolean hasAccessKey = properties.accessKeyId() != null && !properties.accessKeyId().isBlank();
        boolean hasSecretKey = properties.secretAccessKey() != null && !properties.secretAccessKey().isBlank();
        if (hasAccessKey != hasSecretKey) {
            throw new IllegalArgumentException("S3 Access Key 与 Secret Key 需要一起设置");
        }
        if (hasAccessKey) {
            var credentials = StaticCredentialsProvider.create(
                    AwsBasicCredentials.create(properties.accessKeyId(), properties.secretAccessKey()));
            clientBuilder.credentialsProvider(credentials);
            presignerBuilder.credentialsProvider(credentials);
        }

        this.s3Client = clientBuilder.build();
        this.s3Presigner = presignerBuilder.build();
    }

    /** 签发单次 PUT，前端需发送返回的签名头，并直接以文件作为请求体。 */
    public PresignedUpload presignUpload(String objectKey, long size, String contentType,
                                         String sha256Hex, Duration ttl) {
        String checksum = Base64.getEncoder().encodeToString(HexFormat.of().parseHex(sha256Hex));
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(properties.bucket())
                .key(objectKey)
                .contentType(contentType)
                .contentLength(size)
                .checksumAlgorithm(ChecksumAlgorithm.SHA256)
                .checksumSHA256(checksum)
                .build();
        PresignedPutObjectRequest signedRequest = s3Presigner.presignPutObject(
                PutObjectPresignRequest.builder().signatureDuration(ttl).putObjectRequest(request).build());

        Map<String, List<String>> headers = new LinkedHashMap<>();
        signedRequest.signedHeaders().forEach((name, values) -> {
            // 浏览器按 URL 和文件请求体自动生成这两个头。
            if (!name.equalsIgnoreCase("host") && !name.equalsIgnoreCase("content-length")) {
                headers.put(name, List.copyOf(values));
            }
        });
        return new PresignedUpload(signedRequest.url().toString(), Map.copyOf(headers), signedRequest.expiration());
    }

    public UploadedObject headUpload(String objectKey) {
        HeadObjectResponse response = s3Client.headObject(request -> request
                .bucket(properties.bucket())
                .key(objectKey)
                .checksumMode(ChecksumMode.ENABLED)
                .overrideConfiguration(config -> config.apiCallTimeout(UPLOAD_OPERATION_TIMEOUT)));
        return new UploadedObject(response.contentLength(), response.contentType(), response.checksumSHA256(),
                response.eTag(), response.versionId());
    }

    public void copyVerifiedUpload(String sourceKey, String targetKey, UploadedObject source) {
        s3Client.copyObject(request -> request
                .sourceBucket(properties.bucket())
                .sourceKey(sourceKey)
                .sourceVersionId(source.versionId())
                .copySourceIfMatch(source.eTag())
                .destinationBucket(properties.bucket())
                .destinationKey(targetKey)
                .overrideConfiguration(config -> config.apiCallTimeout(UPLOAD_OPERATION_TIMEOUT)));
    }

    public record PresignedUpload(String url, Map<String, List<String>> headers, Instant expiresAt) {
    }

    public record UploadedObject(Long size, String contentType, String checksumSha256, String eTag, String versionId) {
    }

    /**
     * 上传文件到 Amazon S3
     * <p>
     * 将输入流转换为字节数组，保证 AWS SDK 在签名、发送或重试时
     * 可以重复读取上传内容。
     */
    public void upload(
            String objectKey,
            InputStream inputStream,
            long size,
            String contentType
    ) throws S3Exception {
        if (objectKey == null || objectKey.isBlank()) {
            throw new IllegalArgumentException("对象Key不能为空");
        }

        if (inputStream == null) {
            throw new IllegalArgumentException("上传文件输入流不能为空");
        }

        try {
            byte[] fileBytes = inputStream.readAllBytes();

            if (fileBytes.length == 0) {
                throw new IllegalArgumentException("上传文件内容不能为空");
            }

            // 使用实际读取到的字节数，避免传入的 size 与文件内容不一致
            long actualSize = fileBytes.length;

            if (size >= 0 && size != actualSize) {
                log.warn(
                        "上传文件大小与实际读取大小不一致：key={} declaredSize={} actualSize={}",
                        objectKey,
                        size,
                        actualSize
                );
            }

            PutObjectRequest request = PutObjectRequest.builder()
                    .bucket(properties.bucket())
                    .key(objectKey)
                    .contentType(
                            contentType == null || contentType.isBlank()
                                    ? "application/octet-stream"
                                    : contentType
                    )
                    .contentLength(actualSize)
                    .build();

            PutObjectResponse response = s3Client.putObject(
                    request,
                    RequestBody.fromBytes(fileBytes)
            );

            log.info(
                    "上传文件到 Amazon S3 成功：key={} size={} eTag={}",
                    objectKey,
                    actualSize,
                    response.eTag()
            );
        } catch (IOException e) {
            log.error(
                    "读取待上传文件失败：key={}",
                    objectKey,
                    e
            );

            throw new IllegalStateException(
                    "读取待上传文件失败：" + objectKey,
                    e
            );
        }
    }

    public void uploadIfAbsent(String key, byte[] bytes, String contentType) {
        try {
            s3Client.putObject(request -> request.bucket(properties.bucket()).key(key)
                    .ifNoneMatch("*").contentType(contentType)
                    .overrideConfiguration(config -> config.apiCallTimeout(Duration.ofSeconds(3))),
                    RequestBody.fromBytes(bytes));
        } catch (S3Exception failure) {
            if (failure.statusCode() != 412) throw failure;
        }
    }

    /**
     * 从Amazon S3中删除文件
     * @param objectKey 对象Key
     */
    public void delete(String objectKey) throws S3Exception {
        if (objectKey == null || objectKey.isBlank()) {
            throw new IllegalArgumentException("对象Key不能为空");
        }

        s3Client.deleteObject(
                req -> req
                        .bucket(properties.bucket())
                        .key(objectKey)
                        .overrideConfiguration(config -> config.apiCallTimeout(UPLOAD_OPERATION_TIMEOUT))
        );

        log.info(
                "删除 Amazon S3 文件成功：key={}",
                objectKey
        );
    }

    /**
     * 生成AWS API预签名URL
     */
    public String generatePresignedUrl(String objectKey) throws S3Exception {
        if (objectKey == null || objectKey.isBlank()) {
            throw new IllegalArgumentException("对象Key不能为空");
        }

        GetObjectRequest objectRequest = GetObjectRequest.builder()
                .bucket(properties.bucket())
                .key(objectKey)
                .build();

        GetObjectPresignRequest presignRequest =
                GetObjectPresignRequest.builder()
                        .signatureDuration(Duration.ofMinutes(10))
                        .getObjectRequest(objectRequest)
                        .build();

        return s3Presigner.presignGetObject(presignRequest)
                .url()
                .toString();
    }

    public PresignedDownload presignDownload(String objectKey, String contentDisposition, String contentType, Duration ttl) {
        var request = GetObjectRequest.builder().bucket(properties.bucket()).key(objectKey)
                .responseContentDisposition(contentDisposition).responseContentType(contentType).build();
        var signed = s3Presigner.presignGetObject(GetObjectPresignRequest.builder()
                .signatureDuration(ttl).getObjectRequest(request).build());
        return new PresignedDownload(signed.url().toString(), signed.expiration());
    }

    public record PresignedDownload(String url, Instant expiresAt) {}

    public ResponseInputStream<GetObjectResponse> getObjectStream(String objectKey) {
        GetObjectRequest objectRequest = GetObjectRequest.builder()
                .bucket(properties.bucket())
                .key(objectKey)
                .build();

        return s3Client.getObject(objectRequest);
    }

    @PreDestroy
    public void destroy() {
        if (s3Client != null) {
            s3Client.close();
        }

        if (s3Presigner != null) {
            s3Presigner.close();
        }
    }
}
