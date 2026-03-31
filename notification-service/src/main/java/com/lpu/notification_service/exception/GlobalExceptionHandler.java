package com.lpu.notification_service.exception;

import com.lpu.notification_service.dto.NotificationDtos;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(RuntimeException.class)
	public ResponseEntity<NotificationDtos.ApiResponse<String>> handleRuntime(RuntimeException ex) {
		log.error("RuntimeException: {}", ex.getMessage());
		// "not found" type errors → 404, everything else → 400
		String msg = ex.getMessage() != null ? ex.getMessage() : "An error occurred";
		if (msg.contains("not found") || msg.contains("No ")) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body(NotificationDtos.ApiResponse.error(msg));
		}
		return ResponseEntity.badRequest().body(NotificationDtos.ApiResponse.error(msg));
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<NotificationDtos.ApiResponse<String>> handleGeneral(Exception ex) {
		log.error("Exception: {}", ex.getMessage());
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
				.body(NotificationDtos.ApiResponse.error("Internal error: " + ex.getMessage()));
	}
}