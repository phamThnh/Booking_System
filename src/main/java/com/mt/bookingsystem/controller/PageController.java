package com.mt.bookingsystem.controller;

import com.mt.bookingsystem.entity.Resource;
import com.mt.bookingsystem.entity.Venue;
import com.mt.bookingsystem.repository.ResourceRepository;
import com.mt.bookingsystem.repository.VenueRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Controller
public class PageController {
    private final VenueRepository venueRepository;
    private final ResourceRepository resourceRepository;

    public PageController(VenueRepository venueRepository, ResourceRepository resourceRepository) {
        this.venueRepository = venueRepository;
        this.resourceRepository = resourceRepository;
    }

    //hiển thị trang đăng nhập
    @GetMapping("/login")
    public String showLoginPage() {
        return "login";
    }

    //→ trả về "venues"
    @GetMapping({"/", "/venues"})
    public String showVenuesPage(Model model, Authentication authentication) {
        List<Venue> venues = venueRepository.findAllWithUserOrderByVenueIdAsc();
        Map<Long, List<Resource>> resourcesByVenueId = new HashMap<>();

        boolean isAdmin = false;
        boolean isOwner = false;
        String currentEmail = null;

        if (authentication != null && authentication.isAuthenticated()) {
            currentEmail = authentication.getName();
            isAdmin = authentication.getAuthorities().stream()
                    .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
            isOwner = authentication.getAuthorities().stream()
                    .anyMatch(a -> "ROLE_OWNER".equals(a.getAuthority()));
        }

        boolean canManageVenues = isAdmin || isOwner;
        Set<Long> manageableVenueIds = new HashSet<>();

        for (Venue v : venues) {
            resourcesByVenueId.put(v.getVenueId(), resourceRepository.findByVenueId(v.getVenueId()));
            if (isAdmin) {
                manageableVenueIds.add(v.getVenueId());
            } else if (isOwner && currentEmail != null && v.getUser() != null
                    && currentEmail.equalsIgnoreCase(v.getUser().getEmail())) {
                manageableVenueIds.add(v.getVenueId());
            }
        }

        model.addAttribute("venues", venues);
        model.addAttribute("resourcesByVenueId", resourcesByVenueId);
        model.addAttribute("canManageVenues", canManageVenues);
        model.addAttribute("isAdmin", isAdmin);
        model.addAttribute("manageableVenueIds", manageableVenueIds);
        return "venues";
    }

    //trả về booking
    @GetMapping("/bookings/{resourceId}")
    public String showBookingPage(@PathVariable Long resourceId, Model model) {
        Resource resource = resourceRepository.findByIdWithVenue(resourceId).orElse(null);
        if (resource == null) {
            return "redirect:/venues?notFound=true";
        }
        model.addAttribute("resource", resource);
        model.addAttribute("venue", resource.getVenue());
        return "booking";
    }
}
