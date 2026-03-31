package com.lpu.notification_service.messaging;

import com.lpu.notification_service.dto.NotificationDtos;
import com.lpu.notification_service.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationListener {

    private final NotificationService notificationService;

    @RabbitListener(queues = "notification.queue")
    public void onNotificationEvent(NotificationEvent event) {
        log.info("RabbitMQ message received for mobile: {}", event.getMobileNumber());
        try {
            NotificationDtos.NotificationRequest req = new NotificationDtos.NotificationRequest();
            req.setUserId(event.getUserId());
            req.setMobileNumber(event.getMobileNumber());
            req.setMessage(event.getMessage());
            req.setType(event.getType() != null ? event.getType() : "SMS");
            notificationService.sendNotification(req);
            log.info("Notification processed and saved for mobile: {}", event.getMobileNumber());
        } catch (Exception e) {
            log.error("Failed to process RabbitMQ notification: {}", e.getMessage());
        }
    }
}
