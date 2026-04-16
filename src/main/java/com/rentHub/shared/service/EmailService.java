package com.rentHub.shared.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String fromEmail;

    public void sendPasswordResetEmail(String toEmail, String resetToken, String frontendUrl) {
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
    }

    public void sendBookingConfirmation(String to, String studentName, String propertyTitle) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(to);
        message.setSubject("Booking Approved — " + propertyTitle);
        message.setText("Dear " + studentName + ",\n\nYour lease request for \"" + propertyTitle + "\" has been approved!\n\nPlease log in to RentHub to view your booking details.\n\nWelcome home!\nThe RentHub Team");
        mailSender.send(message);
    }
}