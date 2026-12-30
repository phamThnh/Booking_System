package com.mt.bookingsystem.controller;

import com.mt.bookingsystem.dto.response.BookingDto;
import com.mt.bookingsystem.service.BookingService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class BookingController {
    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping("/resources/{resourceId}/availability")
    public ResponseEntity<List<BookingDto.BookingResponse>> getAvailability(
            @PathVariable Long resourceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate date) {
        return ResponseEntity.status(HttpStatus.OK).body(bookingService.getBookedSlotsByDate(resourceId, date));
    }

    @PostMapping("/bookings")
    public ResponseEntity<BookingDto.BookingResponse> createBooking(
            @Valid @RequestBody BookingDto.CreateBookingRequest request,
            Principal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bookingService.createBooking(request, principal.getName()));
    }

    @PatchMapping("/bookings/{id}/cancel")
    public ResponseEntity<BookingDto.BookingResponse> cancelBooking(
            @PathVariable Long id, Principal principal) {
        return ResponseEntity.status(HttpStatus.OK).body(bookingService.cancelBooking(id, principal.getName()));
    }

    @GetMapping({"/bookings/my-bookings", "/bookings/my"})
    public ResponseEntity<List<BookingDto.BookingResponse>> getMyBookings(
            Principal principal) {
        return ResponseEntity.status(HttpStatus.OK).body(bookingService.getMyBookings(principal.getName()));
    }

    @PostMapping("/bookings/{id}/pay-mock")
    public ResponseEntity<BookingDto.BookingResponse> confirmPaymentMock(
            @PathVariable Long id, Principal principal) {
        return ResponseEntity.status(HttpStatus.OK).body(bookingService.confirmPaymentMock(id, principal.getName()));
    }

}
