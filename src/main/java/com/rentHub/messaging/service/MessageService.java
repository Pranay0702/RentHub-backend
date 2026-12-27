package com.rentHub.messaging.service;

import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.messaging.dto.ConversationResponse;
import com.rentHub.messaging.dto.MessageResponse;
import com.rentHub.messaging.dto.SendMessageRequest;
import com.rentHub.messaging.entity.Conversation;
import com.rentHub.messaging.entity.Message;
import com.rentHub.messaging.repository.ConversationRepository;
import com.rentHub.messaging.repository.MessageRepository;
import com.rentHub.notification.service.NotificationService;
import com.rentHub.property.entity.Property;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import com.rentHub.shared.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * A conversation is between a student and the landlord of one listing, or a direct chat between any two
 * users when no listing is given. The person who starts it can send two messages until the other replies.
 */
@Service
@RequiredArgsConstructor
public class MessageService {

    private static final int MAX_UNANSWERED_MESSAGES = 2;
    private static final int MAX_LENGTH = 2000;

    private final MessageRepository messageRepository;
    private final ConversationRepository conversationRepository;
    private final UserRepository userRepository;
    private final PropertyRepository propertyRepository;
    private final NotificationService notificationService;

    @Transactional
    public MessageResponse sendMessage(SendMessageRequest request, String senderEmail) {
        String text = request.resolvedText();
        if (text == null || text.isBlank()) {
            throw new BadRequestException("Message cannot be empty");
        }
        if (text.length() > MAX_LENGTH) {
            throw new BadRequestException("Messages can be at most " + MAX_LENGTH + " characters");
        }
        User sender = getUser(senderEmail);
        User receiver = userRepository.findById(request.getReceiverId()).filter(User::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Receiver not found"));
        if (sender.getId().equals(receiver.getId())) {
            throw new BadRequestException("You cannot message yourself");
        }

        Conversation conversation = request.getPropertyId() != null
                ? propertyConversation(request.getPropertyId(), sender, receiver)
                : directConversation(sender, receiver);
        assertMayWrite(conversation, sender, receiver);

        Message saved = messageRepository.save(Message.builder()
                .conversation(conversation)
                .sender(sender)
                .message(text.trim())
                .build());
        notificationService.notifyNewMessage(receiver, sender.getFullName(),
                conversation.getProperty() != null ? conversation.getProperty().getTitle() : null,
                conversation.getId());
        return toMessageResponse(saved);
    }

    private Conversation propertyConversation(UUID propertyId, User sender, User receiver) {
        Property property = propertyRepository.findById(propertyId)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));
        User landlord = property.getLandlord();
        boolean senderIsLandlord = landlord.getId().equals(sender.getId());
        if (!senderIsLandlord && !landlord.getId().equals(receiver.getId())) {
            throw new BadRequestException("Messages about a listing go to its landlord");
        }
        User student = senderIsLandlord ? receiver : sender;
        return conversationRepository
                .findFirstByStudent_IdAndLandlord_IdAndProperty_Id(student.getId(), landlord.getId(), propertyId)
                .orElseGet(() -> conversationRepository.save(Conversation.builder()
                        .student(student).landlord(landlord).property(property).build()));
    }

    private Conversation directConversation(User sender, User receiver) {
        return conversationRepository.findDirect(sender.getId(), receiver.getId()).stream().findFirst()
                .orElseGet(() -> conversationRepository.save(Conversation.builder()
                        .student(sender).landlord(receiver).build()));
    }

    /** Spam control. A landlord answering about their own listing is never limited. */
    private void assertMayWrite(Conversation conversation, User sender, User receiver) {
        boolean landlordOfListing = conversation.getProperty() != null
                && conversation.getLandlord().getId().equals(sender.getId());
        if (landlordOfListing || sender.getRole() == User.Role.ADMIN) return;
        boolean answered = messageRepository
                .countByConversation_IdAndSender_Id(conversation.getId(), receiver.getId()) > 0;
        if (!answered && messageRepository
                .countByConversation_IdAndSender_Id(conversation.getId(), sender.getId()) >= MAX_UNANSWERED_MESSAGES) {
            throw new BadRequestException("You can send a maximum of " + MAX_UNANSWERED_MESSAGES
                    + " messages before " + receiver.getFullName() + " responds.");
        }
    }

    @Transactional(readOnly = true)
    public List<MessageResponse> getConversationMessages(UUID conversationId, String userEmail) {
        getOwnConversation(conversationId, userEmail);
        return messageRepository.findByConversation_IdOrderBySentAtAsc(conversationId)
                .stream().map(this::toMessageResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<MessageResponse> getMessagesWith(UUID otherUserId, String userEmail) {
        User user = getUser(userEmail);
        return conversationRepository.findAllForUser(user.getId()).stream()
                .filter(c -> other(c, user.getId()).getId().equals(otherUserId))
                .flatMap(c -> messageRepository.findByConversation_IdOrderBySentAtAsc(c.getId()).stream())
                .sorted(Comparator.comparing(Message::getSentAt))
                .map(this::toMessageResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ConversationResponse> getMyConversations(String userEmail) {
        User user = getUser(userEmail);
        return conversationRepository.findAllForUser(user.getId()).stream()
                .map(c -> toConversationResponse(c, user.getId()))
                .sorted(Comparator.comparing(MessageService::lastActivity).reversed())
                .toList();
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(String userEmail) {
        return messageRepository.countUnreadForUser(getUser(userEmail).getId());
    }

    @Transactional
    public void markConversationRead(UUID conversationId, String userEmail) {
        getOwnConversation(conversationId, userEmail);
        messageRepository.markRead(conversationId, getUser(userEmail).getId());
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private Conversation getOwnConversation(UUID id, String email) {
        User user = getUser(email);
        Conversation c = conversationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found"));
        if (!c.getStudent().getId().equals(user.getId()) && !c.getLandlord().getId().equals(user.getId())) {
            throw new UnauthorizedException("Not a participant in this conversation");
        }
        return c;
    }

    private static User other(Conversation c, UUID userId) {
        return c.getStudent().getId().equals(userId) ? c.getLandlord() : c.getStudent();
    }

    private static LocalDateTime lastActivity(ConversationResponse c) {
        return c.getLastMessage() != null ? c.getLastMessage().getSentAt() : c.getCreatedAt();
    }

    private ConversationResponse toConversationResponse(Conversation c, UUID userId) {
        Property p = c.getProperty();
        User other = other(c, userId);
        return ConversationResponse.builder()
                .id(c.getId())
                .propertyId(p != null ? p.getId() : null)
                .propertyTitle(p != null ? p.getTitle() : null)
                .propertyImage(p == null || p.getImages().isEmpty() ? null : p.getImages().get(0).getImageUrl())
                .studentId(c.getStudent().getId())
                .studentName(c.getStudent().getFullName())
                .landlordId(c.getLandlord().getId())
                .landlordName(c.getLandlord().getFullName())
                .otherUserId(other.getId())
                .otherUserName(other.getFullName())
                .otherUserImage(other.getProfileImage())
                .lastMessage(messageRepository.findFirstByConversation_IdOrderBySentAtDesc(c.getId())
                        .map(this::toMessageResponse).orElse(null))
                .unreadCount(messageRepository.countByConversation_IdAndReadFalseAndSender_IdNot(c.getId(), userId))
                .createdAt(c.getCreatedAt())
                .build();
    }

    private MessageResponse toMessageResponse(Message m) {
        Conversation c = m.getConversation();
        User receiver = other(c, m.getSender().getId());
        return MessageResponse.builder()
                .id(m.getId())
                .conversationId(c.getId())
                .senderId(m.getSender().getId())
                .senderName(m.getSender().getFullName())
                .receiverId(receiver.getId())
                .receiverName(receiver.getFullName())
                .propertyId(c.getProperty() != null ? c.getProperty().getId() : null)
                .propertyTitle(c.getProperty() != null ? c.getProperty().getTitle() : null)
                .content(m.getMessage())
                .message(m.getMessage())
                .read(m.isRead())
                .sentAt(m.getSentAt())
                .build();
    }
}
