package com.rentHub.shared.service;

import com.rentHub.shared.exception.BadRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.UUID;

@Service
public class FileStorageService {

    @Value("${app.upload.dir}")
    private String uploadDir;

    // Whitelist only safe image types
    private static final List<String> ALLOWED_TYPES = List.of(
            "image/jpeg", "image/jpg", "image/png", "image/webp"
    );

    // Hard limit at 5MB regardless of application.
//    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024L;
    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024L;       // 5MB for regular images
    private static final long MAX_FILE_SIZE_360 = 30 * 1024 * 1024L;  // 30MB for 360 images


    public String storeFile(MultipartFile file, boolean is360) {
        validateFile(file, is360);
        try {
            Path uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(uploadPath);

            String ext = getExtension(file.getOriginalFilename());
            String fileName = UUID.randomUUID() + "." + ext;
            Path targetLocation = uploadPath.resolve(fileName);
            file.transferTo(targetLocation);

            return "/uploads/" + fileName;
        } catch (IOException ex) {
            throw new RuntimeException("Could not store file. Please try again.", ex);
        }
    }

    public void deleteFile(String fileUrl) {
        try {
            String fileName = fileUrl.replace("/uploads/", "");
            Path filePath = Paths.get(uploadDir).toAbsolutePath().normalize().resolve(fileName);
            Files.deleteIfExists(filePath);
        } catch (IOException ex) {
            // Log but don't throw — deletion failure shouldn't break the flow
        }
    }

    private void validateFile(MultipartFile file, boolean is360) {
        if (file == null || file.isEmpty())
            throw new BadRequestException("File is empty");
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_TYPES.contains(contentType.toLowerCase())) {
            throw new BadRequestException("Only JPEG, PNG, and WebP images are allowed");
        }

        //Size check
        long maxSize = is360 ? MAX_FILE_SIZE_360 : MAX_FILE_SIZE;
        if (file.getSize() > maxSize)
            throw new BadRequestException("File size must be under " + (maxSize / 1024 / 1024) + "MB");

        //Extension check
        String ext = getExtension(file.getOriginalFilename()).toLowerCase();
        if (!List.of("jpg", "jpeg", "png", "webp").contains(ext)) {
            throw new BadRequestException("Invalid file extension");
        }
    }

    private String getExtension(String filename) {
        if (filename == null || !filename.contains(".")) return "jpg";
        return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
    }
}
