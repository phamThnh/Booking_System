package com.mt.bookingsystem.dto.response;

import com.mt.bookingsystem.entity.Booking;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class BookingDto {
    public record CreateBookingRequest(
            @NotNull(message = "Vui lòng chọn sân/phòng") Long resourceId,
            @NotNull(message = "Thời gian bắt đầu không được để trống")
            @Future(message = "Thời gian bắt đầu phải ở tương lai") LocalDateTime startTime,
            @NotNull(message = "Thời gian kết thúc không được để trống")
            @Future(message = "Thời gian kết thúc phải ở tương lai") LocalDateTime endTime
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
