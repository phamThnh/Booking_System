package com.mt.bookingsystem.dto.request;

import com.mt.bookingsystem.entity.Resource;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalTime;

public class VenueDto {
    public record VenueRequest(@NotBlank String name, String address, @NotNull LocalTime openTime, @NotNull LocalTime closeTime) {}
    public record VenueResponse(Long id, String name, String address, LocalTime openTime, LocalTime closeTime, String ownerName) {}
    public record ResourceRequest(@NotBlank String name, @NotNull @Positive BigDecimal pricePerHour) {}
    public record ResourceResponse(Long id, Long venueId, String name, BigDecimal pricePerHour, Resource.ResourceStatus status) {}
}
