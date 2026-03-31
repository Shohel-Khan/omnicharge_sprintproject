package com.lpu.payment_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

public class PaymentDtos {

    @Data
    @NoArgsConstructor
    public static class PaymentRequest {
        @NotNull(message = "userId is required")
        private Long userId;

        @NotNull(message = "rechargeId is required")
        private Long rechargeId;

        @NotNull(message = "amount is required")
        private Double amount;

        @NotBlank(message = "mobileNumber is required")
        private String mobileNumber;

        @NotBlank(message = "paymentMethod is required (UPI, CREDIT_CARD, DEBIT_CARD, WALLET)")
        private String paymentMethod;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OtpVerifyRequest {
        @NotNull(message = "paymentId is required")
        private Long paymentId;

        @NotBlank(message = "otp is required")
        private String otp;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class PaymentResponse {
        private Long id;
        private String transactionId;
        private Long userId;
        private Long rechargeId;
        private Double amount;
        private String mobileNumber;
        private String status;
        private String paymentMethod;
        private String createdAt;
        private String updatedAt;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class OtpResponse {
        private Long paymentId;
        private String transactionId;
        private String message;
        private String otpSentTo;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class RevenueResponse {
        private long totalTransactions;
        private double totalRevenue;
        private long successCount;
        private long failedCount;
        private long pendingCount;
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
}