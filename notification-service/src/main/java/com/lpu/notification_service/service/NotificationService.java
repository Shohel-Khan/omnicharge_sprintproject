package com.lpu.notification_service.service;

import com.lpu.notification_service.dto.NotificationDtos;
import com.lpu.notification_service.entity.Notification;
import com.lpu.notification_service.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");

    public NotificationDtos.NotificationResponse sendNotification(NotificationDtos.NotificationRequest req) {
        log.info("Processing notification for mobile: {}", req.getMobileNumber());

        Notification n = new Notification();
        n.setUserId(req.getUserId());
        n.setMobileNumber(req.getMobileNumber());
        n.setMessage(req.getMessage());
        try {
            n.setType(Notification.NotificationType.valueOf(req.getType()));
        } catch (Exception e) {
            n.setType(Notification.NotificationType.SMS);
        }
        n.setStatus(Notification.NotificationStatus.SENT);
        n.setReadStatus(false);

        Notification saved = notificationRepository.save(n);
        log.info("Notification saved. ID: {}", saved.getId());

        printToConsole(saved);

        return mapToResponse(saved);
    }

    public NotificationDtos.NotificationResponse getById(Long id) {
        Notification n = notificationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Notification not found with id: " + id));
        return mapToResponse(n);
    }

    public List<NotificationDtos.NotificationResponse> getByUser(Long userId) {
        return notificationRepository.findByUserIdOrderBySentAtDesc(userId)
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public List<NotificationDtos.NotificationResponse> getByMobile(String mobile) {
        return notificationRepository.findByMobileNumberOrderBySentAtDesc(mobile)
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public List<NotificationDtos.NotificationResponse> getByType(String type) {
        Notification.NotificationType notifType;
        try {
            notifType = Notification.NotificationType.valueOf(type.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Invalid type. Allowed: SMS, EMAIL, PUSH");
        }
        return notificationRepository.findByTypeOrderBySentAtDesc(notifType)
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public List<NotificationDtos.NotificationResponse> getByStatus(String status) {
        Notification.NotificationStatus notifStatus;
        try {
            notifStatus = Notification.NotificationStatus.valueOf(status.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Invalid status. Allowed: SENT, FAILED, PENDING");
        }
        return notificationRepository.findByStatusOrderBySentAtDesc(notifStatus)
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public List<NotificationDtos.NotificationResponse> getUnreadByUser(Long userId) {
        return notificationRepository.findByUserIdAndReadStatusFalseOrderBySentAtDesc(userId)
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public long getUnreadCount(Long userId) {
        return notificationRepository.countByUserIdAndReadStatusFalse(userId);
    }

    public NotificationDtos.NotificationResponse markAsRead(Long id) {
        Notification n = notificationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Notification not found with id: " + id));
        n.setReadStatus(true);
        Notification saved = notificationRepository.save(n);
        return mapToResponse(saved);
    }

    public String deleteNotification(Long id) {
        Notification n = notificationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Notification not found with id: " + id));
        notificationRepository.delete(n);
        log.info("Notification deleted. ID: {}", id);
        return "Notification deleted successfully";
    }

    @Transactional
    public String clearUserNotifications(Long userId) {
        notificationRepository.deleteAllByUserId(userId);
        log.info("All notifications cleared for user: {}", userId);
        return "All notifications cleared for user " + userId;
    }

    public List<NotificationDtos.NotificationResponse> getAll() {
        return notificationRepository.findAllByOrderBySentAtDesc()
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public long getCount() {
        return notificationRepository.count();
    }

    /**
     * Prints notification to console in a format that resembles a real SMS message.
     * This is required by the project specification for demonstration purposes.
     */
    private void printToConsole(Notification n) {
        String timestamp = LocalDateTime.now().format(FORMATTER);
        String border = "------------------------------------------------------------";

        System.out.println();
        System.out.println(border);
        System.out.println("  OMNICHARGE NOTIFICATION [" + n.getType().name() + "]");
        System.out.println(border);
        System.out.println("  To:       " + n.getMobileNumber());
        System.out.println("  Time:     " + timestamp);
        System.out.println("  Status:   " + n.getStatus().name());
        System.out.println("  Message:  " + n.getMessage());
        System.out.println(border);
        System.out.println();
    }

    private NotificationDtos.NotificationResponse mapToResponse(Notification n) {
        return new NotificationDtos.NotificationResponse(
                n.getId(), n.getUserId(), n.getMobileNumber(), n.getMessage(),
                n.getType().name(), n.getStatus().name(), n.isReadStatus(),
                n.getSentAt() != null ? n.getSentAt().toString() : "");
    }
}
