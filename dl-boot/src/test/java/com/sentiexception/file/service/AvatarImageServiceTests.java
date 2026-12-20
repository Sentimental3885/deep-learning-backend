package com.sentiexception.file.service;

import com.sentiexception.common.exception.BizException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AvatarImageServiceTests {
    @Test
    void acceptsSupportedImageBytes() throws IOException {
        AvatarImageService.validateImage(image("png", 24), "image/png");
        AvatarImageService.validateImage(image("jpeg", 24), "image/jpeg");
        byte[] webp = Base64.getDecoder().decode("UklGRhoAAABXRUJQVlA4TA0AAAAvAAAAEAcQERGIiP4HAA==");
        AvatarImageService.validateImage(webp, "image/webp");
    }

    @Test
    void rejectsExcessiveDimensionsTruncatedImagesAndMismatchedTypes() throws IOException {
        var large = image("png", 2049);
        var png = image("png", 32);
        assertThrows(BizException.class, () -> AvatarImageService.validateImage(large, "image/png"));
        assertThrows(BizException.class, () -> AvatarImageService.validateImage(png, "image/jpeg"));
        assertThrows(BizException.class, () -> AvatarImageService.validateImage(java.util.Arrays.copyOf(png, 30), "image/png"));
    }

    private byte[] image(String format, int width) throws IOException {
        var bytes = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(new BufferedImage(width, 16, BufferedImage.TYPE_INT_RGB), format, bytes));
        return bytes.toByteArray();
    }
}
