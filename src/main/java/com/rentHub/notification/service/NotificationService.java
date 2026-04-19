package com.rentHub.notification.service;

import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.notification.dto.NotificationResponse;
import com.rentHub.notification.entity.Notification;
import com.rentHub.notification.repository.NotificationRepository;
import com.rentHub.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    // Core save method
    public void notify(User user, String title, String message, String type, Long referenceId) {
        notificationRepository.save(Notification.builder()
                .user(user).title(title).message(message)
                .type(type).referenceId(referenceId).build());
    }

    // Booking event helpers — call from BookingService
    public void notifyBookingReceived(User landlord, String studentName, String propertyTitle, Long bookingId) {
        notify(landlord, "New Booking Request",
                studentName + " has requested to lease \"" + propertyTitle + "\"",
                "BOOKING_REQUEST", bookingId);
    }

    public void notifyBookingApproved(User student, String propertyTitle, Long bookingId) {
        notify(student, "Booking Approved!",
                "Your request for \"" + propertyTitle + "\" has been approved.",
                "BOOKING_APPROVED", bookingId);
    }

    public void notifyBookingRejected(User student, String propertyTitle, Long bookingId) {
        notify(student, "Booking Update",
                "Your request for \"" + propertyTitle + "\" was not approved this time.",
                "BOOKING_REJECTED", bookingId);
    }

    public void notifyBookingCancelled(User landlord, String studentName, String propertyTitle, Long bookingId) {
        notify(landlord, "Booking Cancelled",
                studentName + " cancelled their request for \"" + propertyTitle + "\"",
                "BOOKING_CANCELLED", bookingId);
    }

    public void notifyNewMessage(User landlord, String studentName, String propertyTitle) {
        notify(landlord, "New Message",
                studentName + " sent you a message about \"" + propertyTitle + "\"",
                "NEW_MESSAGE", null);
    }

    // Fetch
    public List<NotificationResponse> getMyNotifications(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    public long getUnreadCount(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return notificationRepository.countByUserIdAndReadFalse(user.getId());
    }

    @Transactional
    public void markRead(Long notifId, String email) {
        Notification n = notificationRepository.findById(notifId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        if (!n.getUser().getEmail().equals(email)) return;
        n.setRead(true);
        notificationRepository.save(n);
    }

    @Transactional
    public void markAllRead(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        notificationRepository.markAllReadForUser(user.getId());
    }

    private NotificationResponse toResponse(Notification n) {
        return NotificationResponse.builder()
                .id(n.getId()).title(n.getTitle()).message(n.getMessage())
                .type(n.getType()).referenceId(n.getReferenceId())
                .read(n.isRead()).createdAt(n.getCreatedAt()).build();
    }
}