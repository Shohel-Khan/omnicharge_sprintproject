package com.lpu.recharge_service.client;
import com.lpu.recharge_service.dto.RechargeDtos;
import org.springframework.cloud.openfeign.FeignClient; import org.springframework.web.bind.annotation.*;
@FeignClient(name = "notification-service")
public interface NotificationClient {
    @PostMapping("/api/notifications/send") RechargeDtos.NotificationApiResponse sendNotification(@RequestBody RechargeDtos.NotificationRequest req);
}
