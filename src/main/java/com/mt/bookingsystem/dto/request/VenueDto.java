package com.mt.bookingsystem.dto.request;

import com.mt.bookingsystem.entity.Resource;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalTime;

public class VenueDto {
    public record VenueRequest(
            @NotBlank(message = "Tên cơ sở không được để trống") String name,
            @NotBlank(message = "Địa chỉ không được để trống") String address,
            @NotNull(message = "Giờ mở cửa không được để trống") LocalTime openTime,
            @NotNull(message = "Giờ đóng cửa không được để trống") LocalTime closeTime
    ) {}
    public record VenueResponse(Long id, String name, String address, LocalTime openTime, LocalTime closeTime, String ownerName) {}
    public record ResourceRequest(
            @NotBlank(message = "Tên sân/phòng không được để trống") String name,
            @NotNull(message = "Đơn giá không được để trống")
            @Positive(message = "Đơn giá mỗi giờ phải lớn hơn 0") BigDecimal pricePerHour
    ) {}
    public record ResourceResponse(Long id, Long venueId, String name, BigDecimal pricePerHour, Resource.ResourceStatus status) {}
}
