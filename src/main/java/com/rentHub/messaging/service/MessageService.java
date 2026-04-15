package com.rentHub.messaging.service;

import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.messaging.dto.MessageResponse;
import com.rentHub.messaging.dto.SendMessageRequest;
import com.rentHub.messaging.entity.Message;
import com.rentHub.messaging.repository.MessageRepository;
import com.rentHub.property.entity.Property;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MessageService {

    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final PropertyRepository propertyRepository;

    @Transactional
    public MessageResponse sendMessage(SendMessageRequest request, String senderEmail) {
        User sender = userRepository.findByEmail(senderEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Sender not found"));
        User receiver = userRepository.findById(request.getReceiverId())
                .orElseThrow(() -> new ResourceNotFoundException("Receiver not found"));
        Property property = propertyRepository.findById(request.getPropertyId())
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));

        Message message = Message.builder()
                .sender(sender)
                .receiver(receiver)
                .property(property)
                .content(request.getContent())
                .build();

        return toResponse(messageRepository.save(message));
    }

    public List<MessageResponse> getConversation(Long propertyId, Long otherUserId,
                                                   String currentUserEmail) {
        User currentUser = userRepository.findByEmail(currentUserEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        return messageRepository.findConversation(propertyId, currentUser.getId(), otherUserId)
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional
    public List<MessageResponse> getMyMessages(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return messageRepository.findAllForUser(user.getId())
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    public long getUnreadCount(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return messageRepository.countByReceiverIdAndIsReadFalse(user.getId());
    }

    private MessageResponse toResponse(Message m) {
        return MessageResponse.builder()
                .id(m.getId())
                .senderId(m.getSender().getId())
                .senderName(m.getSender().getFullName())
                .receiverId(m.getReceiver().getId())
                .receiverName(m.getReceiver().getFullName())
                .propertyId(m.getProperty() != null ? m.getProperty().getId() : null)
                .propertyTitle(m.getProperty() != null ? m.getProperty().getTitle() : null)
                .content(m.getContent())
                .isRead(m.isRead())
                .sentAt(m.getSentAt())
                .build();
    }
}
