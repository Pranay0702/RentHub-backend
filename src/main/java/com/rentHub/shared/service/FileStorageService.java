package com.rentHub.shared.service;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import java.util.stream.Stream;
import java.util.List;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/**
 * Stores uploaded files. Public media goes to {@code uploads/<category>/} and is served at {@code /uploads/**}.
 * Identity documents go to a separate private directory that is never mapped to a URL.
 */
@Slf4j
@Service
public class FileStorageService {

    private static final long MB = 1024 * 1024L;
    private static final String PUBLIC_PREFIX = "/uploads/";
    private static final String PRIVATE_PREFIX = "private:";
    private static final String SMALL_SUFFIX = "-small.jpg";

    public enum Category {
        PROFILES("profiles", 10 * MB, FileType.IMAGES, 1600),
        PROPERTIES("properties", 10 * MB, FileType.IMAGES, 1600),
        // 4096 is the widest picture that every phone can show in the 360° viewer
        TOURS_360("360", 30 * MB, FileType.IMAGES, 4096),
        VIDEOS("videos", 30 * MB, FileType.VIDEOS, 0);

        private final String folder;
        private final long maxBytes;
        private final Set<FileType> allowed;
        private final int maxSide;

        Category(String folder, long maxBytes, Set<FileType> allowed, int maxSide) {
            this.folder = folder;
            this.maxBytes = maxBytes;
            this.allowed = allowed;
            this.maxSide = maxSide;
        }
    }

    /** Recognised by content, because the browser-supplied MIME type and file name can be forged. */
    enum FileType {
        JPEG("jpg"), PNG("png"), WEBP("webp"), PDF("pdf"), MP4("mp4"), WEBM("webm");

        static final Set<FileType> IMAGES = EnumSet.of(JPEG, PNG, WEBP);
        static final Set<FileType> VIDEOS = EnumSet.of(MP4, WEBM);
        static final Set<FileType> DOCUMENTS = EnumSet.of(JPEG, PNG, WEBP, PDF);

        final String extension;

        FileType(String extension) {
            this.extension = extension;
        }

        static FileType detect(byte[] h) {
            if (h.length >= 3 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF) return JPEG;
            if (h.length >= 8 && (h[0] & 0xFF) == 0x89 && ascii(h, 1, 3).equals("PNG")) return PNG;
            if (h.length >= 12 && ascii(h, 0, 4).equals("RIFF") && ascii(h, 8, 4).equals("WEBP")) return WEBP;
            if (h.length >= 5 && ascii(h, 0, 5).equals("%PDF-")) return PDF;
            if (h.length >= 8 && ascii(h, 4, 4).equals("ftyp")) return MP4;
            if (h.length >= 4 && (h[0] & 0xFF) == 0x1A && (h[1] & 0xFF) == 0x45
                    && (h[2] & 0xFF) == 0xDF && (h[3] & 0xFF) == 0xA3) return WEBM;
            return null;
        }

        private static String ascii(byte[] bytes, int offset, int length) {
            return new String(bytes, offset, length, StandardCharsets.ISO_8859_1);
        }
    }

    @Value("${app.upload.dir}")
    private String uploadDir;

    @Value("${app.upload.private-dir}")
    private String privateDir;

    /** Validates and stores public media; returns its URL path, e.g. {@code /uploads/properties/x.jpg}. */
    public String store(MultipartFile file, Category category) {
        FileType type = validate(file, category.maxBytes, category.allowed);
        String name = category.folder + "/" + UUID.randomUUID() + (category.maxSide > 0 ? ".jpg" : "." + type.extension);
        Path target = root(uploadDir).resolve(name);
        if (category.maxSide > 0) {
            saveImage(file, target, category.maxSide);
        } else {
            write(file, target);
        }
        return PUBLIC_PREFIX + name;
    }

    private void saveImage(MultipartFile file, Path target, int maxSide) {
        Path original = null;
        try {
            original = Files.createTempFile("renthub-", ".upload");
            write(file, original);
            ImageProcessor.save(original, target, maxSide);
            ImageProcessor.save(target, small(target), ImageProcessor.SMALL);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not store file", ex);
        } finally {
            try {
                if (original != null) Files.deleteIfExists(original);
            } catch (IOException ex) {
                log.warn("Could not delete temporary file {}", original);
            }
        }
    }

    /** photo.jpg becomes photo-small.jpg, the version shown on cards and in lists. */
    private static Path small(Path image) {
        String name = image.getFileName().toString();
        return image.resolveSibling(name.replaceFirst("\\.[^.]+$", "") + SMALL_SUFFIX);
    }

    /** Adds the small version for photos uploaded before it existed. The original files are not changed. */
    @Async
    @EventListener(ApplicationReadyEvent.class)
    public void addMissingSmallImages() {
        for (Category category : List.of(Category.PROFILES, Category.PROPERTIES)) {
            Path folder = root(uploadDir).resolve(category.folder);
            if (!Files.isDirectory(folder)) continue;
            try (Stream<Path> files = Files.list(folder)) {
                files.filter(f -> f.toString().matches(".+\\.(jpg|png|webp)") && !f.toString().endsWith(SMALL_SUFFIX))
                        .filter(f -> !Files.exists(small(f)))
                        .forEach(f -> {
                            try {
                                ImageProcessor.save(f, small(f), ImageProcessor.SMALL);
                            } catch (RuntimeException ex) {
                                log.warn("No small version for {}: {}", f.getFileName(), ex.getMessage());
                            }
                        });
            } catch (IOException ex) {
                log.warn("Could not read {}: {}", folder, ex.getMessage());
            }
        }
    }

    /** Stores an identity document privately; returns an opaque key for {@link #loadPrivate}. */
    public String storePrivateDocument(MultipartFile file) {
        FileType type = validate(file, 10 * MB, FileType.DOCUMENTS);
        String name = UUID.randomUUID() + "." + type.extension;
        write(file, root(privateDir).resolve(name));
        return PRIVATE_PREFIX + name;
    }

    public Resource loadPrivate(String key) {
        Path path = key != null && key.startsWith(PRIVATE_PREFIX)
                ? resolveInside(root(privateDir), key.substring(PRIVATE_PREFIX.length()))
                : null;
        if (path == null || !Files.isRegularFile(path)) {
            throw new ResourceNotFoundException("Document not found");
        }
        return new FileSystemResource(path);
    }

    /** Moves a file that an older version stored under the public folder into private storage. */
    public String moveToPrivate(String publicUrl) {
        if (publicUrl == null || !publicUrl.startsWith(PUBLIC_PREFIX)) {
            return publicUrl;
        }
        String relative = publicUrl.substring(PUBLIC_PREFIX.length());
        Path source = resolveInside(root(uploadDir), relative);
        if (source == null) {
            return publicUrl;
        }
        Path target = root(privateDir).resolve(source.getFileName().toString());
        try {
            if (Files.exists(source)) {
                Files.createDirectories(target.getParent());
                Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return PRIVATE_PREFIX + target.getFileName();
        } catch (IOException ex) {
            log.warn("Could not move {} to private storage: {}", relative, ex.getMessage());
            return publicUrl;
        }
    }

    /** Deletes a public file. External URLs and paths outside the upload folder are ignored. */
    public void deleteFile(String fileUrl) {
        if (fileUrl == null || !fileUrl.startsWith(PUBLIC_PREFIX)) {
            return;
        }
        Path path = resolveInside(root(uploadDir), fileUrl.substring(PUBLIC_PREFIX.length()));
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
            Files.deleteIfExists(small(path));
        } catch (IOException ex) {
            log.warn("Could not delete {}: {}", fileUrl, ex.getMessage());
        }
    }

    private FileType validate(MultipartFile file, long maxBytes, Set<FileType> allowed) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("File is empty");
        }
        if (file.getSize() > maxBytes) {
            throw new BadRequestException("File size must be under " + (maxBytes / MB) + "MB");
        }
        FileType type;
        try (InputStream in = file.getInputStream()) {
            type = FileType.detect(in.readNBytes(16));
        } catch (IOException ex) {
            throw new BadRequestException("Could not read the uploaded file");
        }
        if (type == null || !allowed.contains(type)) {
            throw new BadRequestException(allowed == FileType.VIDEOS ? "Only MP4 and WebM videos are allowed"
                    : allowed == FileType.DOCUMENTS ? "Only JPEG, PNG, WebP and PDF files are allowed"
                    : "Only JPEG, PNG, and WebP images are allowed");
        }
        return type;
    }

    private void write(MultipartFile file, Path target) {
        try (InputStream in = file.getInputStream()) {
            Files.createDirectories(target.getParent());
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not store file", ex);
        }
    }

    private static Path root(String dir) {
        return Paths.get(dir).toAbsolutePath().normalize();
    }

    private static Path resolveInside(Path root, String relative) {
        Path path = root.resolve(relative).normalize();
        return path.startsWith(root) && !path.equals(root) ? path : null;
    }
}
