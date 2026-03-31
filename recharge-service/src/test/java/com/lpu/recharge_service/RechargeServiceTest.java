package com.lpu.recharge_service;

import com.lpu.recharge_service.client.OperatorClient;
import com.lpu.recharge_service.dto.RechargeDtos;
import com.lpu.recharge_service.entity.Recharge;
import com.lpu.recharge_service.messaging.NotificationEvent;
import com.lpu.recharge_service.repository.RechargeRepository;
import com.lpu.recharge_service.service.RechargeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class RechargeServiceTest {

    @Mock private RechargeRepository rechargeRepository;
    @Mock private OperatorClient operatorClient;
    @Mock private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private RechargeService rechargeService;

    private Recharge pendingRecharge;
    private Recharge successRecharge;
    private RechargeDtos.OperatorApiResponse opResp;

    @BeforeEach
    void setUp() {
        RechargeDtos.PlanDetails plan = new RechargeDtos.PlanDetails();
        plan.setId(1L);
        plan.setOperatorId(1L);
        plan.setOperatorName("Jio");
        plan.setPlanName("Unlimited 84");
        plan.setPrice(299.0);
        plan.setValidityDays(84);

        opResp = new RechargeDtos.OperatorApiResponse();
        opResp.setSuccess(true);
        opResp.setData(plan);

        pendingRecharge = new Recharge();
        pendingRecharge.setId(1L);
        pendingRecharge.setUserId(1L);
        pendingRecharge.setMobileNumber("9876543210");
        pendingRecharge.setOperatorId(1L);
        pendingRecharge.setOperatorName("Jio");
        pendingRecharge.setPlanId(1L);
        pendingRecharge.setPlanName("Unlimited 84");
        pendingRecharge.setAmount(299.0);
        pendingRecharge.setValidityDays(84);
        pendingRecharge.setPaymentMethod("UPI");
        pendingRecharge.setStatus(Recharge.RechargeStatus.PENDING);
        pendingRecharge.setRechargeDate(LocalDateTime.now());

        successRecharge = new Recharge();
        successRecharge.setId(2L);
        successRecharge.setUserId(1L);
        successRecharge.setMobileNumber("9876543210");
        successRecharge.setOperatorId(1L);
        successRecharge.setOperatorName("Jio");
        successRecharge.setPlanId(1L);
        successRecharge.setPlanName("Unlimited 84");
        successRecharge.setAmount(299.0);
        successRecharge.setValidityDays(84);
        successRecharge.setPaymentMethod("UPI");
        successRecharge.setStatus(Recharge.RechargeStatus.SUCCESS);
        successRecharge.setRechargeDate(LocalDateTime.now());
    }

    private RechargeDtos.RechargeRequest buildRequest(Long userId, String mobile, Long planId, String method) {
        RechargeDtos.RechargeRequest req = new RechargeDtos.RechargeRequest();
        req.setUserId(userId);
        req.setMobileNumber(mobile);
        req.setPlanId(planId);
        req.setPaymentMethod(method);
        return req;
    }

    // ═══════════════════════════════════════════════════════════════════
    // INITIATE RECHARGE TESTS (5 tests)
    // ═══════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("initiateRecharge: valid plan → creates PENDING recharge")
    void testInitiateRecharge_createsAsPending() {
        RechargeDtos.RechargeRequest req = buildRequest(1L, "9876543210", 1L, "UPI");
        when(operatorClient.getPlanById(1L)).thenReturn(opResp);
        when(rechargeRepository.save(any(Recharge.class))).thenReturn(pendingRecharge);
        doNothing().when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(NotificationEvent.class));

        RechargeDtos.RechargeResponse response = rechargeService.initiateRecharge(req);

        assertNotNull(response);
        assertEquals("9876543210", response.getMobileNumber());
        assertEquals(299.0, response.getAmount());
        assertEquals("PENDING", response.getStatus());
        assertEquals("Jio", response.getOperatorName());
        assertEquals("Unlimited 84", response.getPlanName());
        verify(operatorClient).getPlanById(1L);
        verify(rechargeRepository).save(any(Recharge.class));
    }

    @Test
    @DisplayName("initiateRecharge: invalid plan → throws RuntimeException")
    void testInitiateRecharge_invalidPlan() {
        RechargeDtos.RechargeRequest req = buildRequest(1L, "9876543210", 99L, "UPI");
        RechargeDtos.OperatorApiResponse failedOp = new RechargeDtos.OperatorApiResponse();
        failedOp.setSuccess(false);
        when(operatorClient.getPlanById(99L)).thenReturn(failedOp);

        assertThrows(RuntimeException.class, () -> rechargeService.initiateRecharge(req));
        verify(rechargeRepository, never()).save(any());
    }

    @Test
    @DisplayName("initiateRecharge: null plan data → throws RuntimeException")
    void testInitiateRecharge_nullPlanData() {
        RechargeDtos.RechargeRequest req = buildRequest(1L, "9876543210", 50L, "UPI");
        RechargeDtos.OperatorApiResponse resp = new RechargeDtos.OperatorApiResponse();
        resp.setSuccess(true);
        resp.setData(null);
        when(operatorClient.getPlanById(50L)).thenReturn(resp);

        assertThrows(RuntimeException.class, () -> rechargeService.initiateRecharge(req));
    }

    @Test
    @DisplayName("initiateRecharge: RabbitMQ down → recharge still succeeds")
    void testRabbitMQDown_rechargeStillSucceeds() {
        RechargeDtos.RechargeRequest req = buildRequest(1L, "9876543210", 1L, "UPI");
        when(operatorClient.getPlanById(1L)).thenReturn(opResp);
        when(rechargeRepository.save(any(Recharge.class))).thenReturn(pendingRecharge);
        doThrow(new RuntimeException("RabbitMQ connection refused"))
                .when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(NotificationEvent.class));

        RechargeDtos.RechargeResponse response = rechargeService.initiateRecharge(req);

        assertNotNull(response);
        assertEquals("PENDING", response.getStatus());
    }

    @Test
    @DisplayName("initiateRecharge: saves correct plan details from operator")
    void testInitiateRecharge_savesCorrectPlanDetails() {
        RechargeDtos.RechargeRequest req = buildRequest(2L, "8888888888", 1L, "CREDIT_CARD");
        when(operatorClient.getPlanById(1L)).thenReturn(opResp);
        when(rechargeRepository.save(any(Recharge.class))).thenReturn(pendingRecharge);

        RechargeDtos.RechargeResponse response = rechargeService.initiateRecharge(req);

        assertEquals(84, response.getValidityDays());
        assertEquals(299.0, response.getAmount());
    }

    // ═══════════════════════════════════════════════════════════════════
    // CANCEL RECHARGE TESTS (3 tests)
    // ═══════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("cancelRecharge: PENDING recharge → changes to CANCELLED")
    void testCancelRecharge_pendingToCancelled() {
        when(rechargeRepository.findById(1L)).thenReturn(Optional.of(pendingRecharge));
        Recharge cancelled = new Recharge();
        cancelled.setId(1L);
        cancelled.setStatus(Recharge.RechargeStatus.CANCELLED);
        cancelled.setMobileNumber("9876543210");
        cancelled.setRechargeDate(LocalDateTime.now());
        cancelled.setPaymentMethod("UPI");
        when(rechargeRepository.save(any(Recharge.class))).thenReturn(cancelled);

        RechargeDtos.RechargeResponse response = rechargeService.cancelRecharge(1L);

        assertEquals("CANCELLED", response.getStatus());
    }

    @Test
    @DisplayName("cancelRecharge: SUCCESS recharge → throws RuntimeException")
    void testCancelRecharge_nonPendingThrows() {
        pendingRecharge.setStatus(Recharge.RechargeStatus.SUCCESS);
        when(rechargeRepository.findById(1L)).thenReturn(Optional.of(pendingRecharge));

        assertThrows(RuntimeException.class, () -> rechargeService.cancelRecharge(1L));
    }

    @Test
    @DisplayName("cancelRecharge: not found → throws RuntimeException")
    void testCancelRecharge_notFound_throws() {
        when(rechargeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> rechargeService.cancelRecharge(99L));
    }

    // ═══════════════════════════════════════════════════════════════════
    // UPDATE STATUS TESTS (3 tests)
    // ═══════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("updateRechargeStatus: valid status → updates successfully")
    void testUpdateRechargeStatus_success() {
        when(rechargeRepository.findById(1L)).thenReturn(Optional.of(pendingRecharge));
        when(rechargeRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        RechargeDtos.RechargeResponse response = rechargeService.updateRechargeStatus(1L, "SUCCESS");

        assertEquals("SUCCESS", response.getStatus());
    }

    @Test
    @DisplayName("updateRechargeStatus: invalid status → throws RuntimeException")
    void testUpdateRechargeStatus_invalidStatus_throws() {
        when(rechargeRepository.findById(1L)).thenReturn(Optional.of(pendingRecharge));

        assertThrows(RuntimeException.class, () -> rechargeService.updateRechargeStatus(1L, "BOGUS"));
    }

    @Test
    @DisplayName("updateRechargeStatus: not found → throws RuntimeException")
    void testUpdateRechargeStatus_notFound_throws() {
        when(rechargeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> rechargeService.updateRechargeStatus(99L, "SUCCESS"));
    }

    // ═══════════════════════════════════════════════════════════════════
    // QUERY TESTS (8 tests)
    // ═══════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("getRechargeHistory: returns list for valid user")
    void testGetRechargeHistory() {
        when(rechargeRepository.findByUserIdOrderByRechargeDateDesc(1L))
                .thenReturn(List.of(pendingRecharge));

        List<RechargeDtos.RechargeResponse> history = rechargeService.getRechargeHistory(1L);

        assertEquals(1, history.size());
        assertEquals("9876543210", history.get(0).getMobileNumber());
    }

    @Test
    @DisplayName("getRechargeHistory: empty list for user with no history")
    void testGetRechargeHistory_empty() {
        when(rechargeRepository.findByUserIdOrderByRechargeDateDesc(99L))
                .thenReturn(List.of());
        assertEquals(0, rechargeService.getRechargeHistory(99L).size());
    }

    @Test
    @DisplayName("getRechargeById: existing ID → returns response")
    void testGetRechargeById() {
        when(rechargeRepository.findById(1L)).thenReturn(Optional.of(pendingRecharge));

        RechargeDtos.RechargeResponse response = rechargeService.getRechargeById(1L);

        assertEquals("PENDING", response.getStatus());
        assertEquals("Jio", response.getOperatorName());
    }

    @Test
    @DisplayName("getRechargeById: non-existent ID → throws RuntimeException")
    void testGetRechargeById_notFound() {
        when(rechargeRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> rechargeService.getRechargeById(99L));
    }

    @Test
    @DisplayName("getRechargesByMobile: returns matching recharges")
    void testGetRechargesByMobile() {
        when(rechargeRepository.findByMobileNumberOrderByRechargeDateDesc("9876543210"))
                .thenReturn(List.of(pendingRecharge));

        List<RechargeDtos.RechargeResponse> result = rechargeService.getRechargesByMobile("9876543210");

        assertEquals(1, result.size());
    }

    @Test
    @DisplayName("getByStatus: valid status → returns matching recharges")
    void testGetByStatus_success() {
        when(rechargeRepository.findByStatusOrderByRechargeDateDesc(Recharge.RechargeStatus.PENDING))
                .thenReturn(List.of(pendingRecharge));

        List<RechargeDtos.RechargeResponse> result = rechargeService.getByStatus("PENDING");

        assertEquals(1, result.size());
        assertEquals("PENDING", result.get(0).getStatus());
    }

    @Test
    @DisplayName("getByStatus: invalid status → throws RuntimeException")
    void testGetByStatus_invalidStatus_throws() {
        assertThrows(RuntimeException.class, () -> rechargeService.getByStatus("INVALID"));
    }

    @Test
    @DisplayName("getByOperator: returns matching recharges by operator name")
    void testGetByOperator() {
        when(rechargeRepository.findByOperatorNameContainingIgnoreCaseOrderByRechargeDateDesc("Jio"))
                .thenReturn(List.of(pendingRecharge));

        List<RechargeDtos.RechargeResponse> result = rechargeService.getByOperator("Jio");

        assertEquals(1, result.size());
        assertEquals("Jio", result.get(0).getOperatorName());
    }

    // ═══════════════════════════════════════════════════════════════════
    // ADMIN / UTILITY TESTS (6 tests)
    // ═══════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("getRecent: returns top 10 recharges")
    void testGetRecent() {
        when(rechargeRepository.findTop10ByOrderByRechargeDateDesc())
                .thenReturn(List.of(pendingRecharge, successRecharge));

        List<RechargeDtos.RechargeResponse> result = rechargeService.getRecent();

        assertEquals(2, result.size());
    }

    @Test
    @DisplayName("getAll: returns all recharges ordered by date")
    void testGetAll() {
        when(rechargeRepository.findAllByOrderByRechargeDateDesc())
                .thenReturn(List.of(pendingRecharge));

        List<RechargeDtos.RechargeResponse> result = rechargeService.getAll();

        assertEquals(1, result.size());
    }

    @Test
    @DisplayName("deleteRecharge: existing → deleted successfully")
    void testDeleteRecharge() {
        when(rechargeRepository.findById(1L)).thenReturn(Optional.of(pendingRecharge));

        String result = rechargeService.deleteRecharge(1L);

        assertEquals("Recharge deleted successfully", result);
        verify(rechargeRepository).delete(pendingRecharge);
    }

    @Test
    @DisplayName("deleteRecharge: not found → throws RuntimeException")
    void testDeleteRecharge_notFound() {
        when(rechargeRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> rechargeService.deleteRecharge(99L));
    }

    @Test
    @DisplayName("getCount: returns total recharge count")
    void testGetCount() {
        when(rechargeRepository.count()).thenReturn(150L);
        assertEquals(150L, rechargeService.getCount());
    }

    @Test
    @DisplayName("getRevenueStats: returns correct stats")
    void testGetRevenueStats() {
        when(rechargeRepository.count()).thenReturn(200L);
        when(rechargeRepository.sumRevenueBySuccessStatus()).thenReturn(50000.0);
        when(rechargeRepository.countByStatus(Recharge.RechargeStatus.SUCCESS)).thenReturn(160L);
        when(rechargeRepository.countByStatus(Recharge.RechargeStatus.FAILED)).thenReturn(20L);
        when(rechargeRepository.countByStatus(Recharge.RechargeStatus.PENDING)).thenReturn(20L);

        RechargeDtos.RevenueResponse r = rechargeService.getRevenueStats();

        assertEquals(200L, r.getTotalRecharges());
        assertEquals(50000.0, r.getTotalRevenue());
        assertEquals(160L, r.getSuccessCount());
        assertEquals(20L, r.getFailedCount());
        assertEquals(20L, r.getPendingCount());
    }
}
