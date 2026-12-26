package com.lostFound.lostFound;

import com.lostFound.lostFound.Entity.*;
import com.lostFound.lostFound.repository.*;
import com.lostFound.lostFound.service.ClaimService;
import com.lostFound.lostFound.dto.ClaimDtos.ClaimResponse;
import com.lostFound.lostFound.exception.ResourceNotFoundException;
import java.util.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ClaimVerificationTest {
    final ClaimRepo claims = mock(ClaimRepo.class);
    final FoundItemRepo foundRepo = mock(FoundItemRepo.class);
    final LostItemRepo lostRepo = mock(LostItemRepo.class);
    final ClaimService service = new ClaimService(claims, lostRepo, foundRepo);
    final LostItem lost = new LostItem();
    final FoundItem found = new FoundItem();
    final User owner = new User();
    final String feature = "Small green bicycle sticker";
    final String context = "Library near the stairs at noon";

    @BeforeEach void setup() {
        owner.setId(1L);
        lost.setReporter(owner);
        lost.setId(2L);
        lost.setStatus("LOST");
        lost.setLocation("Library");
        found.setId(3L);
        found.setStatus("FOUND");
        found.setItemName("Bottle");
        found.setLocation("Library");
        found.setDescription("Green sticker on bottle");
        when(lostRepo.findById(2L)).thenReturn(Optional.of(lost));
        when(foundRepo.findById(3L)).thenReturn(Optional.of(found));
        when(foundRepo.findPotentialMatches(null,null,"Library")).thenReturn(List.of(found));
        when(claims.save(any())).thenAnswer(call -> call.getArgument(0));
    }
    @Test void checksEvidenceWithoutApprovingOrDisclosingIt() {
        Claim claim=service.create(2L,3L,owner,feature,context);
        assertEquals("PENDING",claim.getStatus());
        assertTrue(claim.getMessage().contains("Finder description: shared words"));
        assertTrue(claim.getMessage().contains("Lost location: shared words"));
        assertNull(ClaimResponse.withoutProof(claim).message());
        assertTrue(ClaimResponse.from(claim).message().contains(feature));
    }
    @Test void uncertainEvidenceNeedsReview() {
        var claim=service.create(2L,3L,owner,"Engraved initials","Classroom at noon");
        assertTrue(claim.getMessage().contains("no clear overlap"));
        assertEquals("PENDING",claim.getStatus());
    }
    @Test void rejectsInvalidAnswers() {
        for (String bad : Arrays.asList(null, "", "ok", context, "a".repeat(241)))
            assertThrows(IllegalArgumentException.class, () -> service.create(2L,3L,owner,bad,context));
        assertEquals("FOUND",found.getStatus());
        verify(claims,never()).save(any());
    }
    @Test void rejectsWrongOwnerSelfClaimAndUnrelatedPair() {
        User other = new User();
        other.setId(99L);
        assertThrows(ResourceNotFoundException.class, () -> service.create(2L,3L,other,feature,context));
        found.setReporter(owner);
        assertThrows(IllegalArgumentException.class, () -> service.create(2L,3L,owner,feature,context));
        found.setReporter(other);
        when(foundRepo.findPotentialMatches(null,null,"Library")).thenReturn(List.of());
        assertThrows(IllegalArgumentException.class, () -> service.create(2L,3L,owner,feature,context));
        verify(claims,never()).save(any());
    }
}
