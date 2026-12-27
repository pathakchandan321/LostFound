package com.lostFound.lostFound.controller;

import com.lostFound.lostFound.Entity.Claim;
import com.lostFound.lostFound.Entity.FoundItem;
import com.lostFound.lostFound.Entity.LostItem;
import com.lostFound.lostFound.Entity.User;
import com.lostFound.lostFound.service.ChatbotService;
import com.lostFound.lostFound.service.ClaimService;
import com.lostFound.lostFound.service.ItemService;
import com.lostFound.lostFound.service.UserService;
import com.lostFound.lostFound.service.SuccessStoryService;
import com.lostFound.lostFound.repository.NotificationRepo;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Controller
public class MainController {

    private final ItemService itemService;
    private final ClaimService claimService;
    private final UserService userService;
    private final ChatbotService chatbotService;
    private final NotificationRepo notificationRepo;
    private final SuccessStoryService successStoryService;

    public MainController(ItemService itemService, ClaimService claimService,
                          UserService userService, ChatbotService chatbotService, NotificationRepo notificationRepo,
                          SuccessStoryService successStoryService) {
        this.itemService = itemService;
        this.claimService = claimService;
        this.userService = userService;
        this.chatbotService = chatbotService;
        this.notificationRepo = notificationRepo;
        this.successStoryService = successStoryService;
    }

    @GetMapping("/")
    public String root() {
        return "redirect:/home";
    }

    @GetMapping("/home")
    public String index(Model model) {
        model.addAttribute("chatAnswer", null);
        model.addAttribute("successStories", successStoryService.findAll());
        return "index";
    }

    @GetMapping("/my-reports")
    public String myReports(Authentication authentication, Model model) {
        User user = currentUser(authentication);
        model.addAttribute("profile", user);
        model.addAttribute("lostItems", itemService.lostItemsFor(user));
        model.addAttribute("foundItems", itemService.foundItemsFor(user));
        model.addAttribute("notifications", notificationRepo.findByRecipientIdOrderByCreatedAtDesc(user.getId()));
        model.addAttribute("claims", claimService.findFor(user));
        model.addAttribute("potentialMatches", itemService.potentialFoundItemsFor(user));
        model.addAttribute("successStoryService", successStoryService);
        return "dashboard";
    }

    @GetMapping("/success-story/{claimId}")
    public String successStoryForm(@PathVariable Long claimId, Authentication authentication, Model model) {
        User user = currentUser(authentication);
        if (!successStoryService.canSubmit(claimId, user)) {
            throw new com.lostFound.lostFound.exception.ResourceNotFoundException("Success story not found");
        }
        model.addAttribute("claimId", claimId);
        return "success_story_form";
    }

    @PostMapping("/success-story/{claimId}")
    public String submitSuccessStory(@PathVariable Long claimId,
                                     @RequestParam String story,
                                     @RequestParam(value = "image", required = false) MultipartFile image,
                                     Authentication authentication) {
        successStoryService.create(claimId, story, image, currentUser(authentication));
        return "redirect:/my-reports#stories";
    }

    @GetMapping("/profile")
    public String profile(Authentication authentication, Model model) {
        model.addAttribute("profile", currentUser(authentication));
        return "profile";
    }

    @PostMapping("/profile/photo")
    public String updateProfilePhoto(@RequestParam("image") MultipartFile image, Authentication authentication) {
        userService.updateProfileImage(currentUser(authentication), image);
        return "redirect:/profile";
    }

    // Report lost
    @GetMapping("/User/report-lost")
    public String lostForm(Model m) {
        m.addAttribute("lostItem", new LostItem());
        return "User/lost_form";
    }

    @PostMapping("/User/report-lost")
    public String submitLost(@ModelAttribute LostItem lostItem,
            @RequestParam("image") MultipartFile file,
            Authentication authentication) {

        itemService.createLost(lostItem, file, currentUser(authentication));
        return "redirect:/my-reports";
    }

    // Report found (similar)
    @GetMapping("/User/report-found")
    public String foundForm(Model m) {
        m.addAttribute("foundItem", new FoundItem());
        return "User/found_form";
    }

    @PostMapping("/User/report-found")
    public String submitFound(@ModelAttribute FoundItem foundItem,
            @RequestParam("image") MultipartFile file,
            Authentication authentication) {

        itemService.createFound(foundItem, file, currentUser(authentication));
        return "redirect:/my-reports";
    }

    @GetMapping("/lost-items")
    public String listLost(Model m, @RequestParam(value = "q", required = false) String q) {
        return "redirect:/my-reports";
    }

    @GetMapping("/found-items")
    public String listFound(Model m, @RequestParam(value = "q", required = false) String q) {
        return "redirect:/my-reports";
    }

    // Claim create
    @PostMapping("/claim")
    public String claim(@RequestParam Long lostId, @RequestParam Long foundId,
                        @RequestParam String detail, @RequestParam String circumstances, Authentication authentication,
                        org.springframework.web.servlet.mvc.support.RedirectAttributes flash) {
        try {
            claimService.create(lostId, foundId, currentUser(authentication), detail, circumstances);
            flash.addFlashAttribute("claimNotice", "Claim sent for admin review. Check Claims and return stories for updates.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("claimNotice", ex.getMessage());
        }
        return "redirect:/my-reports";
    }

    @GetMapping("/claims")
    public String listClaims(Model m) {
        return "redirect:/my-reports";
    }

    // Admin approve/reject
    @PostMapping("/admin/claim/{id}/approve")
    public String approve(@PathVariable Long id) {
        claimService.approve(id);
        return "redirect:/admin#claims";
    }

    @PostMapping("/admin/claim/{id}/reject")
    public String reject(@PathVariable Long id) {
        claimService.reject(id);
        return "redirect:/admin#claims";
    }

    @PostMapping("/admin/claim/{id}/handover")
    public String completeHandover(@PathVariable Long id) {
        claimService.completeHandover(id);
        return "redirect:/admin#claims";
    }

    @PostMapping("/admin/lost/{id}/delete")
    public String deleteLost(@PathVariable Long id) {
        itemService.deleteLost(id);
        return "redirect:/admin#claims";
    }

    @PostMapping("/admin/found/{id}/delete")
    public String deleteFound(@PathVariable Long id) {
        itemService.deleteFound(id);
        return "redirect:/admin#claims";
    }

    @PostMapping("/admin/claim/{id}/delete")
    public String deleteClaim(@PathVariable Long id) {
        claimService.delete(id);
        return "redirect:/admin#claims";
    }

    @PostMapping("/admin/user/{id}/delete")
    public String deleteUser(@PathVariable Long id) {
        userService.delete(id);
        return "redirect:/admin#claims";
    }

    @PostMapping("/admin/story/{id}/review")
    public String reviewStory(@PathVariable Long id, @RequestParam boolean approve) {
        successStoryService.review(id, approve);
        return "redirect:/admin#stories";
    }

    // Admin dashboard
    @GetMapping("/admin")
    public String adminDashboard(Model m) {
        m.addAttribute("lost", itemService.lostItems(null));
        m.addAttribute("found", itemService.foundItems(null));
        m.addAttribute("claims", claimService.findAll());
        m.addAttribute("stories", successStoryService.pending());
        m.addAttribute("users", userService.findAll());
        return "admin";
    }

    @PostMapping("/chat")
    public String chat(@RequestParam String message, Model model) {
        model.addAttribute("chatAnswer", chatbotService.reply(message));
        model.addAttribute("successStories", successStoryService.findAll());
        return "index";
    }

    private User currentUser(Authentication authentication) {
        String username = authentication == null ? null : authentication.getName();
        return userService.currentOrAnonymous(username);
    }
}
