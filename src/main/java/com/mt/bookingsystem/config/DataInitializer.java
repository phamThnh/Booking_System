package com.mt.bookingsystem.config;

import com.mt.bookingsystem.entity.User;
import com.mt.bookingsystem.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;

@Configuration
public class DataInitializer {
    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    @Value("${app.admin.email:admin@booking_system.local}")
    private String adminEmail;

    @Value("${app.admin.password:admin123!}")
    private String adminPassword;

    @Value("${app.admin.fullname:Admin System siêu cấp Vip Pro}")
    private String adminFullName;

    @Bean
    CommandLineRunner seeAdmin(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            // nếu admin đã tồn tại thì không tạo
            String email = adminEmail.trim().toLowerCase();
            if(userRepository.existsByEmail(email)) {
                log.info("Admin đã tồn tại, không tạo thêm");
                return;
            }
            User admin = new User();
            admin.setEmail(email);
            admin.setPasswordHash(passwordEncoder.encode(adminPassword.trim()));
            admin.setRole(User.Role.ADMIN);
            admin.setFullName(adminFullName);
            admin.setCreateAt(LocalDateTime.now());

            userRepository.save(admin);
            log.info("Khởi tạo admin thành công");
        };
    }
}
