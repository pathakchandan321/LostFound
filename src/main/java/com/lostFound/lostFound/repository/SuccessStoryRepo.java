package com.lostFound.lostFound.repository;

import com.lostFound.lostFound.Entity.SuccessStory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SuccessStoryRepo extends JpaRepository<SuccessStory, Long> {
    @org.springframework.data.jpa.repository.Query("select s from SuccessStory s where s.reviewStatus is null or s.reviewStatus = 'APPROVED' order by s.createdAt desc")
    List<SuccessStory> published();
    List<SuccessStory> findByReviewStatusOrderByCreatedAtDesc(String status);
    Optional<SuccessStory> findFirstByImagePath(String imagePath);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select s from SuccessStory s where s.id = ?1")
    Optional<SuccessStory> forReview(Long id);
    Optional<SuccessStory> findByClaimId(Long claimId);
}
