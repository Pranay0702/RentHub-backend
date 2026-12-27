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

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FileStorageServiceTest {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0, 1, 2};

    @TempDir Path dir;
    private final FileStorageService storage = new FileStorageService();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(storage, "uploadDir", dir.resolve("public").toString());
        ReflectionTestUtils.setField(storage, "privateDir", dir.resolve("private").toString());
    }

    @Test
    void image_isStoredInItsCategoryFolder() {
        String url = storage.store(new MockMultipartFile("f", "a.jpg", "image/jpeg", JPEG), Category.PROPERTIES);
        assertTrue(url.matches("/uploads/properties/.+\\.jpg"));
        assertTrue(Files.exists(dir.resolve("public").resolve(url.substring("/uploads/".length()))));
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
