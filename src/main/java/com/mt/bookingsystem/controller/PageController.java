package com.mt.bookingsystem.controller;

import com.mt.bookingsystem.dto.request.VenueDto;
import com.mt.bookingsystem.repository.ResourceRepository;
import com.mt.bookingsystem.service.VenueService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
public class PageController {
    private final VenueService venueService;
    private final ResourceRepository resourceRepository;

    public PageController(VenueService venueService, ResourceRepository resourceRepository) {
        this.venueService = venueService;
        this.resourceRepository = resourceRepository;
    }

    //hiển thị trang đăng nhập
    @GetMapping("/login")
    public String showLoginPage() {
        return "login";
    }

    //→ trả về "venues"
    @GetMapping({"/", "/venues"})
    public String showVenuesPage(Model model) {
        List<VenueDto.VenueResponse> venues = venueService.getAllVenues();
        Map<Long, List<VenueDto.ResourceResponse>> resourcesByVenueId = new HashMap<>();
        for (VenueDto.VenueResponse v : venues) {
            resourcesByVenueId.put(v.id(), venueService.getVenueResources(v.id()));
        }
        model.addAttribute("venues", venues);
        model.addAttribute("resourcesByVenueId", resourcesByVenueId);
        return "venues";
    }

    //trả về booking
    @GetMapping("/bookings/{resourceId}")
    public String showBookingPage(@PathVariable Long resourceId, Model model) {
        return "booking";
    }
}
