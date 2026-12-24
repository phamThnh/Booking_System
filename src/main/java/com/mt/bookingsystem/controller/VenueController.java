package com.mt.bookingsystem.controller;

import com.mt.bookingsystem.dto.request.VenueDto;
import com.mt.bookingsystem.entity.Resource;
import com.mt.bookingsystem.service.VenueService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class VenueController {
    private final VenueService venueService;

    public VenueController(VenueService venueService) {
        this.venueService = venueService;
    }

    //lấy tổng danh sách sân
    @GetMapping("/venues")
    public ResponseEntity<List<VenueDto.VenueResponse>> getAllVenues() {
        return ResponseEntity.status(HttpStatus.OK).body(venueService.getAllVenues());
    }

    //lấy resource của một venue bất kì
    @GetMapping("/venues/{venueId}/resources")
    public ResponseEntity<List<VenueDto.ResourceResponse>> getVenueResources(@PathVariable Long venueId) {
        return ResponseEntity.status(HttpStatus.OK).body(venueService.getVenueResources(venueId));
    }
    //khởi tạo sân mới và hiển thị thông tin
    @PostMapping("/venues")
    public ResponseEntity<VenueDto.VenueResponse> createVenue(@Valid @RequestBody VenueDto.VenueRequest request, Principal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(venueService.createVenue(request, principal.getName()));
    }
    //Thêm mới resource
    @PostMapping("/venues/{venueId}/resources")
    public ResponseEntity<VenueDto.ResourceResponse> addResource(@PathVariable Long venueId, @Valid @RequestBody VenueDto.ResourceRequest request, Principal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(venueService.addResource(venueId,request, principal.getName()));
    }
    //cập nhật
    @PatchMapping("/resources/{resourceId}/status")
    public ResponseEntity<VenueDto.ResourceResponse> updateResourceStatus(@PathVariable Long resourceId, @RequestParam Resource.ResourceStatus status, Principal principal)  {
        return ResponseEntity.status(HttpStatus.OK).body(venueService.updateResourceStatus(resourceId,status,principal.getName()));
    }
}
