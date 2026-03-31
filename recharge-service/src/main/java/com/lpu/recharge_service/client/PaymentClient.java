package com.lpu.recharge_service.client;

import com.lpu.recharge_service.dto.RechargeDtos;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Feign client for payment-service.
 * Not used in current flow since payment is a separate user-initiated step.
 * Kept for potential admin-triggered payment scenarios.
 */
@FeignClient(name = "payment-service")
public interface PaymentClient {

    @PostMapping("/api/payments/initiate")
    RechargeDtos.PaymentApiResponse initiatePayment(@RequestBody RechargeDtos.PaymentRequest req);
}
