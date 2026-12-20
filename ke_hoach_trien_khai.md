# Kế hoạch Triển khai Chi tiết Từng Class (Bản Rút gọn 14 Ngày) - Booking System

Tài liệu đặc tả triển khai theo từng ngày cho dự án **Hệ thống Đặt lịch (Booking System)** bản rút gọn: **23 file Java**, **4 bảng MySQL (`users`, `venues`, `resources`, `bookings`)**, **Maven (`jar`)**, **Spring Security Session + JSP**, **Pessimistic Lock**, **đa luồng (`@Async`, `@Scheduled`)** và **WebSocket STOMP**.

---

## Tuần 1: Khởi tạo, Entity, Repository, Security & Giao diện JSP (Ngày 1 – 7)

### Ngày 1: Khởi tạo dự án & Cấu hình nền
* **Files:** `pom.xml`, `docker-compose.yml`, `application.yml`, `BookingSystemApplication.java`
* **`BookingSystemApplication`** (`@SpringBootApplication`, `@EnableAsync`, `@EnableScheduling`)
  * **Thuộc tính:** *(không có)*
  * **Phương thức:**
    * `public static void main(String[] args)` — đồng bộ múi giờ `Asia/Ho_Chi_Minh` và khởi chạy Spring Boot.

---

### Ngày 2: Tầng Entity (`entity/`) — 4 Class, 4 bảng MySQL

#### 1. `entity/User.java` (`@Entity`, `@Table(name = "users")`)
* **Enum lồng bên trong:** `public enum Role { CUSTOMER, OWNER, ADMIN }`
* **Thuộc tính:**
  * `private Long id;` (`@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)`)
  * `private String email;` (`unique = true`, `nullable = false`)
  * `private String passwordHash;` (`name = "password_hash"`, `nullable = false`)
  * `private String fullName;` (`name = "full_name"`, `nullable = false`)
  * `private Role role;` (`@Enumerated(EnumType.STRING)`, `nullable = false`)
  * `private LocalDateTime createdAt;` (`name = "created_at"`)
* **Phương thức:**
  * Getter/Setter/Builder (Lombok `@Getter`, `@Setter`, `@NoArgsConstructor`, `@AllArgsConstructor`, `@Builder`).
  * `@PrePersist protected void onCreate()` — gán `createdAt = LocalDateTime.now()`.

#### 2. `entity/Venue.java` (`@Entity`, `@Table(name = "venues")`)
* **Thuộc tính:**
  * `private Long id;` (`@Id`, `@GeneratedValue`)
  * `private User owner;` (`@ManyToOne(fetch = FetchType.LAZY)`, `@JoinColumn(name = "owner_id", nullable = false)`)
  * `private String name;` (`nullable = false`)
  * `private String address;`
  * `private LocalTime openTime;` (`name = "open_time"`, `nullable = false`)
  * `private LocalTime closeTime;` (`name = "close_time"`, `nullable = false`)
  * `private List<Resource> resources;` (`@OneToMany(mappedBy = "venue")`)
* **Phương thức:**
  * Getter/Setter/Builder (Lombok).
  * `public boolean isWithinOperatingHours(LocalTime start, LocalTime end)` — kiểm tra `start >= openTime && end <= closeTime && start.isBefore(end)`.

#### 3. `entity/Resource.java` (`@Entity`, `@Table(name = "resources")`)
* **Enum lồng bên trong:** `public enum ResourceStatus { AVAILABLE, MAINTENANCE }`
* **Thuộc tính:**
  * `private Long id;` (`@Id`, `@GeneratedValue`)
  * `private Venue venue;` (`@ManyToOne(fetch = FetchType.LAZY)`, `@JoinColumn(name = "venue_id", nullable = false)`)
  * `private String name;` (`nullable = false`)
  * `private BigDecimal pricePerHour;` (`name = "price_per_hour"`, `nullable = false`)
  * `private ResourceStatus status;` (`@Enumerated(EnumType.STRING)`, `nullable = false`)
* **Phương thức:**
  * Getter/Setter/Builder (Lombok).
  * `public boolean isAvailable()` — trả về `this.status == ResourceStatus.AVAILABLE`.

#### 4. `entity/Booking.java` (`@Entity`, `@Table(name = "bookings", indexes = @Index(columnList = "resource_id, start_time, end_time, status"))`)
* **Enum lồng bên trong:**
  * `public enum BookingStatus { PENDING, CONFIRMED, CANCELLED }`
  * `public enum PaymentStatus { UNPAID, PAID }`
* **Thuộc tính:**
  * `private Long id;` (`@Id`, `@GeneratedValue`)
  * `private String bookingCode;` (`name = "booking_code"`, `unique = true`, `nullable = false`)
  * `private User user;` (`@ManyToOne(fetch = FetchType.LAZY)`, `@JoinColumn(name = "user_id", nullable = false)`)
  * `private Resource resource;` (`@ManyToOne(fetch = FetchType.LAZY)`, `@JoinColumn(name = "resource_id", nullable = false)`)
  * `private LocalDateTime startTime;` (`name = "start_time"`, `nullable = false`)
  * `private LocalDateTime endTime;` (`name = "end_time"`, `nullable = false`)
  * `private BigDecimal totalPrice;` (`name = "total_price"`, `nullable = false`)
  * `private BookingStatus status;` (`@Enumerated(EnumType.STRING)`, `nullable = false`)
  * `private PaymentStatus paymentStatus;` (`@Enumerated(EnumType.STRING)`, `name = "payment_status"`, `nullable = false`)
  * `private LocalDateTime createdAt;` (`name = "created_at"`)
* **Phương thức:**
  * Getter/Setter/Builder (Lombok).
  * `@PrePersist protected void onCreate()` — gán `createdAt = LocalDateTime.now()`.
  * `public long getDurationInMinutes()` — trả về `Duration.between(startTime, endTime).toMinutes()`.

---

### Ngày 3: Tầng Repository (`repository/`) — 4 Interface

#### 1. `repository/UserRepository.java` (`extends JpaRepository<User, Long>`)
* `Optional<User> findByEmail(String email)`
* `boolean existsByEmail(String email)`

#### 2. `repository/VenueRepository.java` (`extends JpaRepository<Venue, Long>`)
* `List<Venue> findByOwnerId(Long ownerId)`

#### 3. `repository/ResourceRepository.java` (`extends JpaRepository<Resource, Long>`)
* `@Lock(LockModeType.PESSIMISTIC_WRITE) Optional<Resource> findByIdWithLock(Long id)` *(kèm `@Query` JPQL)*
* `List<Resource> findByVenueId(Long venueId)`

#### 4. `repository/BookingRepository.java` (`extends JpaRepository<Booking, Long>`)
* `boolean existsOverlappingBooking(Long resourceId, LocalDateTime start, LocalDateTime end, List<BookingStatus> statuses)` *(kèm `@Query` JPQL kiểm tra giao nhau `b.startTime < :end AND b.endTime > :start`)*
* `List<Booking> findByResourceIdAndStartTimeBetweenAndStatusIn(Long resourceId, LocalDateTime startOfDay, LocalDateTime endOfDay, List<BookingStatus> statuses)`
* `List<Booking> findByStatusAndCreatedAtBefore(BookingStatus status, LocalDateTime cutoffTime)`
* `List<Booking> findByUserIdOrderByCreatedAtDesc(Long userId)`

---

### Ngày 4: Exception, Security & Auth (`exception/`, `config/`, `dto/`, `service/`, `controller/`)

#### 1. `exception/GlobalExceptionHandler.java` (`@RestControllerAdvice`)
* **Inner Record:** `public record ApiResponse<T>(boolean success, int code, String message, T data, LocalDateTime timestamp)`
  * `public static <T> ApiResponse<T> ok(T data, String message)`
  * `public static <T> ApiResponse<T> error(int code, String message)`
* **Phương thức xử lý ngoại lệ:**
  * `public ResponseEntity<ApiResponse<Void>> handleIllegalArgument(IllegalArgumentException ex)`
  * `public ResponseEntity<ApiResponse<Void>> handleIllegalState(IllegalStateException ex)`
  * `public ResponseEntity<ApiResponse<Map<String, String>>> handleValidation(MethodArgumentNotValidException ex)`
  * `public ResponseEntity<ApiResponse<Void>> handleAccessDenied(AccessDeniedException ex)`
  * `public ResponseEntity<ApiResponse<Void>> handleGeneral(Exception ex)`

#### 2. `config/SecurityConfig.java` (`@Configuration`, `@EnableWebSecurity`, `@EnableMethodSecurity`)
* **Thuộc tính:** `private final UserRepository userRepository;`
* **Phương thức:**
  * `@Bean public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception`
  * `@Bean public UserDetailsService userDetailsService()`
  * `@Bean public PasswordEncoder passwordEncoder()`
  * `@Bean public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception`

#### 3. `dto/AuthDto.java`
* **Inner Records:**
  * `public record RegisterRequest(@NotBlank @Email String email, @NotBlank @Size(min = 6) String password, @NotBlank String fullName, User.Role role)`
  * `public record LoginRequest(@NotBlank @Email String email, @NotBlank String password)`
  * `public record UserResponse(Long id, String email, String fullName, User.Role role)`

#### 4. `service/AuthService.java` (`@Service`)
* **Thuộc tính:**
  * `private final UserRepository userRepository;`
  * `private final PasswordEncoder passwordEncoder;`
* **Phương thức:**
  * `@Transactional public UserResponse register(RegisterRequest request)`

#### 5. `controller/AuthController.java` (`@RestController`, `@RequestMapping("/api/v1/auth")`)
* **Thuộc tính:** `private final AuthService authService;`
* **Phương thức:**
  * `@PostMapping("/register") public ResponseEntity<ApiResponse<UserResponse>> register(@Valid @RequestBody RegisterRequest request)`

---

### Ngày 5: Quản lý Cơ sở & Sân/Phòng (`dto/`, `service/`, `controller/`)

#### 1. `dto/VenueDto.java`
* **Inner Records:**
  * `public record VenueRequest(@NotBlank String name, String address, @NotNull LocalTime openTime, @NotNull LocalTime closeTime)`
  * `public record VenueResponse(Long id, String name, String address, LocalTime openTime, LocalTime closeTime, String ownerName)`
  * `public record ResourceRequest(@NotBlank String name, @NotNull @Positive BigDecimal pricePerHour)`
  * `public record ResourceResponse(Long id, Long venueId, String name, BigDecimal pricePerHour, Resource.ResourceStatus status)`

#### 2. `service/VenueService.java` (`@Service`)
* **Thuộc tính:**
  * `private final VenueRepository venueRepository;`
  * `private final ResourceRepository resourceRepository;`
  * `private final UserRepository userRepository;`
* **Phương thức:**
  * `public List<VenueResponse> getAllVenues()`
  * `public List<ResourceResponse> getVenueResources(Long venueId)`
  * `@Transactional public VenueResponse createVenue(VenueRequest request, String ownerEmail)`
  * `@Transactional public ResourceResponse addResource(Long venueId, ResourceRequest request, String ownerEmail)`
  * `@Transactional public ResourceResponse updateResourceStatus(Long resourceId, Resource.ResourceStatus status, String ownerEmail)`

#### 3. `controller/VenueController.java` (`@RestController`, `@RequestMapping("/api/v1")`)
* **Thuộc tính:** `private final VenueService venueService;`
* **Phương thức:**
  * `@GetMapping("/venues") public ResponseEntity<ApiResponse<List<VenueResponse>>> getAllVenues()`
  * `@GetMapping("/venues/{venueId}/resources") public ResponseEntity<ApiResponse<List<ResourceResponse>>> getVenueResources(@PathVariable Long venueId)`
  * `@PostMapping("/venues") public ResponseEntity<ApiResponse<VenueResponse>> createVenue(@Valid @RequestBody VenueRequest request, Principal principal)`
  * `@PostMapping("/venues/{venueId}/resources") public ResponseEntity<ApiResponse<ResourceResponse>> addResource(@PathVariable Long venueId, @Valid @RequestBody ResourceRequest request, Principal principal)`
  * `@PatchMapping("/resources/{resourceId}/status") public ResponseEntity<ApiResponse<ResourceResponse>> updateResourceStatus(@PathVariable Long resourceId, @RequestParam Resource.ResourceStatus status, Principal principal)`

---

### Ngày 6 – 7: Điều hướng JSP cơ bản & Kiểm thử cuối Tuần 1

#### `controller/PageController.java` (`@Controller`)
* **Thuộc tính:**
  * `private final VenueService venueService;`
  * `private final ResourceRepository resourceRepository;`
* **Phương thức:**
  * `@GetMapping("/login") public String showLoginPage()` → trả về `"login"`
  * `@GetMapping({"/", "/venues"}) public String showVenuesPage(Model model)` → trả về `"venues"`
  * `@GetMapping("/bookings/{resourceId}") public String showBookingPage(@PathVariable Long resourceId, Model model)` → trả về `"booking"` *(hoàn thiện giao diện ở Ngày 12)*
* **Files JSP:** `src/main/webapp/WEB-INF/views/login.jsp`, `src/main/webapp/WEB-INF/views/venues.jsp`
* **Kiểm thử Ngày 7:** Khởi động MySQL & Mailpit Docker, chạy app kiểm tra tự sinh 4 bảng, đăng ký/đăng nhập Session và tạo/xem cơ sở, sân trên giao diện JSP.

---

## Tuần 2: Đặt lịch, Đa luồng, Thời gian thực & Hoàn thiện (Ngày 8 – 14)

### Ngày 8 – 9: Nghiệp vụ Đặt lịch, Khóa bi quan & Hủy/Thanh toán giả lập

#### 1. `dto/BookingDto.java`
* **Inner Records:**
  * `public record CreateBookingRequest(@NotNull Long resourceId, @NotNull @Future LocalDateTime startTime, @NotNull @Future LocalDateTime endTime)`
  * `public record BookingResponse(Long id, String bookingCode, Long resourceId, String resourceName, LocalDateTime startTime, LocalDateTime endTime, BigDecimal totalPrice, Booking.BookingStatus status, Booking.PaymentStatus paymentStatus, LocalDateTime createdAt)`
  * `public record SlotUpdateEvent(Long resourceId, LocalDateTime startTime, LocalDateTime endTime, String eventType)` *(`"BOOKED"` hoặc `"RELEASED"`)*

#### 2. `service/BookingService.java` (`@Service`)
* **Thuộc tính:**
  * `private final BookingRepository bookingRepository;`
  * `private final ResourceRepository resourceRepository;`
  * `private final UserRepository userRepository;`
  * `private final EmailService emailService;`
  * `private final SimpMessagingTemplate messagingTemplate;`
  * `@Value("${app.booking.pending-expiration-minutes:10}") private long pendingExpirationMinutes;`
  * `@Value("${app.booking.cancel-deadline-hours:2}") private long cancelDeadlineHours;`
* **Phương thức:**
  * `public List<BookingResponse> getBookedSlotsByDate(Long resourceId, LocalDate date)`
  * `@Transactional public BookingResponse createBooking(CreateBookingRequest request, String userEmail)` *(gọi `findByIdWithLock`, kiểm tra giờ mở cửa, kiểm tra trùng giờ, tính `totalPrice`, lưu `PENDING`, gửi email `@Async`, bắn WebSocket `BOOKED`)*
  * `@Transactional public BookingResponse cancelBooking(Long bookingId, String userEmail)` *(kiểm tra quyền & hạn hủy, đổi `CANCELLED`, gửi email `@Async`, bắn WebSocket `RELEASED`)*
  * `public List<BookingResponse> getMyBookings(String userEmail)`
  * `@Transactional public BookingResponse confirmPaymentMock(Long bookingId, String userEmail)` *(đổi `paymentStatus = PAID`, `status = CONFIRMED`, gửi email `@Async`)*
  * `@Scheduled(fixedRateString = "${app.booking.expiration-check-rate-ms:60000}") @Transactional public void cancelExpiredBookings()` *(hoàn thiện ở Ngày 11)*
  * `private BookingResponse toResponse(Booking booking)`

#### 3. `controller/BookingController.java` (`@RestController`, `@RequestMapping("/api/v1")`)
* **Thuộc tính:** `private final BookingService bookingService;`
* **Phương thức:**
  * `@GetMapping("/resources/{resourceId}/availability") public ResponseEntity<ApiResponse<List<BookingResponse>>> getAvailability(@PathVariable Long resourceId, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date)`
  * `@PostMapping("/bookings") public ResponseEntity<ApiResponse<BookingResponse>> createBooking(@Valid @RequestBody CreateBookingRequest request, Principal principal)`
  * `@PatchMapping("/bookings/{id}/cancel") public ResponseEntity<ApiResponse<BookingResponse>> cancelBooking(@PathVariable Long id, Principal principal)`
  * `@GetMapping("/bookings/my-bookings") public ResponseEntity<ApiResponse<List<BookingResponse>>> getMyBookings(Principal principal)`
  * `@PostMapping("/bookings/{id}/pay-mock") public ResponseEntity<ApiResponse<BookingResponse>> confirmPaymentMock(@PathVariable Long id, Principal principal)`

---

### Ngày 10: Đa luồng (`@Async` ThreadPool) & WebSocket STOMP

#### 1. `config/WebSocketConfig.java` (`@Configuration`, `@EnableWebSocketMessageBroker`)
* **Thuộc tính:** *(không có)*
* **Phương thức:**
  * `public void configureMessageBroker(MessageBrokerRegistry registry)` — bật simple broker `/topic`, app prefix `/app`.
  * `public void registerStompEndpoints(StompEndpointRegistry registry)` — đăng ký endpoint `/ws` kèm `.withSockJS()`.
  * `@Bean(name = "taskExecutor") public Executor taskExecutor()` — cấu hình `ThreadPoolTaskExecutor` (`corePoolSize=4`, `maxPoolSize=8`, `queueCapacity=50`, `threadNamePrefix="BookingAsync-"`).

#### 2. `service/EmailService.java` (`@Service`)
* **Thuộc tính:**
  * `private final JavaMailSender mailSender;`
  * `@Value("${app.mail.from:no-reply@booking-system.local}") private String fromEmail;`
* **Phương thức:**
  * `@Async("taskExecutor") public void sendBookingEmail(String toEmail, String subject, String content)`

---

### Ngày 11: Tác vụ nền tự động hủy đơn quá hạn (`@Scheduled`)
* Hoàn thiện `cancelExpiredBookings()` trong `BookingService`: truy vấn các đơn `PENDING` tạo trước `LocalDateTime.now().minusMinutes(pendingExpirationMinutes)`, đổi `status = CANCELLED`, gọi `emailService.sendBookingEmail(...)` và bắn `SlotUpdateEvent` (`"RELEASED"`) tới `/topic/resources/{resourceId}/slots`.

---

### Ngày 12: Giao diện đặt lịch thời gian thực (`booking.jsp` + `booking.js`)
* **`webapp/WEB-INF/views/booking.jsp`:** Lưới khung giờ theo ngày (Xanh = Trống, Đỏ = Đã đặt/Đang giữ), form chọn giờ và bảng lịch sử đặt lịch kèm nút **Thanh toán giả lập** & **Hủy**.
* **`webapp/static/booking.js`:**
  * `loadAvailability(resourceId, date)`
  * `connectWebSocket(resourceId)` — subscribe `/topic/resources/{resourceId}/slots`
  * `handleSlotUpdate(event)` — đổi màu ô giờ trực tiếp trên DOM
  * `submitBooking(resourceId, startTime, endTime)`
  * `cancelBooking(bookingId)`
  * `payMockBooking(bookingId)`

---

### Ngày 13 – 14: Kiểm thử & Đóng gói (`BookingServiceTest.java`, `README.md`)

#### `test/java/com/example/booking/BookingServiceTest.java` (JUnit 5 + Mockito)
* **Thuộc tính (Mock/InjectMocks):** `BookingRepository`, `ResourceRepository`, `UserRepository`, `EmailService`, `SimpMessagingTemplate`, `BookingService`.
* **Phương thức kiểm thử:**
  * `void createBooking_Success()`
  * `void createBooking_ThrowsIllegalState_WhenOverlap()`
  * `void createBooking_ThrowsIllegalState_WhenResourceMaintenance()`
  * `void cancelBooking_Success_SendsReleasedEvent()`
* **Kiểm thử thủ công Ngày 13:** Mở 2 tab `booking.jsp` đặt cùng 1 ô giờ để kiểm chứng Pessimistic Lock chặn đặt trùng, tab kia đổi màu tức thì và email xuất hiện trong Mailpit.
* **Đóng gói Ngày 14:** Chạy `mvn clean package`, hoàn thiện `README.md` kèm sơ đồ 4 bảng, hướng dẫn chạy `docker compose up -d` và ảnh chụp màn hình demo.