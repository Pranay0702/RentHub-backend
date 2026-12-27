package com.rentHub.property.service;

import com.rentHub.property.dto.PropertyResponse;
import com.rentHub.property.entity.*;
import com.rentHub.property.repository.*;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import com.rentHub.shared.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;
import java.util.function.BiConsumer;

/** Photos, panoramas and videos of a listing. */
@Service
@RequiredArgsConstructor
public class PropertyMediaService {

    private static final int MAX_IMAGES = 20;
    private static final int MAX_TOURS_OR_VIDEOS = 10;

    private final PropertyRepository propertyRepository;
    private final PropertyService propertyService;
    private final PropertyMapper propertyMapper;
    private final PropertyImageRepository imageRepository;
    private final PropertyVideoRepository videoRepository;
    private final PropertyTour360Repository tour360Repository;
    private final FileStorageService fileStorageService;
    private final TransactionTemplate transaction;

    public PropertyResponse uploadImages(UUID propertyId, List<MultipartFile> files, String landlordEmail) {
        return addMedia(propertyId, landlordEmail, files, FileStorageService.Category.PROPERTIES, (property, urls) -> {
            for (String url : urls) {
                property.getImages().add(imageRepository.save(PropertyImage.builder()
                        .property(property)
                        .imageUrl(url)
                        .cover(property.getImages().isEmpty())
                        .build()));
            }
        });
    }

    public PropertyResponse uploadVideo(UUID propertyId, MultipartFile file, String landlordEmail) {
        return addMedia(propertyId, landlordEmail, List.of(file), FileStorageService.Category.VIDEOS,
                (property, urls) -> property.getVideos().add(videoRepository.save(PropertyVideo.builder()
                        .property(property)
                        .videoUrl(urls.get(0))
                        .build())));
    }

    public PropertyResponse uploadTour360(UUID propertyId, MultipartFile file, String landlordEmail) {
        return addMedia(propertyId, landlordEmail, List.of(file), FileStorageService.Category.TOURS_360,
                (property, urls) -> property.getTours360().add(tour360Repository.save(PropertyTour360.builder()
                        .property(property)
                        .tourUrl(urls.get(0))
                        .build())));
    }

    /**
     * Checks the listing, saves the files, then adds them to the listing. The files are handled between two short
     * transactions, so many uploads at once cannot use up the database connections.
     */
    private PropertyResponse addMedia(UUID propertyId, String landlordEmail, List<MultipartFile> files,
                                      FileStorageService.Category category, BiConsumer<Property, List<String>> attach) {
        transaction.executeWithoutResult(s -> checkRoomFor(propertyService.getOwned(propertyId, landlordEmail), files.size(), category));
        List<String> urls = new ArrayList<>();
        try {
            files.forEach(file -> urls.add(fileStorageService.store(file, category)));
            return transaction.execute(s -> {
                propertyRepository.findByIdWithLock(propertyId);
                Property property = propertyService.getOwned(propertyId, landlordEmail);
                checkRoomFor(property, files.size(), category);
                attach.accept(property, urls);
                return propertyMapper.toResponse(propertyRepository.save(property), null, false);
            });
        } catch (RuntimeException ex) {
            urls.forEach(fileStorageService::deleteFile);
            throw ex;
        }
    }

    private static void checkRoomFor(Property property, int added, FileStorageService.Category category) {
        int saved = switch (category) {
            case PROPERTIES -> property.getImages().size();
            case TOURS_360 -> property.getTours360().size();
            default -> property.getVideos().size();
        };
        int max = category == FileStorageService.Category.PROPERTIES ? MAX_IMAGES : MAX_TOURS_OR_VIDEOS;
        if (saved + added > max) {
            throw new BadRequestException("A listing can have at most " + max + " files of this kind");
        }
    }

    @Transactional
    public void deleteImage(UUID propertyId, UUID imageId, String landlordEmail) {
        Property property = propertyService.getOwned(propertyId, landlordEmail);
        PropertyImage image = property.getImages().stream().filter(i -> i.getId().equals(imageId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Image not found"));
        property.getImages().remove(image); // orphanRemoval deletes the row
        if (image.isCover() && !property.getImages().isEmpty()) {
            property.getImages().get(0).setCover(true);
        }
        propertyRepository.saveAndFlush(property);
        fileStorageService.deleteFile(image.getImageUrl());
    }

    @Transactional
    public PropertyResponse setCoverImage(UUID propertyId, UUID imageId, String landlordEmail) {
        Property property = propertyService.getOwned(propertyId, landlordEmail);
        if (property.getImages().stream().noneMatch(i -> i.getId().equals(imageId))) {
            throw new ResourceNotFoundException("Image not found");
        }
        property.getImages().forEach(i -> i.setCover(i.getId().equals(imageId)));
        return propertyMapper.toResponse(propertyRepository.save(property), null, true);
    }

    @Transactional
    public void deleteTour360(UUID propertyId, UUID tourId, String landlordEmail) {
        Property property = propertyService.getOwned(propertyId, landlordEmail);
        PropertyTour360 tour = property.getTours360().stream().filter(t -> t.getId().equals(tourId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("360 image not found"));
        property.getTours360().remove(tour);
        propertyRepository.saveAndFlush(property);
        fileStorageService.deleteFile(tour.getTourUrl());
    }

    @Transactional
    public void deleteVideo(UUID propertyId, UUID videoId, String landlordEmail) {
        Property property = propertyService.getOwned(propertyId, landlordEmail);
        PropertyVideo video = property.getVideos().stream().filter(v -> v.getId().equals(videoId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Video not found"));
        property.getVideos().remove(video);
        propertyRepository.saveAndFlush(property);
        fileStorageService.deleteFile(video.getVideoUrl());
    }
}
