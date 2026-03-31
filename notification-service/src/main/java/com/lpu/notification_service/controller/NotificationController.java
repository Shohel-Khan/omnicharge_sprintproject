package com.lpu.notification_service.controller;

import com.lpu.notification_service.dto.NotificationDtos;
import com.lpu.notification_service.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "Notification management. Auto-triggered by RabbitMQ, manual send also supported via Swagger.")
public class NotificationController {

    private final NotificationService notificationService;

    @PostMapping("/send")
    @Operation(summary = "Send notification manually (also used internally by RabbitMQ listener)")
    public ResponseEntity<NotificationDtos.ApiResponse<NotificationDtos.NotificationResponse>> send(
            @Valid @RequestBody NotificationDtos.NotificationRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(NotificationDtos.ApiResponse.success("Notification sent", notificationService.sendNotification(req)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get notification by ID")
    public ResponseEntity<NotificationDtos.ApiResponse<NotificationDtos.NotificationResponse>> getById(
            @PathVariable Long id) {
        return ResponseEntity.ok(NotificationDtos.ApiResponse.success("Fetched", notificationService.getById(id)));
    }

    @GetMapping("/user/{userId}")
    @Operation(summary = "Get all notifications for a user")
    public ResponseEntity<NotificationDtos.ApiResponse<List<NotificationDtos.NotificationResponse>>> byUser(
            @PathVariable Long userId) {
        List<NotificationDtos.NotificationResponse> list = notificationService.getByUser(userId);
        return ResponseEntity.ok(NotificationDtos.ApiResponse.success(
                list.isEmpty() ? "No notifications found" : "Fetched", list));
    }

    @GetMapping("/mobile/{mobile}")
    @Operation(summary = "Get notifications by mobile number")
    public ResponseEntity<NotificationDtos.ApiResponse<List<NotificationDtos.NotificationResponse>>> byMobile(
            @PathVariable String mobile) {
        List<NotificationDtos.NotificationResponse> list = notificationService.getByMobile(mobile);
        return ResponseEntity.ok(NotificationDtos.ApiResponse.success(
                list.isEmpty() ? "No notifications found" : "Fetched", list));
    }

    @GetMapping("/type/{type}")
    @Operation(summary = "Filter notifications by type (SMS, EMAIL, PUSH)")
    public ResponseEntity<NotificationDtos.ApiResponse<List<NotificationDtos.NotificationResponse>>> byType(
            @PathVariable String type) {
        return ResponseEntity.ok(NotificationDtos.ApiResponse.success("Fetched", notificationService.getByType(type)));
    }

    @GetMapping("/unread/user/{userId}")
    @Operation(summary = "Get unread notifications for a user")
    public ResponseEntity<NotificationDtos.ApiResponse<List<NotificationDtos.NotificationResponse>>> unreadByUser(
            @PathVariable Long userId) {
        return ResponseEntity.ok(NotificationDtos.ApiResponse.success("Fetched", notificationService.getUnreadByUser(userId)));
    }

    @GetMapping("/unread/count/{userId}")
    @Operation(summary = "Get unread notification count for a user")
    public ResponseEntity<NotificationDtos.ApiResponse<Long>> unreadCount(@PathVariable Long userId) {
        return ResponseEntity.ok(NotificationDtos.ApiResponse.success("Fetched", notificationService.getUnreadCount(userId)));
    }

    @PutMapping("/{id}/mark-read")
    @Operation(summary = "Mark a notification as read")
    public ResponseEntity<NotificationDtos.ApiResponse<NotificationDtos.NotificationResponse>> markRead(
            @PathVariable Long id) {
        return ResponseEntity.ok(NotificationDtos.ApiResponse.success("Marked as read", notificationService.markAsRead(id)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a notification (admin)")
    public ResponseEntity<NotificationDtos.ApiResponse<String>> delete(@PathVariable Long id) {
        return ResponseEntity.ok(NotificationDtos.ApiResponse.success(notificationService.deleteNotification(id), null));
    }

    @DeleteMapping("/user/{userId}/clear")
    @Operation(summary = "Clear all notifications for a user")
    public ResponseEntity<NotificationDtos.ApiResponse<String>> clearAll(@PathVariable Long userId) {
        return ResponseEntity.ok(NotificationDtos.ApiResponse.success(
                notificationService.clearUserNotifications(userId), null));
    }

    @GetMapping
    @Operation(summary = "Get all notifications (admin)")
    public ResponseEntity<NotificationDtos.ApiResponse<List<NotificationDtos.NotificationResponse>>> getAll() {
        return ResponseEntity.ok(NotificationDtos.ApiResponse.success("Fetched", notificationService.getAll()));
    }

    @GetMapping("/count")
    @Operation(summary = "Get total notification count")
    public ResponseEntity<NotificationDtos.ApiResponse<Long>> count() {
        return ResponseEntity.ok(NotificationDtos.ApiResponse.success("Fetched", notificationService.getCount()));
    }
}