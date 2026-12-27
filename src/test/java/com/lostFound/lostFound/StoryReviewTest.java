package com.lostFound.lostFound;

import com.lostFound.lostFound.Entity.*;
import com.lostFound.lostFound.repository.*;
import com.lostFound.lostFound.service.SuccessStoryService;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StoryReviewTest {
    @Test void onlyFinderAfterClaimApproval() {
        var service = new SuccessStoryService(mock(SuccessStoryRepo.class), mock(ClaimRepo.class), mock(StoryPhotoRepo.class));
        var claim = new Claim();
        var item = new FoundItem();
        var finder = new User();
        finder.setId(1L);
        item.setReporter(finder);
        claim.setFoundItem(item);
        claim.setStatus("PENDING");
        assertEquals("UNAVAILABLE", service.status(claim, finder));
        claim.setStatus("HANDOVER_PENDING");
        assertEquals("READY", service.status(claim, finder));
        var other = new User();
        other.setId(2L);
        assertEquals("UNAVAILABLE", service.status(claim, other));
    }

    @Test void requiresHandoverAndSeparateDecision() {
        var claim = new Claim();
        var story = new SuccessStory();
        story.setClaim(claim);
        claim.setStatus("HANDOVER_PENDING");
        assertThrows(IllegalArgumentException.class, () -> story.review(true));
        claim.setStatus("HANDOVER_COMPLETED");
        assertEquals("PENDING", story.getReviewStatus());
        story.review(true);
        assertEquals("APPROVED", story.getReviewStatus());
        assertThrows(IllegalArgumentException.class, () -> story.review(false));
    }

    @Test void rejectedStoryStaysPrivate() {
        var story = new SuccessStory();
        story.review(false);
        assertEquals("REJECTED", story.getReviewStatus());
        assertThrows(IllegalArgumentException.class, () -> story.review(true));
    }
}
