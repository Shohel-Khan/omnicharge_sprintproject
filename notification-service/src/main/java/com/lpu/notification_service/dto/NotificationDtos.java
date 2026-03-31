package com.lpu.notification_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

public class NotificationDtos {

    @Data
    @NoArgsConstructor
    public static class NotificationRequest {
        @NotNull(message = "userId is required")
        private Long userId;

        @NotBlank(message = "mobileNumber is required")
        private String mobileNumber;

        @NotBlank(message = "message is required")
        private String message;

        private String type;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class NotificationResponse {
        private Long id;
        private Long userId;
        private String mobileNumber;
        private String message;
        private String type;
        private String status;
        private boolean readStatus;
        private String sentAt;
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
