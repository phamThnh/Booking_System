# Cấu trúc Dự án & Đặc tả Kỹ thuật (Bản Rút gọn) - Hệ thống Đặt lịch (Booking System)

Phiên bản tinh gọn dành cho sinh viên thực hiện cá nhân với **Java Spring Boot 3 (Maven, `jar`)**, **MySQL 8.x (Docker)**, mô hình **Package by Layer**, giao diện **JSP (JSTL)**, giữ nguyên các điểm nhấn kỹ thuật gồm **Pessimistic Lock**, **đa luồng (`@Async`, `@Scheduled`)** và **cập nhật thời gian thực (WebSocket STOMP)**.

---

## 1. Cấu trúc Thư mục Dự án (23 file Java)

> **Lưu ý khi dùng JSP với `<packaging>jar</packaging>`:** Thêm `tomcat-embed-jasper` và `jakarta.servlet.jsp.jstl`, đặt file `.jsp` tại `src/main/webapp/WEB-INF/views/`. Dùng **Spring Session** mặc định cho gọn khi chạy trực tiếp với JSP.

```text
booking-system/
├── src/
│   ├── main/
│   │   ├── java/com/example/booking/
│   │   │   ├── BookingSystemApplication.java   # Gắn @EnableAsync, @EnableScheduling
│   │   │   ├── config/
│   │   │   │   ├── SecurityConfig.java         # Spring Security (Session + BCrypt)
│   │   │   │   └── WebSocketConfig.java        # STOMP WebSocket + Bean ThreadPool (@Async)
│   │   │   ├── controller/
│   │   │   │   ├── AuthController.java         # API đăng ký, đăng nhập
│   │   │   │   ├── VenueController.java        # API CRUD cơ sở & sân/phòng
│   │   │   │   ├── BookingController.java      # API xem lịch trống, đặt/hủy lịch
│   │   │   │   └── PageController.java         # MVC Controller điều hướng JSP
│   │   │   ├── service/
│   │   │   │   ├── AuthService.java
│   │   │   │   ├── VenueService.java
│   │   │   │   ├── BookingService.java         # Khóa DB, @Scheduled, bắn WebSocket
│   │   │   │   └── EmailService.java           # Gửi email đa luồng (@Async)
│   │   │   ├── repository/
│   │   │   │   ├── UserRepository.java
│   │   │   │   ├── VenueRepository.java
│   │   │   │   ├── ResourceRepository.java
│   │   │   │   └── BookingRepository.java
│   │   │   ├── entity/
│   │   │   │   ├── User.java                   # Chứa enum Role
│   │   │   │   ├── Venue.java
│   │   │   │   ├── Resource.java               # Chứa enum ResourceStatus
│   │   │   │   └── Booking.java                # Chứa BookingStatus & PaymentStatus
│   │   │   ├── dto/
│   │   │   │   ├── AuthDto.java                # RegisterRequest, LoginRequest
│   │   │   │   ├── VenueDto.java               # VenueRequest, ResourceRequest
│   │   │   │   └── BookingDto.java             # CreateBookingRequest, BookingResponse, SlotUpdateEvent
│   │   │   └── exception/
│   │   │       └── GlobalExceptionHandler.java # Gom ApiResponse + xử lý lỗi chung
│   │   ├── resources/
│   │   │   └── application.yml                 # MySQL Docker, ddl-auto=update, Mail, JSP prefix/suffix
│   │   └── webapp/
│   │       ├── WEB-INF/views/
│   │       │   ├── login.jsp                   # Gộp tab đăng nhập / đăng ký
│   │       │   ├── venues.jsp                  # Danh sách cơ sở & sân/phòng
│   │       │   └── booking.jsp                 # Lịch real-time + lịch sử đơn
│   │       └── static/
│   │           └── booking.js                  # Fetch API + SockJS/STOMP real-time
│   └── test/
│       └── java/com/example/booking/
│           └── BookingServiceTest.java
├── docker-compose.yml                          # MySQL 8.x + Mailpit
├── pom.xml                                     # Maven (<packaging>jar</packaging>)
└── README.md
```

---

## 2. Cơ sở dữ liệu rút gọn (4 bảng)

| Bảng | Cột chính | Quan hệ |
| :--- | :--- | :--- |
| `users` | `id`, `email` (Unique), `password_hash`, `full_name`, `role` (`CUSTOMER`/`OWNER`/`ADMIN`), `created_at` | 1 – N với `venues` và `bookings` |
| `venues` | `id`, `owner_id` (FK), `name`, `address`, `open_time`, `close_time` | 1 – N với `resources` |
| `resources` | `id`, `venue_id` (FK), `name`, `price_per_hour`, `status` (`AVAILABLE`/`MAINTENANCE`) | 1 – N với `bookings` |
| `bookings` | `id`, `booking_code` (Unique), `user_id` (FK), `resource_id` (FK), `start_time`, `end_time`, `total_price`, `status` (`PENDING`/`CONFIRMED`/`CANCELLED`), `payment_status` (`UNPAID`/`PAID`), `created_at` | Thuộc 1 `users` và 1 `resources` |

> **Tối ưu:** Giai đoạn đầu dùng `spring.jpa.hibernate.ddl-auto=update` trong `application.yml` để Hibernate tự sinh bảng trên MySQL Docker; tạo Composite Index `@Index(columnList = "resource_id, start_time, end_time, status")` trên `@Table` của `Booking`.

---

## 3. Tech Stack & Dependencies (`pom.xml`)

| Nhóm | Công nghệ / Artifact ID | Vai trò |
| :--- | :--- | :--- |
| **Core** | `spring-boot-starter-web` | REST API và Spring MVC |
| **Frontend (JSP)** | `tomcat-embed-jasper`, `jakarta.servlet.jsp.jstl` | Biên dịch và hiển thị file `.jsp` |
| **Database** | `spring-boot-starter-data-jpa`, `mysql-connector-j` | Hibernate ORM, Pessimistic Lock, kết nối MySQL |
| **Security** | `spring-boot-starter-security` | Xác thực Session, phân quyền Role, mã hóa BCrypt |
| **Real-time** | `spring-boot-starter-websocket` | WebSocket STOMP cập nhật lịch trống tức thì |
| **Async / Mail** | `spring-boot-starter-mail` | Gửi email bất đồng bộ trên luồng nền |
| **Validation & Tiện ích** | `spring-boot-starter-validation`, `lombok` | Kiểm tra DTO và giảm boilerplate code |
| **Testing** | `spring-boot-starter-test` | JUnit 5 & Mockito |

---

## 4. Đặc tả Chi tiết Các Class Chính

### 4.1. Tầng Entity (`entity/`)
* **`User`:** Ánh xạ `users`, chứa `enum Role { CUSTOMER, OWNER, ADMIN }`.
* **`Venue`:** Ánh xạ `venues`, có phương thức `boolean isWithinOperatingHours(LocalTime start, LocalTime end)`.
* **`Resource`:** Ánh xạ `resources`, chứa `enum ResourceStatus { AVAILABLE, MAINTENANCE }`, có phương thức `boolean isAvailable()`.
* **`Booking`:** Ánh xạ `bookings`, chứa `enum BookingStatus { PENDING, CONFIRMED, CANCELLED }` và `enum PaymentStatus { UNPAID, PAID }`, có phương thức `long getDurationInMinutes()`.

### 4.2. Tầng Repository (`repository/`)
* **`UserRepository`:** `Optional<User> findByEmail(String email)`, `boolean existsByEmail(String email)`.
* **`VenueRepository`:** `List<Venue> findByOwnerId(Long ownerId)`.
* **`ResourceRepository`:** `Optional<Resource> findByIdWithLock(Long id)` (`@Lock(LockModeType.PESSIMISTIC_WRITE)`), `List<Resource> findByVenueId(Long venueId)`.
* **`BookingRepository`:**
  * `boolean existsOverlappingBooking(Long resourceId, LocalDateTime start, LocalDateTime end, List<BookingStatus> statuses)`.
  * `List<Booking> findByResourceIdAndStartTimeBetweenAndStatusIn(Long resourceId, LocalDateTime startOfDay, LocalDateTime endOfDay, List<BookingStatus> statuses)`.
  * `List<Booking> findByStatusAndCreatedAtBefore(BookingStatus status, LocalDateTime cutoffTime)`.
  * `List<Booking> findByUserIdOrderByCreatedAtDesc(Long userId)`.

### 4.3. Tầng Service (`service/`)
* **`AuthService`:** `register(RegisterRequest)` (kiểm tra trùng email, mã hóa BCrypt, lưu `User`).
* **`VenueService`:** `getAllVenues()`, `getVenueResources(Long venueId)`, `createVenue(VenueRequest, String ownerEmail)`, `addResource(Long venueId, ResourceRequest, String ownerEmail)`, `updateResourceStatus(Long resourceId, ResourceStatus)`.
* **`BookingService` (Trung tâm):**
  * `createBooking(CreateBookingRequest, String userEmail)` (`@Transactional`): Khóa `Resource` bằng `findByIdWithLock`, kiểm tra giờ mở cửa & trùng giờ, tính `totalPrice`, lưu đơn `PENDING`, gọi `emailService.sendBookingEmail(...)` (`@Async`) và gọi `messagingTemplate.convertAndSend(...)` phát sự kiện `BOOKED`.
  * `cancelBooking(Long bookingId, String userEmail)`: Kiểm tra quyền, cập nhật `CANCELLED`, gửi email và phát sự kiện `RELEASED`.
  * `getBookedSlotsByDate(Long resourceId, LocalDate date)`: Lấy danh sách khung giờ đã đặt trong ngày.
  * `getMyBookings(String userEmail)`: Lấy lịch sử đặt lịch của người dùng hiện tại.
  * `confirmPaymentMock(Long bookingId, String userEmail)`: Đổi `paymentStatus` sang `PAID` và `status` sang `CONFIRMED` (giả lập thanh toán nhanh).
  * `@Scheduled(fixedRate = 60000) @Transactional void cancelExpiredBookings()`: Quét đơn `PENDING` quá 10 phút, đổi sang `CANCELLED` và phát WebSocket `RELEASED`.
* **`EmailService`:** `@Async("taskExecutor") void sendBookingEmail(String toEmail, String subject, String content)` chạy trên luồng nền riêng.

### 4.4. Tầng Config, Controller & Exception
* **`SecurityConfig`:** Phân quyền public cho `/login`, `/venues`, `/api/v1/auth/**`, `/ws/**`, `/static/**`; các API khác yêu cầu đăng nhập; dùng `formLogin` Session mặc định.
* **`WebSocketConfig`:** Cấu hình STOMP broker `/topic`, endpoint `/ws` (`withSockJS()`), đồng thời khai báo `@Bean(name = "taskExecutor") Executor taskExecutor()` cho `@Async`.
* **`AuthController` / `VenueController` / `BookingController`:** Các REST Controller tương ứng tiền tố `/api/v1/...`.
* **`PageController`:** `showLoginPage()` → `"login"`, `showVenuesPage(Model)` → `"venues"`, `showBookingPage(Long resourceId, Model)` → `"booking"`.
* **`GlobalExceptionHandler`:** Chứa record/class `ApiResponse<T>` dùng chung và xử lý ngoại lệ tập trung (`@RestControllerAdvice`).

---

## 5. Xử lý Đa luồng & Thời gian thực (Giữ nguyên trọng tâm)

1. **Chống đặt trùng giờ (Concurrency):** `@Lock(LockModeType.PESSIMISTIC_WRITE)` trên `Resource` trong `BookingService.createBooking`.
2. **Gửi email bất đồng bộ (`@Async`):** Thực thi qua `ThreadPoolTaskExecutor` (Core: 4, Max: 8, Queue: 50), không chặn luồng HTTP response.
3. **Tự động hủy đơn quá hạn (`@Scheduled`):** Chạy mỗi 60 giây để giải phóng khung giờ giữ chỗ quá 10 phút.
4. **Real-time WebSocket (STOMP):** Khi có thay đổi trạng thái đơn (`BOOKED`/`RELEASED`), `BookingService` bắn `SlotUpdateEvent` vào `/topic/resources/{resourceId}/slots` để mọi trình duyệt đang mở `booking.jsp` đổi màu ô giờ ngay lập tức.

---

## 6. Quy ước Git & Commit

* Nhánh: `main` (ổn định), `develop` (tích hợp), `feat/<tính-năng>`, `fix/<lỗi>`.
* Commit theo chuẩn: `feat(booking): ...`, `fix(websocket): ...`, `test(booking): ...`, `chore(docker): ...`.