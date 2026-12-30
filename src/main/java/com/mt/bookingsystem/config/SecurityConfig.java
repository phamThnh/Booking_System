package com.mt.bookingsystem.config;

import com.mt.bookingsystem.entity.User;
import com.mt.bookingsystem.repository.UserRepository;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final UserRepository userRepository;

    public SecurityConfig(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // Tắt CSRF để JS fetch() và Postman gọi POST/PATCH/DELETE thuận tiện khi học/demo.
            // Khi triển khai thực tế, nên bật lại bằng CookieCsrfTokenRepository.withHttpOnlyFalse().
            .csrf(csrf -> csrf.disable())

            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
            )

            .authorizeHttpRequests(auth -> auth
                // Bắt buộc với Spring Security 6 + JSP: cho phép forward nội bộ tới /WEB-INF/views/*.jsp
                .dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.ERROR).permitAll()

                // Tài nguyên tĩnh và trang JSP công khai
                .requestMatchers("/static/**", "/css/**", "/js/**", "/images/**", "/favicon.ico").permitAll()
                .requestMatchers("/", "/login", "/venues").permitAll()

                // API xác thực và kết nối WebSocket (STOMP + SockJS)
                .requestMatchers("/api/v1/auth/**", "/ws/**").permitAll()

                // Quy tắc cụ thể phải đặt TRƯỚC quy tắc GET /api/v1/venues/**
                .requestMatchers(HttpMethod.GET, "/api/v1/venues/*/bookings").hasAnyRole("OWNER", "ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/v1/venues", "/api/v1/venues/*/resources").hasAnyRole("OWNER", "ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/v1/resources/*/status").hasAnyRole("OWNER", "ADMIN")

                // API xem cơ sở và kiểm tra khung giờ trống (công khai)
                .requestMatchers(HttpMethod.GET, "/api/v1/venues/**", "/api/v1/resources/*/availability").permitAll()

                // Trang đặt lịch & API đặt lịch yêu cầu đăng nhập
                .requestMatchers("/bookings/**", "/api/v1/bookings/**").authenticated()

                .anyRequest().authenticated()
            )

            // Xử lý đăng nhập từ form trong login.jsp (đăng nhập bằng email)
            .formLogin(form -> form
                .loginPage("/login")
                .loginProcessingUrl("/login")
                .usernameParameter("email")
                .passwordParameter("password")
                .defaultSuccessUrl("/venues", false)
                .failureUrl("/login?error=true")
                .permitAll()
            )

            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout=true")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
                .permitAll()
            )

            // Trả JSON 401/403 cho /api/** và chuyển hướng trang JSP cho các URL giao diện
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, authException) -> {
                    String apiPrefix = request.getContextPath() + "/api/";
                    if (request.getRequestURI().startsWith(apiPrefix)) {
                        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                        response.setContentType("application/json;charset=UTF-8");
                        response.getWriter().write(
                            "{\"success\":false,\"code\":401,\"errorCode\":\"UNAUTHORIZED\",\"message\":\"Vui lòng đăng nhập để tiếp tục.\"}"
                        );
                    } else {
                        response.sendRedirect(request.getContextPath() + "/login");
                    }
                })
                .accessDeniedHandler((request, response, accessDeniedException) -> {
                    String apiPrefix = request.getContextPath() + "/api/";
                    if (request.getRequestURI().startsWith(apiPrefix)) {
                        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                        response.setContentType("application/json;charset=UTF-8");
                        response.getWriter().write(
                            "{\"success\":false,\"code\":403,\"errorCode\":\"ACCESS_DENIED\",\"message\":\"Bạn không có quyền thực hiện thao tác này.\"}"
                        );
                    } else {
                        response.sendRedirect(request.getContextPath() + "/venues?forbidden=true");
                    }
                })
            );

        return http.build();
    }

    @Bean
    public UserDetailsService userDetailsService() {
        return email -> {
            String normalizedEmail = email == null ? "" : email.trim().toLowerCase();
            User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new UsernameNotFoundException("Không tìm thấy tài khoản với email: " + email));

            return org.springframework.security.core.userdetails.User
                .withUsername(user.getEmail())
                .password(user.getPasswordHash())
                .roles(user.getRole().name()) // Tự thêm tiền tố ROLE_ (vd: OWNER -> ROLE_OWNER)
                .build();
        };
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}
