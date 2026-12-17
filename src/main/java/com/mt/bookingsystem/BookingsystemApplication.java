package com.mt.bookingsystem;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.TimeZone;

@SpringBootApplication
@EnableAsync
@EnableScheduling
public class BookingSystemApplication {

	public static void main(String[] args) {
		// Đồng bộ múi giờ JVM với MySQL và Jackson để kiểm tra khung giờ chính xác
		TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
		SpringApplication.run(BookingSystemApplication.class, args);
	}
}
