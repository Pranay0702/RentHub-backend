package com.rentHub.shared.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String fromEmail;

    public void sendPasswordResetEmail(String toEmail, String resetToken, String frontendUrl) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(toEmail);
            message.setSubject("RentHub - Password Reset Request");
            message.setText(
                    "Hello,\n\n" +
                    "Click the link below to reset your password. This link expires in 1 hour:\n\n" +
                    frontendUrl + "/reset-password?token=" + resetToken + "\n\n" +
                    "If you did not request this, ignore this email.\n\n" +
                    "— RentHub Team"
            );
            mailSender.send(message);
        } catch (Exception e) {
            log.warn("Failed to send password reset email to {}: {}", toEmail, e.getMessage());
        }
    }

    public void sendBookingConfirmation(String to, String studentName, String propertyTitle) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(to);
            message.setSubject("Booking Approved — " + propertyTitle);
            message.setText("Dear " + studentName + ",\n\nYour lease request for \"" + propertyTitle + "\" has been approved!\n\nPlease log in to RentHub to view your booking details.\n\nWelcome home!\nThe RentHub Team");
            mailSender.send(message);
        } catch (Exception e) {
            log.warn("Failed to send booking confirmation email to {}: {}", to, e.getMessage());
        }
    }
}