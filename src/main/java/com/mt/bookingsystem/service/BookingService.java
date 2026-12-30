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
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.util.HtmlUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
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

    private void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    private String slotTopic(Long resourceId) {
        return "/topic/resources/" + resourceId + "/slots";
    }

    //lấy danh sách đặt sân theo ngày chưa bị hủy
    @Transactional(readOnly = true)
    public List<BookingDto.BookingResponse> getBookedSlotsByDate(Long resourceId, LocalDate date) {
        if(resourceId == null) throw new IllegalArgumentException("Id resource không hợp lệ");
        if(date == null) throw new IllegalArgumentException("Ngày tra cứu không hợp lệ");
        if(!resourceRepository.existsById(resourceId)) throw new IllegalStateException("Không tìm thấy sân với resourceId = " + resourceId);
        //phân tích thuộc tính date
        LocalDateTime startOfDay = date.atStartOfDay();
        LocalDateTime endOfDayExclusive = date.plusDays(1).atStartOfDay();

        //chỉ lấy đơn PENDING và CONFIRMED
        List<Booking.BookingStatus> statuses = List.of(Booking.BookingStatus.CONFIRMED, Booking.BookingStatus.PENDING);

        //lấy từ csdl
        List<Booking> bookings = bookingRepository.findByResourceIdAndStartTimeBetweenAndStatusIn(resourceId, startOfDay, endOfDayExclusive, statuses);
        return bookings.stream().map(this::buildBookingResponse).toList();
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
        if(!start.isBefore(end)) throw new IllegalStateException("Thời gian kết thúc phải đặt sau thời gian bắt đầu");
        if(!start.toLocalDate().equals(end.toLocalDate())) throw new IllegalStateException("Chỉ hỗ trợ đặt lịch trong cùng một ngày");

        //lấy thông tin người đặt
        User user = userRepository.findByEmail(userEmail.trim().toLowerCase())
                .orElseThrow(() -> new IllegalStateException("Thông tin người đặt không hợp lệ"));

        //lấy thông tin sân cần đặt có gắn khóa bi quan
        Resource resource = resourceRepository.findByIdWithLock(request.resourceId())
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy sân"));

        //kiểm tra khả năng sử dụng của sân
        if(!resource.isAvailable()) throw new IllegalStateException("Tình trạng sân không khả dụng");

        //kiểm tra thời gian đặt sân có nằm trong giờ mở cửa
        Venue venue = resource.getVenue();
        if (!venue.isWithinOperatingHours(start.toLocalTime(), end.toLocalTime())) {
            throw new IllegalStateException(
                    "Khung giờ đặt phải nằm trong giờ mở cửa (" + venue.getOpenTime() + " - " + venue.getCloseTime() + ")"
            );
        }

        //kiểm tra khung giờ muốn đặt của sân đã tồn tại chưa
        if(bookingRepository.existsOverlappingBooking(request.resourceId(), start, end, ACTIVE_STATUSES)) {
            //nếu đã tồn tại
            throw new IllegalStateException("Khung giờ của sân đã được đặt");
        }

        //tính tổng tiền theo số phút
        long minutes = Duration.between(start, end).toMinutes(); //lấy khoảng thời gian theo số phút
        if (minutes <= 0) {
            throw new IllegalStateException("Thời lượng đặt lịch phải tối thiểu 1 phút");
        }
        BigDecimal hour = BigDecimal.valueOf(minutes).divide(BigDecimal.valueOf(60), 4, RoundingMode.HALF_UP);
        BigDecimal totalPrice = resource.getPricePerHour().multiply(hour).setScale(2, RoundingMode.HALF_UP);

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

        //gửi email và bắn WebSocket sau khi DB commit thành công
        String recipientEmail = user.getEmail();
        String recipientName = user.getFullName();
        String venueName = venue.getName();

        runAfterCommit(() -> {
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
                        slotTopic(response.resourceId()),
                        slotUpdateEvent
                );
            } catch (Exception ex) {
                log.error("Không thể bắn WebSocket cho resource {}", response.resourceId(), ex);
            }
        });

        return response;
    }

    private String generateBookingCode() {
        return "BK" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    //hủy đặt sân
    @Transactional
    public BookingResponse cancelBooking(Long bookingId, String userEmail) {
        if(bookingId == null) throw new IllegalArgumentException("Id đơn đặt sân không hợp lệ");
        if(userEmail == null || userEmail.isBlank()) throw new IllegalArgumentException("Email người dùng không hợp lệ");

        //KIỂM TRA USER CÓ QUYỀN HỦY ĐƠN HAY KHÔNG
        //lấy đối tượng user từ email
        User user = userRepository.findByEmail(userEmail.trim().toLowerCase())
                .orElseThrow(() -> new IllegalStateException("Người dùng không tồn tại"));
        //lấy đơn đặt sân đã tạo từ csdl
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new IllegalStateException("Đơn đặt sân không tồn tại"));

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
        // Kiểm tra hạn chót hủy lịch (mặc định trước giờ bắt đầu tối thiểu 2 tiếng)
        // Chỉ áp dụng cho đơn đã thanh toán/xác nhận (CONFIRMED) của khách hàng;
        // đơn PENDING (chưa thanh toán) được phép hủy ngay để giải phóng khung giờ; ADMIN và chủ cơ sở vẫn có thể hủy khẩn cấp khi cần
        LocalDateTime cancelDeadline = booking.getStartTime().minusHours(cancelDeadlineHours);
        if (booking.getStatus() == Booking.BookingStatus.CONFIRMED
                && !isAdmin
                && !isVenueOwner
                && LocalDateTime.now().isAfter(cancelDeadline)) {
            throw new IllegalStateException(
                    "Chỉ được phép hủy lịch đã xác nhận trước giờ bắt đầu tối thiểu " + cancelDeadlineHours + " tiếng"
            );
        }
        // 6. Cập nhật trạng thái hủy
        booking.setStatus(Booking.BookingStatus.CANCELLED);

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
        runAfterCommit(() -> {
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
                        slotTopic(response.resourceId()),
                        slotEvent
                );
            } catch (Exception ex) {
                log.error("Không thể bắn WebSocket RELEASED cho resource {}", response.resourceId(), ex);
            }
        });

        return response;
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> getMyBookings(String userEmail) {
        if(userEmail == null || userEmail.isBlank()) throw new IllegalArgumentException("Email không hợp lệ");

        //Lấy ra user
        User user = userRepository.findByEmail(userEmail.trim().toLowerCase())
                .orElseThrow(() -> new IllegalStateException("Người dùng không tồn tại"));
        //lấy danh sách booking
        List<Booking> bookings = bookingRepository.findByUser_UserIdOrderByCreateAtDesc(user.getUserId());
        return bookings.stream().map(this::buildBookingResponse).toList();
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
        runAfterCommit(() -> {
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
        });

        return response;
    }

    @Scheduled(fixedRateString = "${app.booking.expiration-check-rate-ms:60000}")
    @Transactional
    public void cancelExpiredBookings() {
        //Truy vấn các đơn PENDING đặt trước thgian hạn
        LocalDateTime schedule = LocalDateTime.now().minusMinutes(pendingExpirationMinutes);
        List<Booking> expiredBookings = bookingRepository.findByStatusAndCreateAtBefore(Booking.BookingStatus.PENDING, schedule);
        if (expiredBookings.isEmpty()) return;

        //cập nhật status của các đơn đó
        List<ExpiredBookingNotification> notifications = new ArrayList<>(expiredBookings.size());
        for (Booking booking : expiredBookings) {
            booking.setStatus(Booking.BookingStatus.CANCELLED);

            Resource resource = booking.getResource();
            User user = booking.getUser();
            Venue venue = resource.getVenue();

            notifications.add(new ExpiredBookingNotification(
                    booking.getBookingCode(),
                    user.getEmail(),
                    user.getFullName(),
                    venue.getName(),
                    resource.getResourceId(),
                    resource.getName(),
                    booking.getStartTime(),
                    booking.getEndTime()
            ));
        }

        bookingRepository.saveAll(expiredBookings);

        //Gửi email async và bắn WebSocket sau khi DB commit
        runAfterCommit(() -> {
            for (ExpiredBookingNotification item : notifications) {
                try {
                    String subject = "[Booking System] Đơn #" + item.bookingCode() + " đã tự động hủy do quá hạn thanh toán";
                    String htmlBody = buildExpiredBookingEmailBody(item);
                    emailService.sendBookingEmail(item.recipientEmail(), subject, htmlBody);
                } catch (Exception ex) {
                    log.error("Không thể gửi email hủy quá hạn cho đơn {}", item.bookingCode(), ex);
                }
                try {
                    BookingDto.SlotUpdateEvent slotEvent = new BookingDto.SlotUpdateEvent(
                            item.resourceId(),
                            item.startTime(),
                            item.endTime(),
                            "RELEASED"
                    );
                    messagingTemplate.convertAndSend(
                            slotTopic(item.resourceId()),
                            slotEvent
                    );
                } catch (Exception ex) {
                    log.error("Không thể bắn WebSocket RELEASED cho resource {}", item.resourceId(), ex);
                }
            }
        });
    }

    private record ExpiredBookingNotification(
            String bookingCode,
            String recipientEmail,
            String recipientName,
            String venueName,
            Long resourceId,
            String resourceName,
            LocalDateTime startTime,
            LocalDateTime endTime
    ) {}

    private String buildExpiredBookingEmailBody(ExpiredBookingNotification item) {
        DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        DateTimeFormatter timeFormatter = DateTimeFormatter.ofPattern("HH:mm");
        String dateText = item.startTime().format(dateFormatter);
        String timeRange = item.startTime().format(timeFormatter) + " - " + item.endTime().format(timeFormatter);

        String safeName = HtmlUtils.htmlEscape(item.recipientName() != null ? item.recipientName() : "Quý khách");
        String safeCode = HtmlUtils.htmlEscape(item.bookingCode());
        String safeVenue = HtmlUtils.htmlEscape(item.venueName());
        String safeResource = HtmlUtils.htmlEscape(item.resourceName());

        return """
            <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto; color: #1f2937; line-height: 1.5;">
                <h2 style="color: #dc2626;">Đơn đặt lịch đã tự động hủy do quá hạn</h2>
                <p>Xin chào <strong>%s</strong>,</p>
                <p>Đơn đặt lịch <strong>#%s</strong> của bạn đã quá thời hạn thanh toán <strong>%d phút</strong> nên hệ thống đã tự động hủy để giải phóng khung giờ:</p>
                <ul>
                    <li><strong>Cơ sở:</strong> %s</li>
                    <li><strong>Sân / Phòng:</strong> %s</li>
                    <li><strong>Ngày:</strong> %s</li>
                    <li><strong>Khung giờ:</strong> %s</li>
                </ul>
                <p>Nếu vẫn có nhu cầu sử dụng, vui lòng đặt lại khung giờ khác trên hệ thống.</p>
            </div>
            """.formatted(
                safeName,
                safeCode,
                pendingExpirationMinutes,
                safeVenue,
                safeResource,
                dateText,
                timeRange
        );
    }
}
