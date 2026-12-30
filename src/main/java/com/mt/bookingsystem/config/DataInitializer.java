package com.mt.bookingsystem.config;

import com.mt.bookingsystem.entity.Resource;
import com.mt.bookingsystem.entity.User;
import com.mt.bookingsystem.entity.Venue;
import com.mt.bookingsystem.repository.ResourceRepository;
import com.mt.bookingsystem.repository.UserRepository;
import com.mt.bookingsystem.repository.VenueRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Configuration
public class DataInitializer {
    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    @Value("${app.admin.email:admin@bookingsystem.local}")
    private String adminEmail;

    @Value("${app.admin.password:admin123!}")
    private String adminPassword;

    @Value("${app.admin.fullname:Admin System siêu cấp Vip Pro}")
    private String adminFullName;

    @Value("${app.seed.sample-data:true}")
    private boolean seedSampleData;

    @Bean
    CommandLineRunner seedAdmin(UserRepository userRepository,
                                VenueRepository venueRepository,
                                ResourceRepository resourceRepository,
                                PasswordEncoder passwordEncoder) {
        return args -> {
            // nếu admin đã tồn tại thì không tạo
            String email = adminEmail.trim().toLowerCase();
            User admin = userRepository.findByEmail(email).orElse(null);
            if (admin == null) {
                admin = new User();
                admin.setEmail(email);
                admin.setPasswordHash(passwordEncoder.encode(adminPassword.trim()));
                admin.setRole(User.Role.ADMIN);
                admin.setFullName(adminFullName);
                admin.setCreateAt(LocalDateTime.now());
                admin = userRepository.save(admin);
                log.info("Khởi tạo admin thành công: {}", email);
            } else {
                log.info("Admin đã tồn tại, không tạo thêm");
            }

            if (seedSampleData && venueRepository.count() == 0) {
                Venue venue1 = new Venue();
                venue1.setUser(admin);
                venue1.setName("Cụm sân Thể Thao Mỹ Đình");
                venue1.setAddress("Số 18 Lê Đức Thọ, Nam Từ Liêm, Hà Nội");
                venue1.setOpenTime(LocalTime.of(6, 0));
                venue1.setCloseTime(LocalTime.of(22, 0));
                venue1 = venueRepository.save(venue1);

                Resource r1 = new Resource();
                r1.setVenue(venue1);
                r1.setName("Sân bóng 5 người - Sân A1");
                r1.setPricePerHour(new BigDecimal("250000"));
                r1.setStatus(Resource.ResourceStatus.AVAILABLE);

                Resource r2 = new Resource();
                r2.setVenue(venue1);
                r2.setName("Sân bóng 7 người - Sân B1");
                r2.setPricePerHour(new BigDecimal("450000"));
                r2.setStatus(Resource.ResourceStatus.AVAILABLE);

                Venue venue2 = new Venue();
                venue2.setUser(admin);
                venue2.setName("CLB Cầu Lông & Pickleball Cầu Giấy");
                venue2.setAddress("Số 68 Trần Thái Tông, Cầu Giấy, Hà Nội");
                venue2.setOpenTime(LocalTime.of(5, 30));
                venue2.setCloseTime(LocalTime.of(23, 0));
                venue2 = venueRepository.save(venue2);

                Resource r3 = new Resource();
                r3.setVenue(venue2);
                r3.setName("Sân cầu lông Thảm VIP 1");
                r3.setPricePerHour(new BigDecimal("120000"));
                r3.setStatus(Resource.ResourceStatus.AVAILABLE);

                Resource r4 = new Resource();
                r4.setVenue(venue2);
                r4.setName("Sân Pickleball Số 2 (Đang bảo trì)");
                r4.setPricePerHour(new BigDecimal("180000"));
                r4.setStatus(Resource.ResourceStatus.MAINTENANCE);

                resourceRepository.saveAll(List.of(r1, r2, r3, r4));
                log.info("Đã khởi tạo dữ liệu mẫu gồm 2 cơ sở và 4 sân/phòng");
            }
        };
    }
}
