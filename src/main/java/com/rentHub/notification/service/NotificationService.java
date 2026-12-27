package com.rentHub.notification.service;

import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.notification.dto.NotificationResponse;
import com.rentHub.notification.entity.Notification;
import com.rentHub.notification.entity.NotificationType;
import com.rentHub.notification.repository.NotificationRepository;
import com.rentHub.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public void notify(User user, String title, String message, NotificationType type, UUID referenceId) {
        notificationRepository.save(Notification.builder()
                .user(user)
                .title(title)
                .message(message)
                .type(type.name())
                .referenceId(referenceId)
                .build());
    }

    /** Notifications framed as official RentHub team messages (admin actions). */
    public void notifyFromRentHubTeam(User user, String title, String body, NotificationType type, UUID referenceId) {
        String message = body.startsWith("RentHub Team:")
                ? body
                : "RentHub Team: " + body;
        notify(user, title, message, type, referenceId);
    }

    public void notifyAccountStatusChanged(User user, boolean active) {
        notifyFromRentHubTeam(user,
                active ? "Account reactivated" : "Account suspended",
                active
                        ? "Your RentHub account has been reactivated. You can sign in and use the platform again."
                        : "Your RentHub account has been suspended by our moderation team. Contact support if you believe this is a mistake.",
                NotificationType.ACCOUNT_STATUS,
                user.getId());
    }

    public void notifyPropertyRejectedByAdmin(User landlord, String propertyTitle, String note, UUID propertyId) {
        String body = "Your listing \"" + propertyTitle + "\" was rejected during moderation and is hidden from students."
                + (note != null && !note.isBlank() ? " Reason: " + note : " Please review our listing guidelines and contact support to appeal.");
        notifyFromRentHubTeam(landlord, "Listing rejected", body, NotificationType.PROPERTY_REJECTED, propertyId);
    }

    public void notifyPropertyRestored(User landlord, String propertyTitle, UUID propertyId) {
        notifyFromRentHubTeam(landlord, "Listing restored",
                "Your listing \"" + propertyTitle + "\" is visible to students again.",
                NotificationType.PROPERTY_RESTORED, propertyId);
    }

    public void notifyUserVerified(User user) {
        notifyFromRentHubTeam(user, "Verification approved",
                "Your documents have been approved. Your profile now shows a verified badge.",
                NotificationType.VERIFICATION_APPROVED, user.getId());
    }

    public void notifyVerificationRejected(User user, String note) {
        notifyFromRentHubTeam(user, "Verification not approved",
                "Your verification was not approved."
                        + (note != null && !note.isBlank() ? " Reason: " + note.trim() + "." : "")
                        + " You can submit new documents from your profile.",
                NotificationType.VERIFICATION_REJECTED, user.getId());
    }

    public void notifyAdminsVerificationSubmitted(User user) {
        userRepository.findByRole(User.Role.ADMIN).forEach(admin ->
                notify(admin, "New " + user.getRole().name().toLowerCase() + " verification",
                        user.getFullName() + " submitted verification documents for review.",
                        NotificationType.VERIFICATION_REQUEST, user.getId()));
    }

    public void notifyReportResolved(User reporter, String propertyTitle, boolean upheld, UUID propertyId) {
        notifyFromRentHubTeam(reporter, "Report reviewed",
                upheld ? "Thank you. We removed \"" + propertyTitle + "\" after reviewing your report."
                        : "We reviewed your report on \"" + propertyTitle + "\" and found no breach of our guidelines.",
                NotificationType.REPORT_RESOLVED, propertyId);
    }

    public void notifyPaymentReceived(User landlord, String studentName, String propertyTitle,
                                      BigDecimal amount, String method, UUID paymentId) {
        notify(landlord, "Payment received",
                studentName + " paid Rs. " + amount.toPlainString() + " via " + method
                        + " for \"" + propertyTitle + "\".",
                NotificationType.PAYMENT_SUCCESS, paymentId);
    }

    public void notifyCashPaymentPending(User landlord, String studentName, String propertyTitle,
                                         BigDecimal amount, UUID paymentId) {
        notify(landlord, "Confirm cash payment",
                studentName + " says they will pay Rs. " + amount.toPlainString() + " in cash for \""
                        + propertyTitle + "\". Confirm it once you have received the money.",
                NotificationType.PAYMENT_PENDING, paymentId);
    }

    public void notifyRentDue(User student, String propertyTitle, BigDecimal amount,
                              int month, LocalDate dueDate, UUID bookingId) {
        notify(student, "Rent due",
                "Month " + month + " of your rent for \"" + propertyTitle + "\" (Rs. " + amount.toPlainString()
                        + ") is due on " + dueDate + ".",
                NotificationType.PAYMENT_DUE, bookingId);
    }

    public void notifyBookingReceived(User landlord, String studentName, String propertyTitle, UUID bookingId) {
        notify(landlord, "New Booking Request",
                studentName + " has requested to lease \"" + propertyTitle + "\"",
                NotificationType.BOOKING_REQUEST, bookingId);
    }

    public void notifyBookingApproved(User student, String propertyTitle, UUID bookingId) {
        notify(student, "Booking Approved!",
                "Your request for \"" + propertyTitle + "\" has been approved.",
                NotificationType.BOOKING_APPROVED, bookingId);
    }

    public void notifyBookingRejected(User student, String propertyTitle, UUID bookingId) {
        notify(student, "Booking Update",
                "Your request for \"" + propertyTitle + "\" was not approved this time.",
                NotificationType.BOOKING_REJECTED, bookingId);
    }

    public void notifyBookingCancelled(User landlord, String studentName, String propertyTitle, UUID bookingId) {
        notify(landlord, "Booking Cancelled",
                studentName + " cancelled their request for \"" + propertyTitle + "\"",
                NotificationType.BOOKING_CANCELLED, bookingId);
    }

    public void notifyNewMatches(User student, String searchName, long count, UUID savedSearchId) {
        notify(student, count == 1 ? "A new home for you" : count + " new homes for you",
                (count == 1 ? "A home that matches" : count + " homes that match")
                        + " your saved search \"" + searchName + "\" just came up.",
                NotificationType.NEW_MATCHES, savedSearchId);
    }

    public void notifyVisit(User user, String title, String message, UUID visitId) {
        notify(user, title, message, NotificationType.VISIT, visitId);
    }

    public void notifyNewMessage(User receiver, String senderName, String propertyTitle, UUID messageId) {
        notify(receiver, "New Message",
                senderName + " sent you a message"
                        + (propertyTitle != null ? " about \"" + propertyTitle + "\"" : ""),
                NotificationType.NEW_MESSAGE, messageId);
    }

    public void notifyTenancyNotice(User student, String propertyTitle, String roomLabel,
                                    LocalDate vacateDate, String message, UUID bookingId) {
        notify(student, "Vacate notice — " + propertyTitle,
                "Your landlord issued notice for " + roomLabel + ". You must vacate by "
                        + vacateDate + ". Message: " + message,
                NotificationType.TENANCY_NOTICE, bookingId);
    }

    public void notifyTenancyCompleted(User student, String propertyTitle, UUID bookingId) {
        notify(student, "Tenancy ended — " + propertyTitle,
                "Your tenancy has ended and the room is now available for the next tenant.",
                NotificationType.TENANCY_ENDED, bookingId);
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getMyNotifications(String email) {
        User user = userRepository.getByEmail(email);
        return notificationRepository.findByUser_IdOrderByCreatedAtDesc(user.getId())
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(String email) {
        User user = userRepository.getByEmail(email);
        return notificationRepository.countByUser_IdAndReadFalse(user.getId());
    }

    @Transactional
    public void markRead(UUID notifId, String email) {
        Notification n = notificationRepository.findById(notifId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        if (!n.getUser().getEmail().equals(email)) return;
        n.setRead(true);
        notificationRepository.save(n);
    }

    @Transactional
    public void markAllRead(String email) {
        User user = userRepository.getByEmail(email);
        notificationRepository.markAllReadForUser(user.getId());
    }

    @Transactional
    public void deleteNotification(UUID notifId, String email) {
        User user = userRepository.getByEmail(email);
        notificationRepository.deleteByUser_IdAndId(user.getId(), notifId);
    }

    @Transactional
    public void deleteAll(String email) {
        User user = userRepository.getByEmail(email);
        notificationRepository.deleteByUser_Id(user.getId());
    }

    private NotificationResponse toResponse(Notification n) {
        return NotificationResponse.builder()
                .id(n.getId())
                .title(n.getTitle())
                .message(n.getMessage())
                .type(n.getType())
                .referenceId(n.getReferenceId())
                .read(n.isRead())
                .createdAt(n.getCreatedAt())
                .build();
    }
}
