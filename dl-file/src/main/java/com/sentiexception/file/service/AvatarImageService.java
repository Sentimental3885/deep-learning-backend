package com.sentiexception.file.service;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.file.mapper.BusinessFileMapper;
import com.sentiexception.infrastructure.s3.AmazonS3Client;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.exception.SdkException;

@Service
@RequiredArgsConstructor
public class AvatarImageService {
    private static final int MAX_BYTES = 2 * 1024 * 1024;
    private static final int MAX_SIDE = 2048;
    private static final Set<String> TYPES = Set.of("image/jpeg", "image/png", "image/webp");
    private final BusinessFileMapper mapper;
    private final AmazonS3Client storage;

    // 在开启写事务前校验不可变资产，绑定时再次检查草稿归属及状态。
    public void validate(long userId, long uploadId) {
        var file = mapper.findOwned(uploadId, userId).orElseThrow(() -> new BizException(BizCode.FILE_NOT_FOUND));
        if (!TYPES.contains(file.mimeType()) || file.fileSize() <= 0 || file.fileSize() > MAX_BYTES) {
            throw invalid();
        }
        byte[] bytes;
        try (var input = storage.getObjectStream(file.objectKey())) {
            bytes = input.readNBytes((int) file.fileSize() + 1);
            if (bytes.length != file.fileSize()) {
                input.abort();
                throw invalid();
            }
        } catch (SdkException | IOException | IllegalArgumentException ex) {
            throw new BizException(BizCode.FILE_STORAGE_UNAVAILABLE, ex);
        }
        validateImage(bytes, file.mimeType());
    }

    static void validateImage(byte[] bytes, String mime) {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw invalid();
            var reader = readers.next();
            try {
                String actual = "image/" + reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!TYPES.contains(actual) || !actual.equals(mime)) throw invalid();
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > MAX_SIDE || height > MAX_SIDE) throw invalid();
                reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException | IndexOutOfBoundsException ex) {
            throw invalid();
        }
    }

    private static BizException invalid() {
        return new BizException(BizCode.FILE_UPLOAD_INVALID_OBJECT, "请选择不超过 2 MB、边长不超过 2048 像素的 JPEG、PNG 或 WebP 图片");
    }
}
