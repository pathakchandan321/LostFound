package com.lostFound.lostFound.service;

import com.lostFound.lostFound.Entity.Claim;
import com.lostFound.lostFound.Entity.SuccessStory;
import com.lostFound.lostFound.Entity.User;
import com.lostFound.lostFound.exception.ResourceNotFoundException;
import com.lostFound.lostFound.repository.ClaimRepo;
import com.lostFound.lostFound.repository.SuccessStoryRepo;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import com.lostFound.lostFound.repository.StoryPhotoRepo;
import com.lostFound.lostFound.Entity.StoryPhoto;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SuccessStoryService {
    private final SuccessStoryRepo storyRepo;
    private final ClaimRepo claimRepo;
    private final StoryPhotoRepo photos;

    public SuccessStoryService(SuccessStoryRepo storyRepo, ClaimRepo claimRepo,
                               StoryPhotoRepo photos) {
        this.storyRepo = storyRepo;
        this.claimRepo = claimRepo;
        this.photos = photos;
    }

    public List<SuccessStory> findAll() {
        return storyRepo.published();
    }

    public List<SuccessStory> pending() {
        return storyRepo.findByReviewStatusOrderByCreatedAtDesc("PENDING");
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public void review(Long id, boolean approve) {
        storyRepo.forReview(id).orElseThrow(() -> new ResourceNotFoundException("Story not found")).review(approve);
    }

    public String status(Claim claim, User author) {
        if (!("HANDOVER_COMPLETED".equals(claim.getStatus()) || "HANDOVER_PENDING".equals(claim.getStatus())
                || "APPROVED".equals(claim.getStatus())) || claim.getFoundItem() == null
                || claim.getFoundItem().getReporter() == null || author.getId() == null
                || !author.getId().equals(claim.getFoundItem().getReporter().getId())) return "UNAVAILABLE";
        return storyRepo.findByClaimId(claim.getId()).map(SuccessStory::getReviewStatus).orElse("READY");
    }

    public boolean canSubmit(Long claimId, User author) {
        return claimRepo.findById(claimId).filter(c -> "READY".equals(status(c, author))).isPresent();
    }

    @Transactional
    public SuccessStory create(Long claimId, String storyText, MultipartFile image, User author) {
        Claim claim = claimRepo.findById(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found"));
        if (!"READY".equals(status(claim, author)))
            throw new ResourceNotFoundException("Story unavailable");
        if (storyText == null || storyText.isBlank() || storyText.length() > 2000)
            throw new IllegalArgumentException("Enter a story of up to 2000 characters");
        SuccessStory successStory = new SuccessStory();
        successStory.setClaim(claim);
        successStory.setAuthor(author);
        successStory.setStory(storyText);
        if (image != null && !image.isEmpty()) {
            if (image.getSize() > 5242880) throw new IllegalArgumentException("Photo exceeds 5 MB");
            try {
                byte[] bytes = image.getBytes();
                String ext;
                if (bytes.length > 3 && bytes[0] == -1 && bytes[1] == -40 && bytes[2] == -1) ext = ".jpg";
                else if (bytes.length > 8 && java.nio.ByteBuffer.wrap(bytes).getLong() == 0x89504e470d0a1a0aL) ext = ".png";
                else throw new IllegalArgumentException("Choose a JPEG or PNG photo");
                String filename = java.util.UUID.randomUUID() + ext;
                photos.save(new StoryPhoto(filename, bytes));
                successStory.setImagePath(filename);
            } catch (java.io.IOException e) {
                throw new IllegalArgumentException("Unable to read photo", e);
            }
        }
        return storyRepo.save(successStory);
    }
}
