package com.lostFound.lostFound.controller;

import com.lostFound.lostFound.Entity.FoundItem;
import com.lostFound.lostFound.Entity.LostItem;
import com.lostFound.lostFound.Entity.User;
import com.lostFound.lostFound.dto.AuthDtos.RegisterRequest;
import com.lostFound.lostFound.dto.AuthDtos.UserResponse;
import com.lostFound.lostFound.dto.ChatDtos.ChatRequest;
import com.lostFound.lostFound.dto.ChatDtos.ChatResponse;
import com.lostFound.lostFound.dto.ClaimDtos.ClaimRequest;
import com.lostFound.lostFound.dto.ClaimDtos.ClaimResponse;
import com.lostFound.lostFound.dto.ItemDtos.FoundItemResponse;
import com.lostFound.lostFound.dto.ItemDtos.ItemRequest;
import com.lostFound.lostFound.dto.ItemDtos.LostItemResponse;
import com.lostFound.lostFound.service.ChatbotService;
import com.lostFound.lostFound.service.GeminiChat;
import com.lostFound.lostFound.service.ChatbotService.Topic;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import com.lostFound.lostFound.service.ClaimService;
import com.lostFound.lostFound.service.ItemService;
import com.lostFound.lostFound.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api")
public class ApiController {
    private final UserService userService;
    private final ItemService itemService;
    private final ClaimService claimService;
    private final ChatbotService chatbotService;
    private final GeminiChat gemini;

    public ApiController(UserService userService, ItemService itemService,
                         ClaimService claimService, ChatbotService chatbotService, GeminiChat gemini) {
        this.gemini = gemini;
        this.userService = userService;
        this.itemService = itemService;
        this.claimService = claimService;
        this.chatbotService = chatbotService;
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return toUser(userService.register(request));
    }

    @GetMapping("/auth/me")
    public UserResponse me(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new org.springframework.security.authentication.AuthenticationCredentialsNotFoundException("Sign in required");
        }
        return toUser(currentUser(authentication));
    }

    @GetMapping("/lost-items")
    public List<LostItemResponse> lostItems(Authentication authentication) {
        return itemService.lostItemsFor(currentUser(authentication)).stream().map(LostItemResponse::from).toList();
    }

    @PostMapping(value = "/lost-items", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public LostItemResponse createLost(@Valid @ModelAttribute ItemRequest request,
                                       @RequestPart(required = false) MultipartFile image,
                                       Authentication authentication) {
        LostItem item = new LostItem();
        item.setItemName(request.itemName());
        item.setDescription(request.description());
        item.setLocation(request.location());
        return LostItemResponse.from(itemService.createLost(item, image, currentUser(authentication)));
    }

    @GetMapping("/found-items")
    public List<FoundItemResponse> foundItems(Authentication authentication) {
        return itemService.foundItemsFor(currentUser(authentication)).stream().map(FoundItemResponse::from).toList();
    }

    @GetMapping("/matches")
    public List<FoundItemResponse> matches(Authentication authentication) {
        return itemService.potentialFoundItemsFor(currentUser(authentication)).stream().map(i ->
                new FoundItemResponse(i.getId(), i.getItemName(), null, i.getLocation(),
                        i.getDateFound(), i.getImagePath(), i.getStatus(), null)).toList();
    }

    @PostMapping(value = "/found-items", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public FoundItemResponse createFound(@Valid @ModelAttribute ItemRequest request,
                                         @RequestPart(required = false) MultipartFile image,
                                         Authentication authentication) {
        FoundItem item = new FoundItem();
        item.setItemName(request.itemName());
        item.setDescription(request.description());
        item.setLocation(request.location());
        return FoundItemResponse.from(itemService.createFound(item, image, currentUser(authentication)));
    }

    @GetMapping("/claims")
    public List<ClaimResponse> claims(Authentication authentication) {
        return claimService.findFor(currentUser(authentication)).stream().map(ClaimResponse::withoutProof).toList();
    }

    @PostMapping("/claims")
    @ResponseStatus(HttpStatus.CREATED)
    public ClaimResponse createClaim(@Valid @RequestBody ClaimRequest request, Authentication authentication) {
        return ClaimResponse.withoutProof(claimService.create(
                request.lostItemId(),
                request.foundItemId(),
                currentUser(authentication),
                request.detail(), request.circumstances()));
    }

    @GetMapping("/admin/csrf")
    public java.util.Map<String, String> adminToken(org.springframework.security.web.csrf.CsrfToken token) {
        return java.util.Map.of("token", token.getToken());
    }

    @PostMapping("/admin/claims/{id}/approve")
    public ClaimResponse approve(@PathVariable Long id) {
        return ClaimResponse.from(claimService.approve(id));
    }

    @GetMapping("/admin/claims")
    public List<ClaimResponse> allClaims() {
        return claimService.findAll().stream().map(ClaimResponse::from).toList();
    }

    @PostMapping("/admin/claims/{id}/reject")
    public ClaimResponse reject(@PathVariable Long id) {
        return ClaimResponse.from(claimService.reject(id));
    }

    @PostMapping("/admin/claims/{id}/handover")
    public ClaimResponse handover(@PathVariable Long id) {
        return ClaimResponse.from(claimService.completeHandover(id));
    }

    @GetMapping("/admin/users")
    public List<UserResponse> users() {
        return userService.findAll().stream().map(this::toUser).toList();
    }

    @PostMapping("/chatbot")
    public ChatResponse chatbot(@Valid @RequestBody ChatRequest request, Authentication authentication) {
        Topic topic = chatbotService.classify(request.message(), request.topic());
        boolean hi = chatbotService.hindi(request.message());
        String answer = chatbotService.localAnswer(topic, request.message());
        boolean generated = false;
        if (topic == Topic.STATUS) {
            if (authentication != null && authentication.isAuthenticated()
                    && !(authentication instanceof AnonymousAuthenticationToken)) {
                User user = currentUser(authentication);
                List<String> lines = new java.util.ArrayList<>();
                itemService.lostItemsFor(user).stream().limit(5).forEach(i ->
                    lines.add("Lost · " + i.getItemName() + " — " + i.getStatus()));
                itemService.foundItemsFor(user).stream().limit(5).forEach(i ->
                    lines.add("Found · " + i.getItemName() + " — " + i.getStatus()));
                claimService.findFor(user).stream().limit(5).forEach(c ->
                    lines.add("Claim #" + c.getId() + " — " + c.getStatus()));
                answer = lines.isEmpty() ? (hi ? "Abhi koi report ya claim nahi hai." : "No reports or claims yet.")
                    : (hi ? "Aapki recent updates:" : "Your recent updates:") + "\n" + String.join("\n", lines);
            }
        } else if (Boolean.TRUE.equals(request.useGemini()) && !request.message().matches("(?is).*(password|otp|@|[0-9]{6,}).*")) {
            var response = gemini.answer(request.message(), topic);
            generated = response.isPresent();
            answer = response.orElse(answer);
        }
        return new ChatResponse(answer, topic.name(), gemini.enabled(), generated);
    }    private User currentUser(Authentication authentication) {
        String username = authentication == null ? null : authentication.getName();
        return userService.currentOrAnonymous(username);
    }

    private UserResponse toUser(User user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getEmail(), user.getPhone(), user.getRole());
    }
}
