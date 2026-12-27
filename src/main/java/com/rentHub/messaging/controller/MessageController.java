package com.rentHub.messaging.controller;

import com.rentHub.messaging.dto.ConversationResponse;
import com.rentHub.messaging.dto.MessageResponse;
import com.rentHub.messaging.dto.SendMessageRequest;
import com.rentHub.messaging.service.MessageService;
import com.rentHub.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/messages")
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;

    @PostMapping
    public ResponseEntity<ApiResponse<MessageResponse>> send(
            @Valid @RequestBody SendMessageRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Message sent",
                messageService.sendMessage(request, userDetails.getUsername())));
    }

    @GetMapping("/conversations")
    public ResponseEntity<ApiResponse<List<ConversationResponse>>> conversations(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                messageService.getMyConversations(userDetails.getUsername())));
    }

    @GetMapping("/conversations/{id}")
    public ResponseEntity<ApiResponse<List<MessageResponse>>> conversationMessages(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                messageService.getConversationMessages(id, userDetails.getUsername())));
    }

    @PatchMapping("/conversations/{id}/read")
    public ResponseEntity<ApiResponse<Void>> markRead(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails) {
        messageService.markConversationRead(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<ApiResponse<Long>> unreadCount(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(messageService.getUnreadCount(userDetails.getUsername())));
    }

    /** Everything exchanged with one person, across all listings. */
    @GetMapping("/{userId}")
    public ResponseEntity<ApiResponse<List<MessageResponse>>> messagesWithUser(
            @PathVariable UUID userId,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                messageService.getMessagesWith(userId, userDetails.getUsername())));
    }
}
