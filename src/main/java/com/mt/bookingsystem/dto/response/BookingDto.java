package com.mt.bookingsystem.dto.response;

import com.mt.bookingsystem.entity.Booking;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class BookingDto {
    public record CreateBookingRequest(
            @NotNull Long resourceId,
            @NotNull @Future LocalDateTime startTime,
            @NotNull @Future LocalDateTime endTime
    ) {}

    public record BookingResponse(Long id, String bookingCode, Long resourceId,
                                  String resourceName, LocalDateTime startTime,
                                  LocalDateTime endTime, BigDecimal totalPrice,
                                  Booking.BookingStatus status,
                                  Booking.PaymentStatus paymentStatus,
                                  LocalDateTime createdAt) {
    }

    public record SlotUpdateEvent(Long resourceId, LocalDateTime startTime,
                                  LocalDateTime endTime, String eventType) {
    }
}