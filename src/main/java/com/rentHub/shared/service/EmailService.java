package com.rentHub.shared.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/** E-mail is sent in the background: an unreachable SMTP server must not slow down or fail a request. */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    /** A listing in an e-mail. */
    public record Home(UUID id, String title, String city, BigDecimal rent) {}

    private final JavaMailSender mailSender;

    @Value("${app.frontend.url}")
    private String siteUrl;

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

    @Async
    public void sendNewMatches(String to, String studentName, String searchName, long count, List<Home> homes) {
        if (!isMailConfigured()) {
            return;
        }
        String list = homes.stream()
                .map(home -> home.title() + (home.city() == null ? "" : ", " + home.city())
                        + "\nRs. " + home.rent().stripTrailingZeros().toPlainString() + " a month"
                        + "\n" + siteUrl + "/properties/" + home.id())
                .collect(Collectors.joining("\n\n"));
        String more = count > homes.size() ? "\n\nand " + (count - homes.size()) + " more." : "";
        send(to, count == 1 ? "A new home matches your search" : count + " new homes match your search",
                "Dear " + studentName + ",\n\nThis just came up for your saved search \"" + searchName + "\":\n\n"
                        + list + more + "\n\nStop these e-mails or change your searches: " + siteUrl
                        + "/student/saved-searches\n\nThe RentHub Team");
    }

    @Async
    public void sendVisitUpdate(String to, String name, String title, String message, String page) {
        if (!isMailConfigured()) {
            return;
        }
        send(to, "RentHub - " + title,
                "Dear " + name + ",\n\n" + message + "\n\nSee your visits: " + siteUrl + page + "\n\nThe RentHub Team");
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
