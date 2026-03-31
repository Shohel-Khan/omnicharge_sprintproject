package com.lpu.payment_service;

import com.lpu.payment_service.dto.PaymentDtos;
import com.lpu.payment_service.entity.Payment;
import com.lpu.payment_service.repository.PaymentRepository;
import com.lpu.payment_service.service.PaymentService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.time.LocalDateTime;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class PaymentServiceTest {
	@Mock private PaymentRepository paymentRepository;
	@Mock private RabbitTemplate rabbitTemplate;
	@InjectMocks private PaymentService paymentService;

	private Payment testPayment;
	private Payment completedPayment;

	@BeforeEach
	void setUp() {
		testPayment = new Payment();
		testPayment.setId(1L);
		testPayment.setTransactionId("TXN123456789012");
		testPayment.setUserId(1L);
		testPayment.setRechargeId(1L);
		testPayment.setAmount(199.0);
		testPayment.setMobileNumber("9876543210");
		testPayment.setStatus(Payment.PaymentStatus.PENDING);
		testPayment.setPaymentMethod(Payment.PaymentMethod.UPI);
		testPayment.setOtp("123456");
		testPayment.setOtpExpiry(LocalDateTime.now().plusMinutes(5));
		testPayment.setCreatedAt(LocalDateTime.now());

		completedPayment = new Payment();
		completedPayment.setId(1L);
		completedPayment.setTransactionId("TXN123456789012");
		completedPayment.setUserId(1L);
		completedPayment.setRechargeId(1L);
		completedPayment.setAmount(199.0);
		completedPayment.setMobileNumber("9876543210");
		completedPayment.setStatus(Payment.PaymentStatus.SUCCESS);
		completedPayment.setPaymentMethod(Payment.PaymentMethod.UPI);
		completedPayment.setCreatedAt(LocalDateTime.now());
		completedPayment.setUpdatedAt(LocalDateTime.now());
	}

	private PaymentDtos.PaymentRequest buildPaymentRequest(Long userId, Long rechargeId, Double amount, String method) {
		PaymentDtos.PaymentRequest req = new PaymentDtos.PaymentRequest();
		req.setUserId(userId);
		req.setRechargeId(rechargeId);
		req.setAmount(amount);
		req.setMobileNumber("9876543210");
		req.setPaymentMethod(method);
		return req;
	}

	// ═══════════════════════════════════════════════════════════════════
	// INITIATE PAYMENT TESTS (5 tests)
	// ═══════════════════════════════════════════════════════════════════

	@Test
	@DisplayName("initiatePayment: success — creates PENDING payment with OTP")
	void testInitiatePayment_success() {
		PaymentDtos.PaymentRequest req = buildPaymentRequest(1L, 1L, 199.0, "UPI");
		when(paymentRepository.findByRechargeId(1L)).thenReturn(Optional.empty());
		when(paymentRepository.save(any())).thenReturn(testPayment);

		PaymentDtos.OtpResponse r = paymentService.initiatePayment(req);

		assertNotNull(r);
		assertNotNull(r.getTransactionId());
		assertTrue(r.getMessage().contains("OTP sent"));
		assertEquals("9876543210", r.getOtpSentTo());
		verify(paymentRepository).save(any(Payment.class));
	}

	@Test
	@DisplayName("initiatePayment: already processed → throws RuntimeException")
	void testInitiatePayment_alreadyProcessed_throws() {
		PaymentDtos.PaymentRequest req = buildPaymentRequest(1L, 1L, 199.0, "UPI");
		when(paymentRepository.findByRechargeId(1L)).thenReturn(Optional.of(testPayment));

		assertThrows(RuntimeException.class, () -> paymentService.initiatePayment(req));
		verify(paymentRepository, never()).save(any());
	}

	@Test
	@DisplayName("initiatePayment: invalid payment method → throws RuntimeException")
	void testInitiatePayment_invalidMethod_throws() {
		PaymentDtos.PaymentRequest req = buildPaymentRequest(1L, 2L, 299.0, "CRYPTO");
		when(paymentRepository.findByRechargeId(2L)).thenReturn(Optional.empty());

		assertThrows(RuntimeException.class, () -> paymentService.initiatePayment(req));
	}

	@Test
	@DisplayName("initiatePayment: CREDIT_CARD method → success")
	void testInitiatePayment_creditCard() {
		PaymentDtos.PaymentRequest req = buildPaymentRequest(1L, 3L, 499.0, "CREDIT_CARD");
		Payment ccPayment = new Payment();
		ccPayment.setId(2L);
		ccPayment.setTransactionId("TXNCC12345");
		ccPayment.setUserId(1L);
		ccPayment.setRechargeId(3L);
		ccPayment.setAmount(499.0);
		ccPayment.setMobileNumber("9876543210");
		ccPayment.setStatus(Payment.PaymentStatus.PENDING);
		ccPayment.setPaymentMethod(Payment.PaymentMethod.CREDIT_CARD);
		ccPayment.setOtp("654321");
		ccPayment.setOtpExpiry(LocalDateTime.now().plusMinutes(5));
		when(paymentRepository.findByRechargeId(3L)).thenReturn(Optional.empty());
		when(paymentRepository.save(any())).thenReturn(ccPayment);

		PaymentDtos.OtpResponse r = paymentService.initiatePayment(req);

		assertNotNull(r);
		assertTrue(r.getMessage().contains("OTP sent"));
	}

	@Test
	@DisplayName("initiatePayment: RabbitMQ down → still returns OTP response")
	void testInitiatePayment_rabbitDown_success() {
		PaymentDtos.PaymentRequest req = buildPaymentRequest(1L, 5L, 599.0, "WALLET");
		Payment p = new Payment();
		p.setId(5L);
		p.setTransactionId("TXNWALLET");
		p.setUserId(1L);
		p.setRechargeId(5L);
		p.setAmount(599.0);
		p.setMobileNumber("9876543210");
		p.setStatus(Payment.PaymentStatus.PENDING);
		p.setPaymentMethod(Payment.PaymentMethod.WALLET);
		p.setOtp("111222");
		p.setOtpExpiry(LocalDateTime.now().plusMinutes(5));
		when(paymentRepository.findByRechargeId(5L)).thenReturn(Optional.empty());
		when(paymentRepository.save(any())).thenReturn(p);
		doThrow(new RuntimeException("RabbitMQ down")).when(rabbitTemplate)
				.convertAndSend(anyString(), anyString(), any(Object.class));

		PaymentDtos.OtpResponse r = paymentService.initiatePayment(req);

		assertNotNull(r);
	}

	// ═══════════════════════════════════════════════════════════════════
	// VERIFY OTP TESTS (5 tests)
	// ═══════════════════════════════════════════════════════════════════

	@Test
	@DisplayName("verifyOtp: valid OTP → completes payment as SUCCESS")
	void testVerifyOtp_success() {
		when(paymentRepository.findById(1L)).thenReturn(Optional.of(testPayment));
		when(paymentRepository.save(any())).thenReturn(completedPayment);

		PaymentDtos.OtpVerifyRequest otpReq = new PaymentDtos.OtpVerifyRequest(1L, "123456");
		PaymentDtos.PaymentResponse r = paymentService.verifyOtpAndCompletePayment(otpReq);

		assertNotNull(r);
		assertEquals(199.0, r.getAmount());
		assertEquals("SUCCESS", r.getStatus());
		assertEquals("UPI", r.getPaymentMethod());
	}

	@Test
	@DisplayName("verifyOtp: invalid OTP → throws RuntimeException")
	void testVerifyOtp_invalidOtp_throws() {
		when(paymentRepository.findById(1L)).thenReturn(Optional.of(testPayment));

		PaymentDtos.OtpVerifyRequest otpReq = new PaymentDtos.OtpVerifyRequest(1L, "000000");
		assertThrows(RuntimeException.class, () -> paymentService.verifyOtpAndCompletePayment(otpReq));
	}

	@Test
	@DisplayName("verifyOtp: expired OTP → throws and sets FAILED status")
	void testVerifyOtp_expiredOtp_throws() {
		testPayment.setOtpExpiry(LocalDateTime.now().minusMinutes(1));
		when(paymentRepository.findById(1L)).thenReturn(Optional.of(testPayment));
		when(paymentRepository.save(any())).thenReturn(testPayment);

		PaymentDtos.OtpVerifyRequest otpReq = new PaymentDtos.OtpVerifyRequest(1L, "123456");
		assertThrows(RuntimeException.class, () -> paymentService.verifyOtpAndCompletePayment(otpReq));
	}

	@Test
	@DisplayName("verifyOtp: not in PENDING state → throws RuntimeException")
	void testVerifyOtp_notPending_throws() {
		testPayment.setStatus(Payment.PaymentStatus.SUCCESS);
		when(paymentRepository.findById(1L)).thenReturn(Optional.of(testPayment));

		PaymentDtos.OtpVerifyRequest otpReq = new PaymentDtos.OtpVerifyRequest(1L, "123456");
		assertThrows(RuntimeException.class, () -> paymentService.verifyOtpAndCompletePayment(otpReq));
	}

	@Test
	@DisplayName("verifyOtp: payment not found → throws RuntimeException")
	void testVerifyOtp_paymentNotFound_throws() {
		when(paymentRepository.findById(99L)).thenReturn(Optional.empty());

		PaymentDtos.OtpVerifyRequest otpReq = new PaymentDtos.OtpVerifyRequest(99L, "123456");
		assertThrows(RuntimeException.class, () -> paymentService.verifyOtpAndCompletePayment(otpReq));
	}

	// ═══════════════════════════════════════════════════════════════════
	// QUERY TESTS (8 tests)
	// ═══════════════════════════════════════════════════════════════════

	@Test
	@DisplayName("getByUser: returns list of payments")
	void testGetByUser_returnsList() {
		completedPayment.setMobileNumber("9876543210");
		when(paymentRepository.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(completedPayment));

		List<PaymentDtos.PaymentResponse> r = paymentService.getByUser(1L);

		assertEquals(1, r.size());
		assertEquals("TXN123456789012", r.get(0).getTransactionId());
	}

	@Test
	@DisplayName("getByUser: empty list for non-existent user")
	void testGetByUser_emptyList() {
		when(paymentRepository.findByUserIdOrderByCreatedAtDesc(99L)).thenReturn(List.of());
		assertEquals(0, paymentService.getByUser(99L).size());
	}

	@Test
	@DisplayName("getByTransactionId: found → returns payment")
	void testGetByTransactionId_success() {
		when(paymentRepository.findByTransactionId("TXN123456789012")).thenReturn(Optional.of(completedPayment));

		PaymentDtos.PaymentResponse r = paymentService.getByTransactionId("TXN123456789012");

		assertEquals("UPI", r.getPaymentMethod());
		assertEquals(199.0, r.getAmount());
	}

	@Test
	@DisplayName("getByTransactionId: not found → throws")
	void testGetByTransactionId_notFound_throws() {
		when(paymentRepository.findByTransactionId("INVALID")).thenReturn(Optional.empty());
		assertThrows(RuntimeException.class, () -> paymentService.getByTransactionId("INVALID"));
	}

	@Test
	@DisplayName("getByRechargeId: found → returns payment")
	void testGetByRechargeId_success() {
		when(paymentRepository.findByRechargeId(1L)).thenReturn(Optional.of(completedPayment));

		PaymentDtos.PaymentResponse r = paymentService.getByRechargeId(1L);

		assertEquals(1L, r.getRechargeId());
		assertEquals("SUCCESS", r.getStatus());
	}

	@Test
	@DisplayName("getByRechargeId: not found → throws")
	void testGetByRechargeId_notFound_throws() {
		when(paymentRepository.findByRechargeId(99L)).thenReturn(Optional.empty());
		assertThrows(RuntimeException.class, () -> paymentService.getByRechargeId(99L));
	}

	@Test
	@DisplayName("getByStatus: SUCCESS → returns matching payments")
	void testGetByStatus_success() {
		when(paymentRepository.findByStatusOrderByCreatedAtDesc(Payment.PaymentStatus.SUCCESS))
				.thenReturn(List.of(completedPayment));

		List<PaymentDtos.PaymentResponse> r = paymentService.getByStatus("SUCCESS");

		assertEquals(1, r.size());
		assertEquals("SUCCESS", r.get(0).getStatus());
	}

	@Test
	@DisplayName("getByStatus: invalid status → throws")
	void testGetByStatus_invalidStatus_throws() {
		assertThrows(RuntimeException.class, () -> paymentService.getByStatus("INVALID_STATUS"));
	}

	// ═══════════════════════════════════════════════════════════════════
	// METHOD FILTER, DELETE, REVENUE, COUNT TESTS (7 tests)
	// ═══════════════════════════════════════════════════════════════════

	@Test
	@DisplayName("getByMethod: UPI → returns matching payments")
	void testGetByMethod_success() {
		when(paymentRepository.findByPaymentMethodOrderByCreatedAtDesc(Payment.PaymentMethod.UPI))
				.thenReturn(List.of(completedPayment));

		List<PaymentDtos.PaymentResponse> r = paymentService.getByMethod("UPI");

		assertEquals(1, r.size());
	}

	@Test
	@DisplayName("getByMethod: invalid method → throws")
	void testGetByMethod_invalidMethod_throws() {
		assertThrows(RuntimeException.class, () -> paymentService.getByMethod("BITCOIN"));
	}

	@Test
	@DisplayName("getAll: returns all payments ordered by date")
	void testGetAll() {
		when(paymentRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(completedPayment));

		List<PaymentDtos.PaymentResponse> r = paymentService.getAll();

		assertEquals(1, r.size());
	}

	@Test
	@DisplayName("deletePayment: existing → deleted successfully")
	void testDeletePayment_success() {
		when(paymentRepository.findById(1L)).thenReturn(Optional.of(testPayment));

		String result = paymentService.deletePayment(1L);

		assertEquals("Payment deleted successfully", result);
		verify(paymentRepository).delete(testPayment);
	}

	@Test
	@DisplayName("deletePayment: not found → throws")
	void testDeletePayment_notFound_throws() {
		when(paymentRepository.findById(99L)).thenReturn(Optional.empty());
		assertThrows(RuntimeException.class, () -> paymentService.deletePayment(99L));
	}

	@Test
	@DisplayName("getRevenueStats: returns correct stats")
	void testGetRevenueStats() {
		when(paymentRepository.count()).thenReturn(100L);
		when(paymentRepository.sumRevenueBySuccessStatus()).thenReturn(25000.0);
		when(paymentRepository.countByStatus(Payment.PaymentStatus.SUCCESS)).thenReturn(80L);
		when(paymentRepository.countByStatus(Payment.PaymentStatus.FAILED)).thenReturn(15L);
		when(paymentRepository.countByStatus(Payment.PaymentStatus.PENDING)).thenReturn(5L);

		PaymentDtos.RevenueResponse r = paymentService.getRevenueStats();

		assertEquals(100L, r.getTotalTransactions());
		assertEquals(25000.0, r.getTotalRevenue());
		assertEquals(80L, r.getSuccessCount());
		assertEquals(15L, r.getFailedCount());
		assertEquals(5L, r.getPendingCount());
	}

	@Test
	@DisplayName("getCount: returns total payment count")
	void testGetCount() {
		when(paymentRepository.count()).thenReturn(42L);
		assertEquals(42L, paymentService.getCount());
	}
}
