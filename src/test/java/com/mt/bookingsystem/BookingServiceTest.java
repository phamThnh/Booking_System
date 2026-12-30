package com.mt.bookingsystem;

import com.mt.bookingsystem.dto.response.BookingDto;
import com.mt.bookingsystem.entity.Booking;
import com.mt.bookingsystem.entity.Resource;
import com.mt.bookingsystem.entity.User;
import com.mt.bookingsystem.entity.Venue;
import com.mt.bookingsystem.repository.BookingRepository;
import com.mt.bookingsystem.repository.ResourceRepository;
import com.mt.bookingsystem.repository.UserRepository;
import com.mt.bookingsystem.service.BookingService;
import com.mt.bookingsystem.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private ResourceRepository resourceRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private EmailService emailService;

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private BookingService bookingService;

    private User customer;
    private User venueOwner;
    private Venue venue;
    private Resource resource;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(bookingService, "pendingExpirationMinutes", 10L);
        ReflectionTestUtils.setField(bookingService, "cancelDeadlineHours", 2L);

        venueOwner = new User();
        venueOwner.setUserId(10L);
        venueOwner.setEmail("owner@test.local");
        venueOwner.setFullName("Chủ Sân");
        venueOwner.setRole(User.Role.OWNER);

        customer = new User();
        customer.setUserId(20L);
        customer.setEmail("customer@test.local");
        customer.setFullName("Khách Hàng");
        customer.setRole(User.Role.CUSTOMER);

        venue = new Venue();
        venue.setVenueId(1L);
        venue.setUser(venueOwner);
        venue.setName("Sân Thể Thao Test");
        venue.setAddress("Hà Nội");
        venue.setOpenTime(LocalTime.of(6, 0));
        venue.setCloseTime(LocalTime.of(22, 0));

        resource = new Resource();
        resource.setResourceId(1L);
        resource.setVenue(venue);
        resource.setName("Sân A1");
        resource.setPricePerHour(new BigDecimal("200000"));
        resource.setStatus(Resource.ResourceStatus.AVAILABLE);
    }

    @Test
    void createBooking_Success_SendsBookedEventToSlotsTopic() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        LocalDateTime start = tomorrow.atTime(8, 0);
        LocalDateTime end = tomorrow.atTime(10, 0);

        BookingDto.CreateBookingRequest request = new BookingDto.CreateBookingRequest(1L, start, end);

        when(userRepository.findByEmail("customer@test.local")).thenReturn(Optional.of(customer));
        when(resourceRepository.findByIdWithLock(1L)).thenReturn(Optional.of(resource));
        when(bookingRepository.existsOverlappingBooking(eq(1L), eq(start), eq(end), anyList())).thenReturn(false);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            b.setBookingId(100L);
            return b;
        });

        BookingDto.BookingResponse response = bookingService.createBooking(request, "Customer@test.local ");

        assertNotNull(response);
        assertEquals(100L, response.id());
        assertEquals(Booking.BookingStatus.PENDING, response.status());
        assertEquals(Booking.PaymentStatus.UNPAID, response.paymentStatus());
        assertEquals(0, new BigDecimal("400000.00").compareTo(response.totalPrice()));

        ArgumentCaptor<BookingDto.SlotUpdateEvent> eventCaptor = ArgumentCaptor.forClass(BookingDto.SlotUpdateEvent.class);
        verify(messagingTemplate).convertAndSend(eq("/topic/resources/1/slots"), eventCaptor.capture());
        assertEquals("BOOKED", eventCaptor.getValue().eventType());
        assertEquals(1L, eventCaptor.getValue().resourceId());

        verify(emailService).sendBookingPendingEmail(
                eq("customer@test.local"),
                eq("Khách Hàng"),
                eq(response.bookingCode()),
                eq("Sân Thể Thao Test"),
                eq("Sân A1"),
                eq(start),
                eq(end),
                eq(response.totalPrice())
        );
    }

    @Test
    void createBooking_ThrowsIllegalState_WhenOverlap() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        LocalDateTime start = tomorrow.atTime(8, 0);
        LocalDateTime end = tomorrow.atTime(9, 0);

        when(userRepository.findByEmail("customer@test.local")).thenReturn(Optional.of(customer));
        when(resourceRepository.findByIdWithLock(1L)).thenReturn(Optional.of(resource));
        when(bookingRepository.existsOverlappingBooking(eq(1L), eq(start), eq(end), anyList())).thenReturn(true);

        BookingDto.CreateBookingRequest request = new BookingDto.CreateBookingRequest(1L, start, end);

        assertThrows(IllegalStateException.class, () -> bookingService.createBooking(request, "customer@test.local"));
        verify(bookingRepository, never()).save(any());
        verifyNoInteractions(messagingTemplate, emailService);
    }

    @Test
    void createBooking_ThrowsIllegalState_WhenResourceMaintenance() {
        resource.setStatus(Resource.ResourceStatus.MAINTENANCE);
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        BookingDto.CreateBookingRequest request = new BookingDto.CreateBookingRequest(
                1L, tomorrow.atTime(8, 0), tomorrow.atTime(9, 0)
        );

        when(userRepository.findByEmail("customer@test.local")).thenReturn(Optional.of(customer));
        when(resourceRepository.findByIdWithLock(1L)).thenReturn(Optional.of(resource));

        assertThrows(IllegalStateException.class, () -> bookingService.createBooking(request, "customer@test.local"));
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void createBooking_ThrowsIllegalState_WhenOutsideOperatingHours() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        BookingDto.CreateBookingRequest request = new BookingDto.CreateBookingRequest(
                1L, tomorrow.atTime(21, 0), tomorrow.atTime(23, 0)
        );

        when(userRepository.findByEmail("customer@test.local")).thenReturn(Optional.of(customer));
        when(resourceRepository.findByIdWithLock(1L)).thenReturn(Optional.of(resource));

        assertThrows(IllegalStateException.class, () -> bookingService.createBooking(request, "customer@test.local"));
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void cancelBooking_Success_SendsReleasedEventToSlotsTopic() {
        LocalDateTime start = LocalDateTime.now().plusHours(5);
        LocalDateTime end = start.plusHours(1);

        Booking booking = new Booking();
        booking.setBookingId(50L);
        booking.setBookingCode("BK12345678");
        booking.setUser(customer);
        booking.setResource(resource);
        booking.setStartTime(start);
        booking.setEndTime(end);
        booking.setTotalPrice(new BigDecimal("200000.00"));
        booking.setStatus(Booking.BookingStatus.PENDING);
        booking.setPaymentStatus(Booking.PaymentStatus.UNPAID);
        booking.setCreateAt(LocalDateTime.now());

        when(userRepository.findByEmail("customer@test.local")).thenReturn(Optional.of(customer));
        when(bookingRepository.findById(50L)).thenReturn(Optional.of(booking));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingDto.BookingResponse response = bookingService.cancelBooking(50L, "customer@test.local");

        assertEquals(Booking.BookingStatus.CANCELLED, response.status());

        ArgumentCaptor<BookingDto.SlotUpdateEvent> eventCaptor = ArgumentCaptor.forClass(BookingDto.SlotUpdateEvent.class);
        verify(messagingTemplate).convertAndSend(eq("/topic/resources/1/slots"), eventCaptor.capture());
        assertEquals("RELEASED", eventCaptor.getValue().eventType());
        verify(emailService).sendBookingCancelledEmail(
                eq("customer@test.local"), eq("Khách Hàng"), eq("BK12345678"),
                eq("Sân Thể Thao Test"), eq("Sân A1"), eq(start), eq(end)
        );
    }

    @Test
    void cancelBooking_PendingWithinDeadline_Success() {
        LocalDateTime start = LocalDateTime.now().plusMinutes(30);
        LocalDateTime end = start.plusHours(1);

        Booking booking = new Booking();
        booking.setBookingId(55L);
        booking.setBookingCode("BKPEND1234");
        booking.setUser(customer);
        booking.setResource(resource);
        booking.setStartTime(start);
        booking.setEndTime(end);
        booking.setTotalPrice(new BigDecimal("200000.00"));
        booking.setStatus(Booking.BookingStatus.PENDING);
        booking.setPaymentStatus(Booking.PaymentStatus.UNPAID);
        booking.setCreateAt(LocalDateTime.now());

        when(userRepository.findByEmail("customer@test.local")).thenReturn(Optional.of(customer));
        when(bookingRepository.findById(55L)).thenReturn(Optional.of(booking));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingDto.BookingResponse response = bookingService.cancelBooking(55L, "customer@test.local");

        assertEquals(Booking.BookingStatus.CANCELLED, response.status());
        verify(messagingTemplate).convertAndSend(eq("/topic/resources/1/slots"), any(BookingDto.SlotUpdateEvent.class));
    }

    @Test
    void cancelBooking_ThrowsIllegalState_WhenConfirmedPastDeadline() {
        LocalDateTime start = LocalDateTime.now().plusHours(1);
        Booking booking = new Booking();
        booking.setBookingId(51L);
        booking.setBookingCode("BK99999999");
        booking.setUser(customer);
        booking.setResource(resource);
        booking.setStartTime(start);
        booking.setEndTime(start.plusHours(1));
        booking.setStatus(Booking.BookingStatus.CONFIRMED);
        booking.setPaymentStatus(Booking.PaymentStatus.PAID);

        when(userRepository.findByEmail("customer@test.local")).thenReturn(Optional.of(customer));
        when(bookingRepository.findById(51L)).thenReturn(Optional.of(booking));

        assertThrows(IllegalStateException.class, () -> bookingService.cancelBooking(51L, "customer@test.local"));
    }

    @Test
    void cancelBooking_ThrowsAccessDenied_WhenNotOwner() {
        User stranger = new User();
        stranger.setUserId(99L);
        stranger.setEmail("stranger@test.local");
        stranger.setRole(User.Role.CUSTOMER);

        Booking booking = new Booking();
        booking.setBookingId(52L);
        booking.setUser(customer);
        booking.setResource(resource);
        booking.setStartTime(LocalDateTime.now().plusHours(5));
        booking.setEndTime(LocalDateTime.now().plusHours(6));
        booking.setStatus(Booking.BookingStatus.PENDING);

        when(userRepository.findByEmail("stranger@test.local")).thenReturn(Optional.of(stranger));
        when(bookingRepository.findById(52L)).thenReturn(Optional.of(booking));

        assertThrows(AccessDeniedException.class, () -> bookingService.cancelBooking(52L, "stranger@test.local"));
    }

    @Test
    void confirmPaymentMock_Success() {
        LocalDateTime start = LocalDateTime.now().plusHours(4);
        LocalDateTime end = start.plusHours(1);

        Booking booking = new Booking();
        booking.setBookingId(60L);
        booking.setBookingCode("BK55556666");
        booking.setUser(customer);
        booking.setResource(resource);
        booking.setStartTime(start);
        booking.setEndTime(end);
        booking.setTotalPrice(new BigDecimal("200000.00"));
        booking.setStatus(Booking.BookingStatus.PENDING);
        booking.setPaymentStatus(Booking.PaymentStatus.UNPAID);
        booking.setCreateAt(LocalDateTime.now().minusMinutes(2));

        when(userRepository.findByEmail("customer@test.local")).thenReturn(Optional.of(customer));
        when(bookingRepository.findById(60L)).thenReturn(Optional.of(booking));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingDto.BookingResponse response = bookingService.confirmPaymentMock(60L, "customer@test.local");

        assertEquals(Booking.BookingStatus.CONFIRMED, response.status());
        assertEquals(Booking.PaymentStatus.PAID, response.paymentStatus());
        verify(emailService).sendBookingConfirmedEmail(
                eq("customer@test.local"), eq("Khách Hàng"), eq("BK55556666"),
                eq("Sân Thể Thao Test"), eq("Sân A1"), eq(start), eq(end), eq(new BigDecimal("200000.00"))
        );
    }

    @Test
    void cancelExpiredBookings_CancelsAndSendsReleasedEvent() {
        LocalDateTime start = LocalDateTime.now().plusHours(6);
        LocalDateTime end = start.plusHours(1);

        Booking expired = new Booking();
        expired.setBookingId(70L);
        expired.setBookingCode("BKEXP12345");
        expired.setUser(customer);
        expired.setResource(resource);
        expired.setStartTime(start);
        expired.setEndTime(end);
        expired.setStatus(Booking.BookingStatus.PENDING);
        expired.setCreateAt(LocalDateTime.now().minusMinutes(15));

        when(bookingRepository.findByStatusAndCreateAtBefore(eq(Booking.BookingStatus.PENDING), any(LocalDateTime.class)))
                .thenReturn(List.of(expired));

        bookingService.cancelExpiredBookings();

        assertEquals(Booking.BookingStatus.CANCELLED, expired.getStatus());
        verify(bookingRepository).saveAll(List.of(expired));
        verify(emailService).sendBookingEmail(eq("customer@test.local"), contains("BKEXP12345"), anyString());
        verify(messagingTemplate).convertAndSend(eq("/topic/resources/1/slots"), any(BookingDto.SlotUpdateEvent.class));
    }
}
