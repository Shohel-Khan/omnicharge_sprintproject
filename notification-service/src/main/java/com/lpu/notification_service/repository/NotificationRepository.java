package com.lpu.notification_service.repository;

import com.lpu.notification_service.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByUserIdOrderBySentAtDesc(Long userId);

    List<Notification> findByMobileNumberOrderBySentAtDesc(String mobileNumber);

    List<Notification> findByTypeOrderBySentAtDesc(Notification.NotificationType type);

    List<Notification> findByStatusOrderBySentAtDesc(Notification.NotificationStatus status);

    List<Notification> findByUserIdAndReadStatusFalseOrderBySentAtDesc(Long userId);

    long countByUserIdAndReadStatusFalse(Long userId);

    void deleteAllByUserId(Long userId);

    List<Notification> findAllByOrderBySentAtDesc();
}
