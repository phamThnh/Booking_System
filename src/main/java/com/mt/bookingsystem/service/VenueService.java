package com.mt.bookingsystem.service;

import com.mt.bookingsystem.dto.request.VenueDto;
import com.mt.bookingsystem.entity.Resource;
import com.mt.bookingsystem.entity.User;
import com.mt.bookingsystem.entity.Venue;
import com.mt.bookingsystem.repository.ResourceRepository;
import com.mt.bookingsystem.repository.UserRepository;
import com.mt.bookingsystem.repository.VenueRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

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

    private VenueDto.VenueResponse buildVenueRespone(Venue venue) {
        if(venue == null ) throw new IllegalStateException("Dữ liệu sân không hợp lệ");
        return new VenueDto.VenueResponse(venue.getVenueId(),venue.getName(),venue.getAddress(),venue.getOpenTime(),venue.getCloseTime(),venue.getUser().getFullName());
    }
    private VenueDto.ResourceResponse buildResourceRespone(Resource resource) {
        if(resource == null) throw new IllegalStateException("Dữ liệu của giá tiền không hợp lệ");
        return new VenueDto.ResourceResponse(resource.getResourceId(),resource.getVenue().getVenueId(),resource.getName(),resource.getPricePerHour(),resource.getStatus());
    }

    @Transactional
    public List<VenueDto.VenueResponse> getAllVenues() {
        List<Venue> venues = venueRepository.findAll();
        List<VenueDto.VenueResponse> responses = new ArrayList<>();
        if(venues.size() == 0 || venues == null) return responses;
        for(Venue v: venues) {
            VenueDto.VenueResponse venueResponse = buildVenueRespone(v);
            responses.add(venueResponse);
        }
        return responses;
    }

    @Transactional
    public List<VenueDto.ResourceResponse> getVenueResources(Long venueId) {
        if(venueId == null) throw new IllegalStateException("Id của venue không hợp lệ");
        List<Resource> resources = resourceRepository.findByVenueId(venueId);
        List<VenueDto.ResourceResponse> responses = new ArrayList<>();
        if(resources.size() == 0 || resources == null) return  responses;
        for(Resource r : resources) {
            responses.add(buildResourceRespone(r));
        }
        return responses;
    }

    //tạo sân mới
    @Transactional
    public VenueDto.VenueResponse createVenue(VenueDto.VenueRequest request, String ownerEmail) {
        if(request == null) throw new IllegalStateException("Dữ liệu đầu vào không hợp lệ");
        Venue venue = new Venue();
        venue.setName(request.name());
        venue.setAddress(request.address());
        venue.setCloseTime(request.closeTime());
        venue.setOpenTime(request.openTime());

        User user = userRepository.findByEmail(ownerEmail).orElseThrow(() -> new IllegalStateException("Chủ sân không tồn tại"));

        venue.setUser(user);

        //lưu venue vào csdl
        venueRepository.save(venue);
        return buildVenueRespone(venue);
    }

    //thêm nguồn vào cơ sở dữ liệu
    @Transactional
    public VenueDto.ResourceResponse addResource(Long venueId, VenueDto.ResourceRequest request, String ownerEmail) {
        //kiểm tra đầu vào
        if(request == null) throw new IllegalStateException("Dữ liệu đầu vào không hợp lệ");
        User user = userRepository.findByEmail(ownerEmail).orElseThrow(() -> new IllegalStateException("Chủ sân không tồn tại"));
        Venue venue = venueRepository.findById(venueId).orElseThrow(() -> new IllegalStateException("Dữ liệu sân không hợp lệ"));

        if(!venue.getUser().equals(user)) throw new IllegalStateException("Dữ liệu sân không này không thuộc quyền của bạn");
        //khởi tạo đối tượng resource
        Resource resource = new Resource();
        //cập nhật giá trị c thể thêm cho resource
        resource.setVenue(venue);
        resource.setName(request.name());
        resource.setStatus(Resource.ResourceStatus.AVAILABLE);
        resource.setPricePerHour(request.pricePerHour());
        //thêm resource và list của venue
        venue.getResources().add(resource);
        //lưu
        resourceRepository.save(resource);
        venueRepository.save(venue);
        //trả về đối tượng hiển thị ra màn hình
        return buildResourceRespone(resource);
    }

    @Transactional
    public VenueDto.ResourceResponse updateResourceStatus(Long resourceId, Resource.ResourceStatus status, String ownerEmail) {
        //kiểm tra đầu vào
        if(status == null) throw new IllegalStateException("dữ liệu trạng thái không hợp lệ");
        if(ownerEmail == null || ownerEmail.trim().isEmpty()) throw new IllegalStateException("Dữ liệu email để cập nhật trạng thái resource không hợp lệ");

        //lấy đối tượng resource từ cdsl
        Resource resource = resourceRepository.findById(resourceId).orElseThrow(() -> new IllegalStateException("id resource không hợp lệ"));
        //lấy đối tượng venue từ resource
        Venue venue = resource.getVenue();
        //kiểm tra email truyền vào có phải chủ của vennue
        if(!userRepository.findByEmail(ownerEmail).equals(venue.getUser())) throw new IllegalStateException("Dữ liệu sân này không thuộc quyền quản lý");
        //cập nhật trạng thái của đối tượng vừa lấy
        resource.setStatus(status);
        //lưu
        resourceRepository.save(resource);

        //trả về đối tượng để hiển thị ra màn hình
        return buildResourceRespone(resource);
    }
}
