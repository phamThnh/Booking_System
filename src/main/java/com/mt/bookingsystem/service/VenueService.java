package com.mt.bookingsystem.service;

import com.mt.bookingsystem.dto.request.VenueDto;
import com.mt.bookingsystem.entity.Resource;
import com.mt.bookingsystem.entity.User;
import com.mt.bookingsystem.entity.Venue;
import com.mt.bookingsystem.repository.ResourceRepository;
import com.mt.bookingsystem.repository.UserRepository;
import com.mt.bookingsystem.repository.VenueRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class VenueService {
    private final VenueRepository venueRepository;
    private final ResourceRepository resourceRepository;
    private final UserRepository userRepository;

    public VenueService(VenueRepository venueRepository, ResourceRepository resourceRepository, UserRepository userRepository) {
        this.venueRepository = venueRepository;
        this.resourceRepository = resourceRepository;
        this.userRepository = userRepository;
    }

    private VenueDto.VenueResponse buildVenueResponse(Venue venue) {
        if(venue == null ) throw new IllegalStateException("Dữ liệu sân không hợp lệ");
        return new VenueDto.VenueResponse(venue.getVenueId(),venue.getName(),venue.getAddress(),venue.getOpenTime(),venue.getCloseTime(),venue.getUser().getFullName());
    }
    private VenueDto.ResourceResponse buildResourceResponse(Resource resource) {
        if(resource == null) throw new IllegalStateException("Dữ liệu của giá tiền không hợp lệ");
        return new VenueDto.ResourceResponse(resource.getResourceId(),resource.getVenue().getVenueId(),resource.getName(),resource.getPricePerHour(),resource.getStatus());
    }

    @Transactional
    public List<VenueDto.VenueResponse> getAllVenues() {
        List<Venue> venues = venueRepository.findAll();
        List<VenueDto.VenueResponse> responses = new ArrayList<>();
        if(venues.isEmpty()) return responses;
        for(Venue v: venues) {
            VenueDto.VenueResponse venueResponse = buildVenueResponse(v);
            responses.add(venueResponse);
        }
        return responses;
    }

    @Transactional
    public List<VenueDto.ResourceResponse> getVenueResources(Long venueId) {
        if(venueId == null) throw new IllegalStateException("Id của venue không hợp lệ");
        List<Resource> resources = resourceRepository.findByVenueId(venueId);
        List<VenueDto.ResourceResponse> responses = new ArrayList<>();
        if(resources == null || resources.isEmpty()) return  responses;
        for(Resource r : resources) {
            responses.add(buildResourceResponse(r));
        }
        return responses;
    }

    private boolean canManageVenue(Venue venue, User user) {
        return user.getRole() == User.Role.ADMIN
                || venue.getUser().getUserId().equals(user.getUserId());
    }

    @Transactional
    public VenueDto.VenueResponse createVenue(VenueDto.VenueRequest request, String ownerEmail) {
        if (request == null) throw new IllegalStateException("Dữ liệu đầu vào không hợp lệ");
        if (!request.openTime().isBefore(request.closeTime())) {
            throw new IllegalStateException("Giờ mở cửa phải trước giờ đóng cửa");
        }

        User user = userRepository.findByEmail(ownerEmail.trim().toLowerCase())
                .orElseThrow(() -> new IllegalStateException("Chủ sân không tồn tại"));

        Venue venue = new Venue();
        venue.setName(request.name().trim());
        venue.setAddress(request.address());
        venue.setOpenTime(request.openTime());
        venue.setCloseTime(request.closeTime());
        venue.setUser(user);

        Venue saved = venueRepository.save(venue);
        return buildVenueResponse(saved);
    }

    @Transactional
    public VenueDto.ResourceResponse addResource(Long venueId, VenueDto.ResourceRequest request, String ownerEmail) {
        if (request == null) throw new IllegalStateException("Dữ liệu đầu vào không hợp lệ");
        User user = userRepository.findByEmail(ownerEmail.trim().toLowerCase())
                .orElseThrow(() -> new IllegalStateException("Chủ sân không tồn tại"));
        Venue venue = venueRepository.findById(venueId)
                .orElseThrow(() -> new IllegalStateException("Dữ liệu sân không hợp lệ"));

        if (!canManageVenue(venue, user)) {
            throw new IllegalStateException("Cơ sở này không thuộc quyền quản lý của bạn");
        }

        Resource resource = new Resource();
        resource.setVenue(venue);
        resource.setName(request.name().trim());
        resource.setStatus(Resource.ResourceStatus.AVAILABLE);
        resource.setPricePerHour(request.pricePerHour());

        Resource saved = resourceRepository.save(resource);
        return buildResourceResponse(saved);
    }

    @Transactional
    public VenueDto.ResourceResponse updateResourceStatus(Long resourceId, Resource.ResourceStatus status, String ownerEmail) {
        if (status == null) throw new IllegalStateException("Dữ liệu trạng thái không hợp lệ");
        if (ownerEmail == null || ownerEmail.isBlank()) {
            throw new IllegalStateException("Email người dùng không hợp lệ");
        }

        User user = userRepository.findByEmail(ownerEmail.trim().toLowerCase())
                .orElseThrow(() -> new IllegalStateException("Tài khoản không tồn tại"));
        Resource resource = resourceRepository.findById(resourceId)
                .orElseThrow(() -> new IllegalStateException("Id resource không hợp lệ"));

        if (!canManageVenue(resource.getVenue(), user)) {
            throw new IllegalStateException("Dữ liệu sân này không thuộc quyền quản lý");
        }

        resource.setStatus(status);
        Resource saved = resourceRepository.save(resource);
        return buildResourceResponse(saved);
    }
}
