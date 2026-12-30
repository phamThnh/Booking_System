package com.mt.bookingsystem.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");
    private static final Locale VI_LOCALE = Locale.forLanguageTag("vi-VN");

    private final JavaMailSender mailSender;

    @Value("${app.mail.from:no-reply@booking-system.local}")
    private String fromAddress;

    @Value("${app.booking.pending-expiration-minutes:10}")
    private int pendingExpirationMinutes;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @Async("emailTaskExecutor")
    public void sendBookingPendingEmail(String toEmail,
                                        String fullName,
                                        String bookingCode,
                                        String venueName,
                                        String resourceName,
                                        LocalDateTime startTime,
                                        LocalDateTime endTime,
                                        BigDecimal totalPrice) {
        String subject = "[Booking System] Xác nhận giữ chỗ #" + bookingCode;
        String safeName = HtmlUtils.htmlEscape(fullName != null ? fullName : "Quý khách");
        String safeCode = HtmlUtils.htmlEscape(bookingCode);
        String safeVenue = HtmlUtils.htmlEscape(venueName);
        String safeResource = HtmlUtils.htmlEscape(resourceName);
        String dateText = startTime.format(DATE_FORMATTER);
        String timeRange = startTime.format(TIME_FORMATTER) + " - " + endTime.format(TIME_FORMATTER);
        String priceText = formatVnd(totalPrice);

        String htmlBody = """
                <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto; color: #1f2937; line-height: 1.5;">
                    <h2 style="color: #2563eb;">Đơn đặt lịch đang chờ thanh toán</h2>
                    <p>Xin chào <strong>%s</strong>,</p>
                    <p>Hệ thống đã tạm giữ khung giờ cho đơn đặt lịch của bạn với thông tin sau:</p>
                    <table style="border-collapse: collapse; margin: 16px 0;">
                        <tr>
                            <td style="padding: 6px 12px 6px 0; color: #6b7280;">Mã đơn:</td>
                            <td style="padding: 6px 0;"><strong>%s</strong></td>
                        </tr>
                        <tr>
                            <td style="padding: 6px 12px 6px 0; color: #6b7280;">Cơ sở:</td>
                            <td style="padding: 6px 0;">%s</td>
                        </tr>
                        <tr>
                            <td style="padding: 6px 12px 6px 0; color: #6b7280;">Sân / Phòng:</td>
                            <td style="padding: 6px 0;">%s</td>
                        </tr>
                        <tr>
                            <td style="padding: 6px 12px 6px 0; color: #6b7280;">Ngày:</td>
                            <td style="padding: 6px 0;">%s</td>
                        </tr>
                        <tr>
                            <td style="padding: 6px 12px 6px 0; color: #6b7280;">Khung giờ:</td>
                            <td style="padding: 6px 0;">%s</td>
                        </tr>
                        <tr>
                            <td style="padding: 6px 12px 6px 0; color: #6b7280;">Tổng tiền:</td>
                            <td style="padding: 6px 0;"><strong>%s</strong></td>
                        </tr>
                    </table>
                    <p style="color: #b45309;">
                        Vui lòng hoàn tất thanh toán trong vòng <strong>%d phút</strong>, nếu không đơn sẽ tự động bị hủy để nhả lịch.
                    </p>
                </div>
                """.formatted(safeName, safeCode, safeVenue, safeResource, dateText, timeRange, priceText, pendingExpirationMinutes);

        sendHtmlEmail(toEmail, subject, htmlBody, bookingCode);
    }

    private void sendHtmlEmail(String toEmail, String subject, String htmlBody, String bookingCode) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
            helper.setFrom(fromAddress);
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);

            mailSender.send(message);
            log.info("Đã gửi email đơn {} tới {} trên luồng {}", bookingCode, toEmail, Thread.currentThread().getName());
        } catch (MessagingException | MailException ex) {
            log.error("Gửi email thất bại cho đơn {} tới {}: {}", bookingCode, toEmail, ex.getMessage(), ex);
        }
    }

    private String formatVnd(BigDecimal amount) {
        if (amount == null) {
            return "0 ₫";
        }
        NumberFormat formatter = NumberFormat.getCurrencyInstance(VI_LOCALE);
        formatter.setMaximumFractionDigits(0);
        return formatter.format(amount);
    }
    @Async("emailTaskExecutor")
    public void sendBookingCancelledEmail(String toEmail,
                                          String fullName,
                                          String bookingCode,
                                          String venueName,
                                          String resourceName,
                                          LocalDateTime startTime,
                                          LocalDateTime endTime) {
        String subject = "[Booking System] Thông báo hủy đơn #" + bookingCode;
        String safeName = HtmlUtils.htmlEscape(fullName != null ? fullName : "Quý khách");
        String safeCode = HtmlUtils.htmlEscape(bookingCode);
        String safeVenue = HtmlUtils.htmlEscape(venueName);
        String safeResource = HtmlUtils.htmlEscape(resourceName);
        String dateText = startTime.format(DATE_FORMATTER);
        String timeRange = startTime.format(TIME_FORMATTER) + " - " + endTime.format(TIME_FORMATTER);

        String htmlBody = """
            <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto; color: #1f2937; line-height: 1.5;">
                <h2 style="color: #dc2626;">Đơn đặt lịch đã được hủy</h2>
                <p>Xin chào <strong>%s</strong>,</p>
                <p>Đơn đặt lịch sau của bạn đã bị hủy và khung giờ đã được giải phóng:</p>
                <table style="border-collapse: collapse; margin: 16px 0;">
                    <tr>
                        <td style="padding: 6px 12px 6px 0; color: #6b7280;">Mã đơn:</td>
                        <td style="padding: 6px 0;"><strong>%s</strong></td>
                    </tr>
                    <tr>
                        <td style="padding: 6px 12px 6px 0; color: #6b7280;">Cơ sở:</td>
                        <td style="padding: 6px 0;">%s</td>
                    </tr>
                    <tr>
                        <td style="padding: 6px 12px 6px 0; color: #6b7280;">Sân / Phòng:</td>
                        <td style="padding: 6px 0;">%s</td>
                    </tr>
                    <tr>
                        <td style="padding: 6px 12px 6px 0; color: #6b7280;">Ngày:</td>
                        <td style="padding: 6px 0;">%s</td>
                    </tr>
                    <tr>
                        <td style="padding: 6px 12px 6px 0; color: #6b7280;">Khung giờ:</td>
                        <td style="padding: 6px 0;">%s</td>
                    </tr>
                </table>
                <p>Nếu có nhầm lẫn, bạn có thể đặt lại khung giờ khác trên hệ thống.</p>
            </div>
            """.formatted(safeName, safeCode, safeVenue, safeResource, dateText, timeRange);

        sendHtmlEmail(toEmail, subject, htmlBody, bookingCode);
    }
    @Async("emailTaskExecutor")
    public void sendBookingConfirmedEmail(String toEmail,
                                          String fullName,
                                          String bookingCode,
                                          String venueName,
                                          String resourceName,
                                          LocalDateTime startTime,
                                          LocalDateTime endTime,
                                          BigDecimal totalPrice) {
        String subject = "[Booking System] Thanh toán thành công đơn #" + bookingCode;
        String safeName = HtmlUtils.htmlEscape(fullName != null ? fullName : "Quý khách");
        String safeCode = HtmlUtils.htmlEscape(bookingCode);
        String safeVenue = HtmlUtils.htmlEscape(venueName);
        String safeResource = HtmlUtils.htmlEscape(resourceName);
        String dateText = startTime.format(DATE_FORMATTER);
        String timeRange = startTime.format(TIME_FORMATTER) + " - " + endTime.format(TIME_FORMATTER);
        String priceText = formatVnd(totalPrice);

        String htmlBody = """
            <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto; color: #1f2937; line-height: 1.5;">
                <h2 style="color: #16a34a;">Xác nhận đặt lịch &amp; thanh toán thành công</h2>
                <p>Xin chào <strong>%s</strong>,</p>
                <p>Hệ thống đã ghi nhận thanh toán và chính thức xác nhận đơn đặt lịch của bạn:</p>
                <table style="border-collapse: collapse; margin: 16px 0;">
                    <tr>
                        <td style="padding: 6px 12px 6px 0; color: #6b7280;">Mã đơn:</td>
                        <td style="padding: 6px 0;"><strong>%s</strong></td>
                    </tr>
                    <tr>
                        <td style="padding: 6px 12px 6px 0; color: #6b7280;">Cơ sở:</td>
                        <td style="padding: 6px 0;">%s</td>
                    </tr>
                    <tr>
                        <td style="padding: 6px 12px 6px 0; color: #6b7280;">Sân / Phòng:</td>
                        <td style="padding: 6px 0;">%s</td>
                    </tr>
                    <tr>
                        <td style="padding: 6px 12px 6px 0; color: #6b7280;">Ngày:</td>
                        <td style="padding: 6px 0;">%s</td>
                    </tr>
                    <tr>
                        <td style="padding: 6px 12px 6px 0; color: #6b7280;">Khung giờ:</td>
                        <td style="padding: 6px 0;">%s</td>
                    </tr>
                    <tr>
                        <td style="padding: 6px 12px 6px 0; color: #6b7280;">Số tiền đã thanh toán:</td>
                        <td style="padding: 6px 0;"><strong>%s</strong></td>
                    </tr>
                </table>
                <p>Cảm ơn bạn đã sử dụng dịch vụ. Vui lòng có mặt đúng giờ và xuất trình mã đơn khi nhận sân/phòng.</p>
            </div>
            """.formatted(safeName, safeCode, safeVenue, safeResource, dateText, timeRange, priceText);

        sendHtmlEmail(toEmail, subject, htmlBody, bookingCode);
    }
    @Async("emailTaskExecutor")
    public void sendBookingEmail(String toEmail, String subject, String htmlBody) {
        sendHtmlEmail(toEmail, subject, htmlBody, subject);
    }
}