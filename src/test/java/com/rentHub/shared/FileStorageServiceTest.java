package com.rentHub.shared;

import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import com.rentHub.shared.service.FileStorageService;
import com.rentHub.shared.service.FileStorageService.Category;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FileStorageServiceTest {

    private static byte[] photo(int width, int height) throws IOException {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "jpg", out);
        return out.toByteArray();
    }

    private Path file(String url) {
        return dir.resolve("public").resolve(url.substring("/uploads/".length()));
    }

    @TempDir Path dir;
    private final FileStorageService storage = new FileStorageService();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(storage, "uploadDir", dir.resolve("public").toString());
        ReflectionTestUtils.setField(storage, "privateDir", dir.resolve("private").toString());
    }

    @Test
    void image_isResizedAndStoredWithASmallVersion() throws Exception {
        String url = storage.store(new MockMultipartFile("f", "a.jpg", "image/jpeg", photo(3000, 1500)), Category.PROPERTIES);
        assertTrue(url.matches("/uploads/properties/.+\\.jpg"));
        assertEquals(1600, ImageIO.read(file(url).toFile()).getWidth());
        Path small = file(url.replace(".jpg", "-small.jpg"));
        assertEquals(640, ImageIO.read(small.toFile()).getWidth());

        storage.deleteFile(url);
        assertFalse(Files.exists(file(url)));
        assertFalse(Files.exists(small));
    }

    @Test
    void codeHiddenBehindAnImageHeader_isRejected() {
        byte[] fake = "\u00FF\u00D8\u00FF<script>alert(1)</script>".getBytes(StandardCharsets.ISO_8859_1);
        var file = new MockMultipartFile("f", "a.jpg", "image/jpeg", fake);
        assertThrows(BadRequestException.class, () -> storage.store(file, Category.PROPERTIES));
    }

    @Test
    void htmlDisguisedAsImage_isRejected() {
        var file = new MockMultipartFile("f", "a.jpg", "image/jpeg", "<script>alert(1)</script>".getBytes());
        assertThrows(BadRequestException.class, () -> storage.store(file, Category.PROFILES));
    }

    @Test
    void privateDocument_isOnlyReadableThroughItsKey() {
        String key = storage.storePrivateDocument(
                new MockMultipartFile("f", "id.pdf", "application/pdf", "%PDF-1.4".getBytes()));
        assertFalse(key.startsWith("/uploads/"));
        assertTrue(storage.loadPrivate(key).exists());
        assertThrows(ResourceNotFoundException.class, () -> storage.loadPrivate("private:../public/x"));
    }

    @Test
    void delete_cannotLeaveTheUploadFolder() throws Exception {
        Path outside = Files.writeString(dir.resolve("keep.txt"), "x");
        storage.deleteFile("/uploads/../keep.txt");
        storage.deleteFile(null);
        assertTrue(Files.exists(outside));
    }
}
