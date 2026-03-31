package com.lpu.operator_service.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

public class OperatorDtos {

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class OperatorResponse {
        private Long id;
        private String name;
        private String code;
        private boolean active;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class PlanResponse {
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
}
