package com.lpu.recharge_service.service;

import com.lpu.recharge_service.client.OperatorClient;
import com.lpu.recharge_service.config.RabbitMQConfig;
import com.lpu.recharge_service.dto.RechargeDtos;
import com.lpu.recharge_service.entity.Recharge;
import com.lpu.recharge_service.messaging.NotificationEvent;
import com.lpu.recharge_service.repository.RechargeRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RechargeService {

    private final RechargeRepository rechargeRepository;
    private final OperatorClient operatorClient;
    private final RabbitTemplate rabbitTemplate;

    @CacheEvict(value = "rechargeHistory", key = "#req.userId")
    @CircuitBreaker(name = "operatorService", fallbackMethod = "rechargeServiceFallback")
    public RechargeDtos.RechargeResponse initiateRecharge(RechargeDtos.RechargeRequest req) {
        log.info("Recharge initiated for mobile: {} plan: {}", req.getMobileNumber(), req.getPlanId());

        RechargeDtos.OperatorApiResponse opResp = operatorClient.getPlanById(req.getPlanId());
        if (!opResp.isSuccess() || opResp.getData() == null) {
            throw new RuntimeException("Invalid plan selected. Plan ID: " + req.getPlanId());
        }

        RechargeDtos.PlanDetails plan = opResp.getData();
        log.info("Plan validated: {} Rs.{} for {} days", plan.getPlanName(), plan.getPrice(), plan.getValidityDays());

        Recharge r = new Recharge();
        r.setUserId(req.getUserId());
        r.setMobileNumber(req.getMobileNumber());
        r.setOperatorId(plan.getOperatorId());
        r.setOperatorName(plan.getOperatorName());
        r.setPlanId(plan.getId());
        r.setPlanName(plan.getPlanName());
        r.setAmount(plan.getPrice());
        r.setValidityDays(plan.getValidityDays());
        r.setPaymentMethod(req.getPaymentMethod());
        r.setStatus(Recharge.RechargeStatus.PENDING);

        Recharge saved = rechargeRepository.save(r);
        log.info("Recharge saved as PENDING. ID: {} - User must complete payment separately", saved.getId());

        try {
            String msg = String.format(
                    "OmniCharge: Recharge initiated for %s. Plan: %s (Rs.%.0f, %d days). "
                    + "Please complete payment to activate. Recharge ID: %d",
                    req.getMobileNumber(), plan.getPlanName(), plan.getPrice(),
                    plan.getValidityDays(), saved.getId());
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.NOTIFICATION_EXCHANGE,
                    RabbitMQConfig.NOTIFICATION_ROUTING_KEY,
                    new NotificationEvent(req.getUserId(), req.getMobileNumber(), msg, "SMS"));
            log.info("Recharge initiation notification sent via RabbitMQ");
        } catch (Exception e) {
            log.warn("Failed to send recharge notification: {}", e.getMessage());
        }

        return mapToResponse(saved);
    }

    public RechargeDtos.RechargeResponse rechargeServiceFallback(RechargeDtos.RechargeRequest req, Throwable t) {
        log.error("Circuit breaker open for operator-service. Reason: {}", t.getMessage());
        throw new RuntimeException(
                "Operator Service is currently unavailable. Please try again in a few minutes.");
    }

    public RechargeDtos.RechargeResponse updateRechargeStatus(Long rechargeId, String status) {
        Recharge r = rechargeRepository.findById(rechargeId)
                .orElseThrow(() -> new RuntimeException("Recharge not found with id: " + rechargeId));
        try {
            r.setStatus(Recharge.RechargeStatus.valueOf(status.toUpperCase()));
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Invalid status. Allowed: PENDING, SUCCESS, FAILED, CANCELLED");
        }
        Recharge saved = rechargeRepository.save(r);
        log.info("Recharge {} status updated to {}", rechargeId, status);
        return mapToResponse(saved);
    }

    public RechargeDtos.RechargeResponse cancelRecharge(Long id) {
        Recharge r = rechargeRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Recharge not found with id: " + id));
        if (r.getStatus() != Recharge.RechargeStatus.PENDING) {
            throw new RuntimeException("Only PENDING recharges can be cancelled. Current status: " + r.getStatus());
        }
        r.setStatus(Recharge.RechargeStatus.CANCELLED);
        Recharge saved = rechargeRepository.save(r);
        log.info("Recharge cancelled. ID: {}", id);
        return mapToResponse(saved);
    }

    @Cacheable(value = "rechargeHistory", key = "#userId")
    public List<RechargeDtos.RechargeResponse> getRechargeHistory(Long userId) {
        log.info("Cache MISS - fetching recharge history from DB for user: {}", userId);
        return rechargeRepository.findByUserIdOrderByRechargeDateDesc(userId)
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public List<RechargeDtos.RechargeResponse> getRechargesByMobile(String mobile) {
        return rechargeRepository.findByMobileNumberOrderByRechargeDateDesc(mobile)
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public RechargeDtos.RechargeResponse getRechargeById(Long id) {
        Recharge r = rechargeRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Recharge not found with id: " + id));
        return mapToResponse(r);
    }

    public List<RechargeDtos.RechargeResponse> getByStatus(String status) {
        Recharge.RechargeStatus rechargeStatus;
        try {
            rechargeStatus = Recharge.RechargeStatus.valueOf(status.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Invalid status. Allowed: PENDING, SUCCESS, FAILED, CANCELLED");
        }
        return rechargeRepository.findByStatusOrderByRechargeDateDesc(rechargeStatus)
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public List<RechargeDtos.RechargeResponse> getByOperator(String operatorName) {
        return rechargeRepository.findByOperatorNameContainingIgnoreCaseOrderByRechargeDateDesc(operatorName)
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public List<RechargeDtos.RechargeResponse> getRecent() {
        return rechargeRepository.findTop10ByOrderByRechargeDateDesc()
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public List<RechargeDtos.RechargeResponse> getAll() {
        return rechargeRepository.findAllByOrderByRechargeDateDesc()
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public String deleteRecharge(Long id) {
        Recharge r = rechargeRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Recharge not found with id: " + id));
        rechargeRepository.delete(r);
        log.info("Recharge deleted. ID: {}", id);
        return "Recharge deleted successfully";
    }

    public long getCount() {
        return rechargeRepository.count();
    }

    public RechargeDtos.RevenueResponse getRevenueStats() {
        long total = rechargeRepository.count();
        double revenue = rechargeRepository.sumRevenueBySuccessStatus();
        long success = rechargeRepository.countByStatus(Recharge.RechargeStatus.SUCCESS);
        long failed = rechargeRepository.countByStatus(Recharge.RechargeStatus.FAILED);
        long pending = rechargeRepository.countByStatus(Recharge.RechargeStatus.PENDING);
        return new RechargeDtos.RevenueResponse(total, revenue, success, failed, pending);
    }

    private RechargeDtos.RechargeResponse mapToResponse(Recharge r) {
        return new RechargeDtos.RechargeResponse(
                r.getId(), r.getUserId(), r.getMobileNumber(), r.getOperatorName(),
                r.getPlanName(), r.getAmount(), r.getValidityDays(), r.getPaymentMethod(),
                r.getStatus().name(),
                r.getRechargeDate() != null ? r.getRechargeDate().toString() : "");
    }
}
