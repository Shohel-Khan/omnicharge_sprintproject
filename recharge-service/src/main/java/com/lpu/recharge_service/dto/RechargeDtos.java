package com.lpu.recharge_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

public class RechargeDtos {

    @Data
    @NoArgsConstructor
    public static class RechargeRequest {
        @NotNull(message = "userId is required")
        private Long userId;

        @NotBlank(message = "mobileNumber is required")
        private String mobileNumber;

        @NotNull(message = "planId is required")
        private Long planId;

        @NotBlank(message = "paymentMethod is required (UPI, CREDIT_CARD, DEBIT_CARD, WALLET)")
        private String paymentMethod;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class RechargeResponse {
        private Long id;
        private Long userId;
        private String mobileNumber;
        private String operatorName;
        private String planName;
        private Double amount;
        private Integer validityDays;
        private String paymentMethod;
        private String status;
        private String rechargeDate;
    }

    @Data
    @NoArgsConstructor
    public static class PlanDetails {
        private Long id;
        private Long operatorId;
        private String operatorName;
        private String planName;
        private Double price;
        private Integer validityDays;
        private String description;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ApiResponse<T> {
        private boolean success;
        private String message;
        private T data;

        public static <T> ApiResponse<T> success(String msg, T data) {
            return new ApiResponse<>(true, msg, data);
        }

        public static <T> ApiResponse<T> error(String msg) {
            return new ApiResponse<>(false, msg, null);
        }
    }

    @Data
    @NoArgsConstructor
    public static class OperatorApiResponse {
        private boolean success;
        private String message;
        private PlanDetails data;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class PaymentRequest {
        private Long userId;
        private Long rechargeId;
        private Double amount;
        private String mobileNumber;
        private String paymentMethod;
    }

    @Data
    @NoArgsConstructor
    public static class PaymentApiResponse {
        private boolean success;
        private String message;
        private PaymentData data;
    }

    @Data
    @NoArgsConstructor
    public static class PaymentData {
        private Long id;
        private String transactionId;
        private String status;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class NotificationRequest {
        private Long userId;
        private String mobileNumber;
        private String message;
        private String type;
    }

    @Data
    @NoArgsConstructor
    public static class NotificationApiResponse {
        private boolean success;
        private String message;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class RevenueResponse {
        private long totalRecharges;
        private double totalRevenue;
        private long successCount;
        private long failedCount;
        private long pendingCount;
    }
}
