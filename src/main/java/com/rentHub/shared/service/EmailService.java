package com.rentHub.shared.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/** E-mail is sent in the background: an unreachable SMTP server must not slow down or fail a request. */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String fromEmail;

    @Value("${app.mail.log-reset-links:false}")
    private boolean logResetLinks;

    @Async
    public void sendPasswordResetEmail(String toEmail, String resetToken, String frontendUrl) {
        String link = frontendUrl + "/reset-password?token=" + resetToken;
        if (!isMailConfigured()) {
            if (logResetLinks) {
                log.info("Mail is not configured. Password reset link for local testing: {}", link);
            } else {
                log.warn("A password reset was requested, but mail is not configured");
            }
            return;
        }
        send(toEmail, "RentHub - Password Reset Request",
                "Hello,\n\nClick the link below to reset your password. This link expires in 1 hour:\n\n" + link
                        + "\n\nIf you did not request this, ignore this email.\n\n— RentHub Team");
    }

    @Async
    public void sendBookingConfirmation(String to, String studentName, String propertyTitle) {
        if (!isMailConfigured()) {
            return;
        }
        send(to, "Booking Approved — " + propertyTitle,
                "Dear " + studentName + ",\n\nYour lease request for \"" + propertyTitle
                        + "\" has been approved!\n\nPlease log in to RentHub to view your booking details."
                        + "\n\nWelcome home!\nThe RentHub Team");
    }

    private void send(String to, String subject, String text) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(text);
            mailSender.send(message);
        } catch (Exception e) {
            log.warn("Failed to send \"{}\" email: {}", subject, e.getMessage());
        }
    }

    private boolean isMailConfigured() {
        return fromEmail != null && !fromEmail.isBlank() && !fromEmail.startsWith("your_");
    }
}
