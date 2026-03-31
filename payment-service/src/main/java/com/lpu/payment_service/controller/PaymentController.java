package com.lpu.payment_service.controller;

import com.lpu.payment_service.dto.PaymentDtos;
import com.lpu.payment_service.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@Tag(name = "Payments", description = "Two-step payment processing with OTP verification")
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/initiate")
    @Operation(summary = "Step 1: Initiate payment and receive OTP")
    public ResponseEntity<PaymentDtos.ApiResponse<PaymentDtos.OtpResponse>> initiate(
            @Valid @RequestBody PaymentDtos.PaymentRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(PaymentDtos.ApiResponse.success("OTP sent successfully", paymentService.initiatePayment(req)));
    }

    @PostMapping("/verify-otp")
    @Operation(summary = "Step 2: Verify OTP to complete payment")
    public ResponseEntity<PaymentDtos.ApiResponse<PaymentDtos.PaymentResponse>> verifyOtp(
            @Valid @RequestBody PaymentDtos.OtpVerifyRequest req) {
        return ResponseEntity.ok(PaymentDtos.ApiResponse.success("Payment completed successfully",
                paymentService.verifyOtpAndCompletePayment(req)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get payment by ID")
    public ResponseEntity<PaymentDtos.ApiResponse<PaymentDtos.PaymentResponse>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(PaymentDtos.ApiResponse.success("Fetched", paymentService.getById(id)));
    }

    @GetMapping("/user/{userId}")
    @Operation(summary = "Get payment history for a user")
    public ResponseEntity<PaymentDtos.ApiResponse<List<PaymentDtos.PaymentResponse>>> byUser(
            @PathVariable Long userId) {
        return ResponseEntity.ok(PaymentDtos.ApiResponse.success("Fetched", paymentService.getByUser(userId)));
    }

    @GetMapping("/transaction/{txnId}")
    @Operation(summary = "Get payment by transaction ID")
    public ResponseEntity<PaymentDtos.ApiResponse<PaymentDtos.PaymentResponse>> byTxn(
            @PathVariable String txnId) {
        return ResponseEntity.ok(PaymentDtos.ApiResponse.success("Fetched", paymentService.getByTransactionId(txnId)));
    }

    @GetMapping("/recharge/{rechargeId}")
    @Operation(summary = "Get payment by recharge ID")
    public ResponseEntity<PaymentDtos.ApiResponse<PaymentDtos.PaymentResponse>> byRecharge(
            @PathVariable Long rechargeId) {
        return ResponseEntity.ok(PaymentDtos.ApiResponse.success("Fetched", paymentService.getByRechargeId(rechargeId)));
    }

    @GetMapping("/status/{status}")
    @Operation(summary = "Filter payments by status (PENDING, SUCCESS, FAILED)")
    public ResponseEntity<PaymentDtos.ApiResponse<List<PaymentDtos.PaymentResponse>>> byStatus(
            @PathVariable String status) {
        return ResponseEntity.ok(PaymentDtos.ApiResponse.success("Fetched", paymentService.getByStatus(status)));
    }

    @GetMapping("/method/{method}")
    @Operation(summary = "Filter payments by method (UPI, CREDIT_CARD, DEBIT_CARD, WALLET)")
    public ResponseEntity<PaymentDtos.ApiResponse<List<PaymentDtos.PaymentResponse>>> byMethod(
            @PathVariable String method) {
        return ResponseEntity.ok(PaymentDtos.ApiResponse.success("Fetched", paymentService.getByMethod(method)));
    }

    @GetMapping
    @Operation(summary = "Get all payments (admin)")
    public ResponseEntity<PaymentDtos.ApiResponse<List<PaymentDtos.PaymentResponse>>> getAll() {
        return ResponseEntity.ok(PaymentDtos.ApiResponse.success("Fetched", paymentService.getAll()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a payment record (admin)")
    public ResponseEntity<PaymentDtos.ApiResponse<String>> delete(@PathVariable Long id) {
        return ResponseEntity.ok(PaymentDtos.ApiResponse.success(paymentService.deletePayment(id), null));
    }

    @GetMapping("/count")
    @Operation(summary = "Get total payment count")
    public ResponseEntity<PaymentDtos.ApiResponse<Long>> count() {
        return ResponseEntity.ok(PaymentDtos.ApiResponse.success("Fetched", paymentService.getCount()));
    }

    @GetMapping("/revenue")
    @Operation(summary = "Get revenue statistics (admin)")
    public ResponseEntity<PaymentDtos.ApiResponse<PaymentDtos.RevenueResponse>> revenue() {
        return ResponseEntity.ok(PaymentDtos.ApiResponse.success("Fetched", paymentService.getRevenueStats()));
    }
}
