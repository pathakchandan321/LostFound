package com.lostFound.lostFound.controller;

import com.lostFound.lostFound.service.FileStorageService;
import com.lostFound.lostFound.repository.SuccessStoryRepo;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Path;

@RestController
public class SuccessStoryUploadController {
    private final com.lostFound.lostFound.repository.StoryPhotoRepo photos;
    private final FileStorageService storage;
    private final SuccessStoryRepo storyRepo;

    public SuccessStoryUploadController(FileStorageService storage, SuccessStoryRepo storyRepo, com.lostFound.lostFound.repository.StoryPhotoRepo photos) {
        this.photos = photos;
        this.storage = storage;
        this.storyRepo = storyRepo;
    }

    @GetMapping("/story-uploads/{fileName:.+}")
    public Resource upload(@PathVariable String fileName, jakarta.servlet.http.HttpServletRequest request) {
        Path path = storage.uploadPath().resolve(fileName).normalize();
        if (!path.startsWith(storage.uploadPath())) {
            throw new IllegalArgumentException("Invalid story image path");
        }
        var story = storyRepo.findFirstByImagePath(fileName)
                .filter(s -> "APPROVED".equals(s.getReviewStatus()) ||
                        (request.isUserInRole("ADMIN") && "PENDING".equals(s.getReviewStatus())))
                .orElseThrow(() -> new com.lostFound.lostFound.exception.ResourceNotFoundException("Story image not found"));
        return photos.findById(story.getImagePath()).<Resource>map(photo ->
                new org.springframework.core.io.ByteArrayResource(photo.getContent()) {
                    @Override public String getFilename() { return fileName; }
                }).orElseGet(() -> new FileSystemResource(path));
    }
}
