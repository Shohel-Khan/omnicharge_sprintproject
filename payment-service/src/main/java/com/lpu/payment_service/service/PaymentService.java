package com.lpu.payment_service.service;

import com.lpu.payment_service.config.RabbitMQConfig;
import com.lpu.payment_service.dto.PaymentDtos;
import com.lpu.payment_service.entity.Payment;
import com.lpu.payment_service.messaging.NotificationEvent;
import com.lpu.payment_service.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final RabbitTemplate rabbitTemplate;
    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Step 1: Initiate payment - creates PENDING payment and generates 6-digit OTP.
     * OTP is sent to notification-service via RabbitMQ for console display.
     * User must call /verify-otp with the OTP to complete payment.
     */
    public PaymentDtos.OtpResponse initiatePayment(PaymentDtos.PaymentRequest req) {
        log.info("Initiating payment for recharge: {} method: {}", req.getRechargeId(), req.getPaymentMethod());

        if (paymentRepository.findByRechargeId(req.getRechargeId()).isPresent()) {
            throw new RuntimeException("Payment already exists for recharge id: " + req.getRechargeId());
        }

        Payment payment = new Payment();
        payment.setUserId(req.getUserId());
        payment.setRechargeId(req.getRechargeId());
        payment.setAmount(req.getAmount());
        payment.setMobileNumber(req.getMobileNumber());
        payment.setTransactionId("TXN" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());

        try {
            payment.setPaymentMethod(Payment.PaymentMethod.valueOf(req.getPaymentMethod()));
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Invalid payment method. Allowed: UPI, CREDIT_CARD, DEBIT_CARD, WALLET");
        }

        String otp = generateOtp();
        payment.setOtp(otp);
        payment.setOtpExpiry(LocalDateTime.now().plusMinutes(5));
        payment.setStatus(Payment.PaymentStatus.PENDING);

        Payment saved = paymentRepository.save(payment);
        log.info("Payment initiated. TxnId: {} OTP generated for mobile: {}", saved.getTransactionId(), req.getMobileNumber());

        sendOtpNotification(req.getUserId(), req.getMobileNumber(), otp, saved.getTransactionId(), req.getPaymentMethod());

        return new PaymentDtos.OtpResponse(
                saved.getId(),
                saved.getTransactionId(),
                "OTP sent to " + req.getMobileNumber() + ". Valid for 5 minutes.",
                req.getMobileNumber()
        );
    }

    /**
     * Step 2: Verify OTP and complete payment.
     * If OTP matches and is not expired, payment status changes to SUCCESS.
     * A success notification is sent via RabbitMQ.
     */
    public PaymentDtos.PaymentResponse verifyOtpAndCompletePayment(PaymentDtos.OtpVerifyRequest req) {
        Payment payment = paymentRepository.findById(req.getPaymentId())
                .orElseThrow(() -> new RuntimeException("Payment not found with id: " + req.getPaymentId()));

        if (payment.getStatus() != Payment.PaymentStatus.PENDING) {
            throw new RuntimeException("Payment is not in PENDING state. Current status: " + payment.getStatus());
        }

        if (payment.getOtpExpiry() != null && LocalDateTime.now().isAfter(payment.getOtpExpiry())) {
            payment.setStatus(Payment.PaymentStatus.FAILED);
            payment.setFailureReason("OTP expired");
            paymentRepository.save(payment);
            throw new RuntimeException("OTP has expired. Please initiate a new payment.");
        }

        if (!payment.getOtp().equals(req.getOtp())) {
            throw new RuntimeException("Invalid OTP. Please check and try again.");
        }

        payment.setStatus(Payment.PaymentStatus.SUCCESS);
        payment.setOtp(null);
        payment.setOtpExpiry(null);
        Payment completed = paymentRepository.save(payment);
        log.info("Payment completed successfully. TxnId: {}", completed.getTransactionId());

        sendSuccessNotification(completed);

        return mapToResponse(completed);
    }

    public PaymentDtos.PaymentResponse getById(Long id) {
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Payment not found with id: " + id));
        return mapToResponse(payment);
    }

    public List<PaymentDtos.PaymentResponse> getByUser(Long userId) {
        return paymentRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public PaymentDtos.PaymentResponse getByTransactionId(String txnId) {
        Payment payment = paymentRepository.findByTransactionId(txnId)
                .orElseThrow(() -> new RuntimeException("Payment not found with txnId: " + txnId));
        return mapToResponse(payment);
    }

    public PaymentDtos.PaymentResponse getByRechargeId(Long rechargeId) {
        Payment payment = paymentRepository.findByRechargeId(rechargeId)
                .orElseThrow(() -> new RuntimeException("Payment not found for recharge id: " + rechargeId));
        return mapToResponse(payment);
    }

    public List<PaymentDtos.PaymentResponse> getByStatus(String status) {
        Payment.PaymentStatus paymentStatus;
        try {
            paymentStatus = Payment.PaymentStatus.valueOf(status.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Invalid status. Allowed: PENDING, SUCCESS, FAILED, REFUNDED");
        }
        return paymentRepository.findByStatusOrderByCreatedAtDesc(paymentStatus)
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public List<PaymentDtos.PaymentResponse> getByMethod(String method) {
        Payment.PaymentMethod paymentMethod;
        try {
            paymentMethod = Payment.PaymentMethod.valueOf(method.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Invalid method. Allowed: UPI, CREDIT_CARD, DEBIT_CARD, WALLET");
        }
        return paymentRepository.findByPaymentMethodOrderByCreatedAtDesc(paymentMethod)
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public List<PaymentDtos.PaymentResponse> getAll() {
        return paymentRepository.findAllByOrderByCreatedAtDesc()
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public String deletePayment(Long id) {
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Payment not found with id: " + id));
        paymentRepository.delete(payment);
        log.info("Payment deleted. Id: {}", id);
        return "Payment deleted successfully";
    }

    public PaymentDtos.RevenueResponse getRevenueStats() {
        long total = paymentRepository.count();
        double revenue = paymentRepository.sumRevenueBySuccessStatus();
        long success = paymentRepository.countByStatus(Payment.PaymentStatus.SUCCESS);
        long failed = paymentRepository.countByStatus(Payment.PaymentStatus.FAILED);
        long pending = paymentRepository.countByStatus(Payment.PaymentStatus.PENDING);
        return new PaymentDtos.RevenueResponse(total, revenue, success, failed, pending);
    }

    public long getCount() {
        return paymentRepository.count();
    }

    private String generateOtp() {
        int otp = 100000 + secureRandom.nextInt(900000);
        return String.valueOf(otp);
    }

    private void sendOtpNotification(Long userId, String mobile, String otp, String txnId, String method) {
        try {
            String msg = String.format(
                    "OmniCharge: Your OTP for %s payment (TxnId: %s) is %s. Valid for 5 minutes. Do not share with anyone.",
                    method, txnId, otp);
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.NOTIFICATION_EXCHANGE,
                    RabbitMQConfig.NOTIFICATION_ROUTING_KEY,
                    new NotificationEvent(userId, mobile, msg, "SMS"));
            log.info("OTP notification sent via RabbitMQ to mobile: {}", mobile);
        } catch (Exception e) {
            log.warn("Failed to send OTP notification via RabbitMQ: {}", e.getMessage());
        }
    }

    private void sendSuccessNotification(Payment payment) {
        try {
            String msg = String.format(
                    "OmniCharge: Payment of Rs.%.0f via %s is successful. TxnId: %s. Thank you for using OmniCharge.",
                    payment.getAmount(), payment.getPaymentMethod().name(), payment.getTransactionId());
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.NOTIFICATION_EXCHANGE,
                    RabbitMQConfig.NOTIFICATION_ROUTING_KEY,
                    new NotificationEvent(payment.getUserId(), payment.getMobileNumber(), msg, "SMS"));
            log.info("Payment success notification sent via RabbitMQ");
        } catch (Exception e) {
            log.warn("Failed to send success notification via RabbitMQ: {}", e.getMessage());
        }
    }

    private PaymentDtos.PaymentResponse mapToResponse(Payment p) {
        return new PaymentDtos.PaymentResponse(
                p.getId(), p.getTransactionId(), p.getUserId(), p.getRechargeId(),
                p.getAmount(), p.getMobileNumber(), p.getStatus().name(), p.getPaymentMethod().name(),
                p.getCreatedAt() != null ? p.getCreatedAt().toString() : "",
                p.getUpdatedAt() != null ? p.getUpdatedAt().toString() : "");
    }
}