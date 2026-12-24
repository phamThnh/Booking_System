package com.mt.bookingsystem.service;

import com.mt.bookingsystem.dto.response.BookingDto;
import com.mt.bookingsystem.dto.response.BookingDto.BookingResponse;
import com.mt.bookingsystem.entity.Booking;
import com.mt.bookingsystem.entity.Resource;
import com.mt.bookingsystem.entity.User;
import com.mt.bookingsystem.entity.Venue;
import com.mt.bookingsystem.repository.BookingRepository;
import com.mt.bookingsystem.repository.ResourceRepository;
import com.mt.bookingsystem.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.util.List;
import java.util.UUID;

@Service
public class BookingService {
    private static final Logger log = LoggerFactory.getLogger(BookingService.class);
    private static final List<Booking.BookingStatus> ACTIVE_STATUSES = List.of(
            Booking.BookingStatus.PENDING,
            Booking.BookingStatus.CONFIRMED
    );

    private final BookingRepository bookingRepository;
    private final ResourceRepository resourceRepository;
    private final UserRepository userRepository;
    private final EmailService emailService;
    private final SimpMessagingTemplate messagingTemplate;

    @Value("${app.booking.pending-expiration-minutes:10}")
    private long pendingExpirationMinutes;

    @Value("${app.booking.cancel-deadline-hours:2}")
    private long cancelDeadlineHours;


    public BookingService(BookingRepository bookingRepository, ResourceRepository resourceRepository, UserRepository userRepository, EmailService emailService, SimpMessagingTemplate messagingTemplate) {
        this.bookingRepository = bookingRepository;
        this.resourceRepository = resourceRepository;
        this.userRepository = userRepository;
        this.emailService = emailService;
        this.messagingTemplate = messagingTemplate;
    }

    private BookingDto.BookingResponse buildBookingResponse(Booking b) {
           return new BookingDto.BookingResponse(b.getBookingId(),
                   b.getBookingCode(),
                   b.getResource().getResourceId(),
                   b.getResource().getName(),
                   b.getStartTime(),
                   b.getEndTime(),
                   b.getTotalPrice(),
                   b.getStatus(),
                   b.getPaymentStatus(),
                   b.getCreateAt());
    }

    //lấy danh sách đặt sân theo ngày chưa bị hủy
    @Transactional
    public List<BookingDto.BookingResponse> getBookedSlotsByDate(Long resourceId, LocalDate date) {
        if(resourceId == null) throw new IllegalArgumentException("Id resource khong hợp lệ");
        if(date == null) throw new IllegalArgumentException("Ngày tra cứu không hợp lệ");
        if(!resourceRepository.existsById(resourceId)) throw new IllegalStateException("Không tìm thấy sân với resourceId = "+resourceId);
        //phân tích thuộc tính date
        LocalDateTime startOfDay = date.atStartOfDay();
        LocalDateTime endOfDay = date.atTime(23,59,59);

        //chỉ lấy đơn PENDING và CONFIRMED
        List<Booking.BookingStatus> statuses = List.of(Booking.BookingStatus.CONFIRMED, Booking.BookingStatus.PENDING);

        //lấy từ csdl
        List<Booking> bookings = bookingRepository.findByResourceIdAndStartTimeBetweenAndStatusIn(resourceId,startOfDay,endOfDay,statuses);
        return bookings.stream().map(b->buildBookingResponse(b)).toList();
    }
    //Đặt sân
    @Transactional
    public BookingDto.BookingResponse createBooking(BookingDto.CreateBookingRequest request, String userEmail) {
        if(request == null) throw new IllegalArgumentException("Yêu cầu đặt sân không hợp lệ");
        if (userEmail == null || userEmail.isBlank()) {
            throw new IllegalArgumentException("Email người dùng không hợp lệ");
        }

        //kiểm tra thời gian bắt đầu đặt sân và kết thúc đặt sân phải ở tương lai
        LocalDateTime start = request.startTime();
        LocalDateTime end = request.endTime();
        if(start == null || end == null) throw new IllegalArgumentException("Thời gian bắt đầu và kết thúc không được để trống");
        if(!start.isAfter(LocalDateTime.now())) throw new IllegalStateException("Thời gian bắt đầu phải ở tương lai");
        if(!start.isBefore(end)) throw new IllegalStateException("thời gian kết thúc phải đặt sau thời gian bắt đầu");
        if(!start.toLocalDate().equals(end.toLocalDate())) throw new IllegalStateException("Chỉ hỗ trợ đặt lịch trong cùng một ngày");

        //lấy thông tin người đặt
        User user = userRepository.findByEmail(userEmail).orElseThrow(()-> new IllegalStateException("Thông tin người đặt không hợp lệ"));

        //lấy thông tin sân cần đặt có gắn khóa bi quan
        Resource resource = resourceRepository.findByIdWithLock(request.resourceId()).orElseThrow(()-> new IllegalStateException("Không tìm thấy sân"));

        //kiểm tra khả năng sử dụng của sân
        if(!resource.isAvailable()) throw new IllegalStateException("Tình trạng sân không khả dụng");

        //kiểm tra thời gian đặt sân có nằm trong giờ mở cửa
        LocalTime open = resource.getVenue().getOpenTime();
        LocalTime closed = resource.getVenue().getCloseTime();
        if (start.toLocalTime().isBefore(open) || end.toLocalTime().isAfter(closed)) {
            throw new IllegalStateException(
                    "Khung giờ đặt phải nằm trong giờ mở cửa (" + open + " - " + closed + ")"
            );
        }

        //kiểm tra khung giờ muốn đặt của sân đã tồn tại chưa
        if(bookingRepository.existsOverlappingBooking(request.resourceId(),start,end,ACTIVE_STATUSES)) {
            //nếu đã tồn tại
            throw new IllegalStateException("Khung giờ của sân đã được đặt");
        }

        //tính tổng tiền theo số phút
        long minutes = Duration.between(start,end).toMinutes(); //lấy khoảng thời gian theo số phút
        BigDecimal hour = BigDecimal.valueOf(minutes).divide(BigDecimal.valueOf(60),4, RoundingMode.HALF_UP);
        BigDecimal totalPrice = resource.getPricePerHour().multiply(hour).setScale(2,RoundingMode.HALF_UP);

        //tạo đơn đặt sân
        Booking booking = new Booking();
        booking.setBookingCode(generateBookingCode());
        booking.setCreateAt(LocalDateTime.now());
        booking.setResource(resource);
        booking.setStatus(Booking.BookingStatus.PENDING);
        booking.setPaymentStatus(Booking.PaymentStatus.UNPAID);
        booking.setStartTime(start);
        booking.setEndTime(end);
        booking.setTotalPrice(totalPrice);
        booking.setUser(user);

        //lưu vào csdl
        Booking saved = bookingRepository.save(booking);

        //tạo response
        BookingDto.BookingResponse response = buildBookingResponse(saved);
        BookingDto.SlotUpdateEvent slotUpdateEvent = new BookingDto.SlotUpdateEvent(
                resource.getResourceId(),
                start,
                end,
                "BOOKED"
        );

        //gửi email
        String recipientEmail = user.getEmail();
        String recipientName = user.getFullName();
        String venueName = resource.getVenue().getName();

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    emailService.sendBookingPendingEmail(
                            recipientEmail,
                            recipientName,
                            response.bookingCode(),
                            venueName,
                            response.resourceName(),
                            response.startTime(),
                            response.endTime(),
                            response.totalPrice()
                    );
                } catch (Exception ex) {
                    log.error("Không thể gửi email xác nhận đơn {}", response.bookingCode(), ex);
                }

                try {
                    messagingTemplate.convertAndSend(
                            "/topic/resources/" + response.resourceId(),
                            slotUpdateEvent
                    );
                } catch (Exception ex) {
                    log.error("Không thể bắn WebSocket cho resource {}", response.resourceId(), ex);
                }
            }
        });

        return response;
    }

    private String generateBookingCode() {
        return "BK" + UUID.randomUUID().toString().substring(0,8).toUpperCase();
    }

    //hủy đặt sân
    @Transactional
    public BookingResponse cancelBooking(Long bookingId, String userEmail) {
        if(bookingId == null) throw new IllegalArgumentException("Id đơn đặt sân không hợp lệ");
        if(userEmail == null || userEmail.isBlank()) throw new IllegalArgumentException("Emai người dùng không hợp lệ");

        //KIỂM TRA USER CÓ QUYỀN HỦY ĐƠN HAY KHÔNG
        //lấy đối tượng user từ email
        User user = userRepository.findByEmail(userEmail).orElseThrow(()-> new IllegalStateException("Người dùng không tồn tại"));
        //lấy đơn đặt sân đã tạo từ csdl
        Booking booking = bookingRepository.findById(bookingId).orElseThrow(() -> new IllegalStateException("Đơn đặt sân không tồn tại"));

        // 3. Kiểm tra quyền hủy: người đặt, ADMIN, hoặc chủ cơ sở (OWNER của venue)
        User bookingOwner = booking.getUser();
        Resource resource = booking.getResource();
        Venue venue = resource.getVenue();

        boolean isBookingOwner = bookingOwner.getEmail().equalsIgnoreCase(user.getEmail());
        boolean isAdmin = user.getRole() == User.Role.ADMIN;
        boolean isVenueOwner = user.getRole() == User.Role.OWNER
                && venue.getUser() != null
                && venue.getUser().getEmail().equalsIgnoreCase(user.getEmail());
        if (!isBookingOwner && !isAdmin && !isVenueOwner) {
            throw new AccessDeniedException("Bạn không có quyền hủy đơn đặt lịch này");
        }

        // Chỉ cho phép hủy đơn đang ở trạng thái PENDING hoặc CONFIRMED
        if (!ACTIVE_STATUSES.contains(booking.getStatus())) {
            throw new IllegalStateException("Đơn đặt lịch đã kết thúc hoặc đã bị hủy trước đó");
        }
        //Kiểm tra hạn chót hủy lịch (mặc định trước giờ bắt đầu tối thiểu 2 tiếng)
        // Áp dụng cho khách hàng; ADMIN và chủ cơ sở vẫn có thể hủy khẩn cấp khi cần
        LocalDateTime cancelDeadline = booking.getStartTime().minusHours(cancelDeadlineHours);
        if (!isAdmin && !isVenueOwner && LocalDateTime.now().isAfter(cancelDeadline)) {
            throw new IllegalStateException(
                    "Chỉ được phép hủy lịch trước giờ bắt đầu tối thiểu " + cancelDeadlineHours + " tiếng"
            );
        }
        // 6. Cập nhật trạng thái hủy
        booking.setStatus(Booking.BookingStatus.CANCELLED);
        // Nếu PaymentStatus của bạn có giá trị REFUNDED và đơn đã thanh toán:
        // if (booking.getPaymentStatus() == Booking.PaymentStatus.PAID) {
        //     booking.setPaymentStatus(Booking.PaymentStatus.REFUNDED);
        // }

        Booking saved = bookingRepository.save(booking);

        // 7. Chụp dữ liệu thuần trước khi rời transaction (do open-in-view: false)
        BookingResponse response = buildBookingResponse(saved);
        BookingDto.SlotUpdateEvent slotEvent = new BookingDto.SlotUpdateEvent(
                resource.getResourceId(),
                saved.getStartTime(),
                saved.getEndTime(),
                "RELEASED"
        );
        // Luôn gửi email thông báo cho chủ đơn (kể cả khi ADMIN/OWNER hủy hộ)
        String recipientEmail = bookingOwner.getEmail();
        String recipientName = bookingOwner.getFullName();
        String venueName = venue.getName();

        // 8. Gửi email @Async và bắn WebSocket nhả slot sau khi DB commit thành công
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    emailService.sendBookingCancelledEmail(
                            recipientEmail,
                            recipientName,
                            response.bookingCode(),
                            venueName,
                            response.resourceName(),
                            response.startTime(),
                            response.endTime()
                    );
                } catch (Exception ex) {
                    log.error("Không thể gửi email hủy đơn {}", response.bookingCode(), ex);
                }

                try {
                    messagingTemplate.convertAndSend(
                            "/topic/resources/" + response.resourceId(),
                            slotEvent
                    );
                } catch (Exception ex) {
                    log.error("Không thể bắn WebSocket RELEASED cho resource {}", response.resourceId(), ex);
                }
            }
        });

        return response;
    }

    @Transactional
    public List<BookingResponse> getMyBookings(String userEmail) {
        if(userEmail == null || userEmail.isBlank()) throw new IllegalArgumentException("Email không hợp lệ");

        //Lấy ra user
        User user = userRepository.findByEmail(userEmail).orElseThrow(()-> new IllegalStateException("Người dùng không tồn tại"));
        //lấy danh sách booking
        List<Booking> bookings = bookingRepository.findByUser_UserIdOrderByCreateAtDesc(user.getUserId());
        return bookings.stream().map(b->buildBookingResponse(b)).toList();

    }

    ///xác nhận thanh toán
    @Transactional
    public BookingResponse confirmPaymentMock(Long bookingId, String userEmail) {
        // 1. Kiểm tra đầu vào
        if (bookingId == null) {
            throw new IllegalArgumentException("ID đơn đặt lịch không hợp lệ");
        }
        if (userEmail == null || userEmail.isBlank()) {
            throw new IllegalArgumentException("Email người dùng không hợp lệ");
        }

        // 2. Lấy người thực hiện và đơn đặt lịch
        User actor = userRepository.findByEmail(userEmail.trim().toLowerCase())
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy tài khoản người dùng"));

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy đơn đặt lịch với id: " + bookingId));

        // 3. Kiểm tra quyền: người đặt đơn, ADMIN, hoặc chủ cơ sở (OWNER)
        User bookingOwner = booking.getUser();
        Resource resource = booking.getResource();
        Venue venue = resource.getVenue();

        boolean isBookingOwner = bookingOwner.getEmail().equalsIgnoreCase(actor.getEmail());
        boolean isAdmin = actor.getRole() == User.Role.ADMIN;
        boolean isVenueOwner = actor.getRole() == User.Role.OWNER
                && venue.getUser() != null
                && venue.getUser().getEmail().equalsIgnoreCase(actor.getEmail());

        if (!isBookingOwner && !isAdmin && !isVenueOwner) {
            throw new AccessDeniedException("Bạn không có quyền xác nhận thanh toán cho đơn đặt lịch này");
        }

        // 4. Kiểm tra trạng thái hiện tại của đơn
        if (booking.getPaymentStatus() == Booking.PaymentStatus.PAID
                || booking.getStatus() == Booking.BookingStatus.CONFIRMED) {
            throw new IllegalStateException("Đơn đặt lịch này đã được thanh toán và xác nhận trước đó");
        }
        if (booking.getStatus() != Booking.BookingStatus.PENDING) {
            throw new IllegalStateException("Chỉ có thể thanh toán cho đơn đang ở trạng thái PENDING");
        }

        // 5. Chặn thanh toán nếu đơn đã quá hạn giữ chỗ nhưng tác vụ @Scheduled chưa kịp quét
        if (booking.getCreateAt() != null
                && LocalDateTime.now().isAfter(booking.getCreateAt().plusMinutes(pendingExpirationMinutes))) {
            throw new IllegalStateException(
                    "Đơn đặt lịch đã quá hạn thanh toán (" + pendingExpirationMinutes + " phút). Vui lòng đặt lại khung giờ khác"
            );
        }

        // 6. Cập nhật trạng thái thanh toán & xác nhận đơn
        booking.setPaymentStatus(Booking.PaymentStatus.PAID);
        booking.setStatus(Booking.BookingStatus.CONFIRMED);

        Booking saved = bookingRepository.save(booking);

        // 7. Chụp dữ liệu thuần trước khi rời transaction (tránh LazyInitializationException do open-in-view: false)
        BookingResponse response = buildBookingResponse(saved);
        String recipientEmail = bookingOwner.getEmail();
        String recipientName = bookingOwner.getFullName();
        String venueName = venue.getName();

        // 8. Gửi email @Async sau khi DB commit thành công
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    emailService.sendBookingConfirmedEmail(
                            recipientEmail,
                            recipientName,
                            response.bookingCode(),
                            venueName,
                            response.resourceName(),
                            response.startTime(),
                            response.endTime(),
                            response.totalPrice()
                    );
                } catch (Exception ex) {
                    log.error("Không thể gửi email xác nhận thanh toán cho đơn {}", response.bookingCode(), ex);
                }
            }
        });

        return response;
    }
}
