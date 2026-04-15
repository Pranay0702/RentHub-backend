package com.rentHub.messaging.controller;

import com.rentHub.messaging.dto.MessageResponse;
import com.rentHub.messaging.dto.SendMessageRequest;
import com.rentHub.messaging.service.MessageService;
import com.rentHub.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/messages")
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;

    @PostMapping
    public ResponseEntity<ApiResponse<MessageResponse>> send(
            @Valid @RequestBody SendMessageRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success("Message sent",
                messageService.sendMessage(request, userDetails.getUsername())));
    }

    @GetMapping("/conversation")
    public ResponseEntity<ApiResponse<List<MessageResponse>>> getConversation(
            @RequestParam Long propertyId,
            @RequestParam Long otherUserId,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                messageService.getConversation(propertyId, otherUserId, userDetails.getUsername())));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<MessageResponse>>> getMyMessages(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                messageService.getMyMessages(userDetails.getUsername())));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<ApiResponse<Long>> getUnreadCount(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                messageService.getUnreadCount(userDetails.getUsername())));
    }
}
