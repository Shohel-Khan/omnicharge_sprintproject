package com.lpu.operator_service.service;

import com.lpu.operator_service.dto.OperatorDtos;
import com.lpu.operator_service.entity.Operator;
import com.lpu.operator_service.entity.RechargePlan;
import com.lpu.operator_service.repository.OperatorRepository;
import com.lpu.operator_service.repository.RechargePlanRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.*;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OperatorService {

    private final OperatorRepository operatorRepository;
    private final RechargePlanRepository rechargePlanRepository;

    @Cacheable(value = "operators", key = "'allActive'")
    public List<OperatorDtos.OperatorResponse> getAllOperators() {
        log.info("Cache MISS - fetching operators from DB");
        return operatorRepository.findByActiveTrue().stream()
                .map(o -> new OperatorDtos.OperatorResponse(o.getId(), o.getName(), o.getCode(), o.isActive()))
                .collect(Collectors.toList());
    }

    public OperatorDtos.OperatorResponse getOperatorById(Long id) {
        Operator op = operatorRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Operator not found with id: " + id));
        return new OperatorDtos.OperatorResponse(op.getId(), op.getName(), op.getCode(), op.isActive());
    }

    @Cacheable(value = "operatorPlans", key = "#id")
    public List<OperatorDtos.PlanResponse> getPlansByOperator(Long id) {
        log.info("Cache MISS - fetching plans from DB for operator: {}", id);
        Operator op = operatorRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Operator not found with id: " + id));
        return rechargePlanRepository.findByOperatorIdAndActiveTrue(id).stream()
                .map(p -> new OperatorDtos.PlanResponse(p.getId(), op.getId(), op.getName(),
                        p.getPlanName(), p.getPrice(), p.getValidityDays(), p.getDescription()))
                .collect(Collectors.toList());
    }

    @Cacheable(value = "operatorPlans", key = "'plan_' + #planId")
    public OperatorDtos.PlanResponse getPlanById(Long planId) {
        log.info("Cache MISS - fetching plan from DB: {}", planId);
        RechargePlan p = rechargePlanRepository.findById(planId)
                .orElseThrow(() -> new RuntimeException("Plan not found with id: " + planId));
        return new OperatorDtos.PlanResponse(p.getId(), p.getOperator().getId(), p.getOperator().getName(),
                p.getPlanName(), p.getPrice(), p.getValidityDays(), p.getDescription());
    }

    public List<OperatorDtos.PlanResponse> getAllPlans() {
        return rechargePlanRepository.findByActiveTrue().stream()
                .map(p -> new OperatorDtos.PlanResponse(p.getId(), p.getOperator().getId(),
                        p.getOperator().getName(), p.getPlanName(), p.getPrice(),
                        p.getValidityDays(), p.getDescription()))
                .collect(Collectors.toList());
    }

    @CacheEvict(value = "operators", allEntries = true)
    public OperatorDtos.OperatorResponse addOperator(String name, String code) {
        log.info("Adding operator: {}", name);
        Operator op = new Operator();
        op.setName(name);
        op.setCode(code);
        op.setActive(true);
        Operator saved = operatorRepository.save(op);
        log.info("Operator added. ID: {}", saved.getId());
        return new OperatorDtos.OperatorResponse(saved.getId(), saved.getName(), saved.getCode(), saved.isActive());
    }

    @Caching(evict = {
            @CacheEvict(value = "operatorPlans", key = "#opId"),
            @CacheEvict(value = "operatorPlans", allEntries = true)
    })
    public OperatorDtos.PlanResponse addPlan(Long opId, String planName, Double price,
                                             Integer validityDays, String desc) {
        log.info("Adding plan {} for operator: {}", planName, opId);
        Operator op = operatorRepository.findById(opId)
                .orElseThrow(() -> new RuntimeException("Operator not found"));
        RechargePlan p = new RechargePlan();
        p.setOperator(op);
        p.setPlanName(planName);
        p.setPrice(price);
        p.setValidityDays(validityDays);
        p.setDescription(desc);
        p.setActive(true);
        RechargePlan saved = rechargePlanRepository.save(p);
        return new OperatorDtos.PlanResponse(saved.getId(), op.getId(), op.getName(),
                saved.getPlanName(), saved.getPrice(), saved.getValidityDays(), saved.getDescription());
    }

    @CacheEvict(value = "operatorPlans", allEntries = true)
    public OperatorDtos.PlanResponse updatePlan(Long planId, Double price, Integer validityDays) {
        log.info("Updating plan: {}", planId);
        RechargePlan p = rechargePlanRepository.findById(planId)
                .orElseThrow(() -> new RuntimeException("Plan not found with id: " + planId));
        p.setPrice(price);
        p.setValidityDays(validityDays);
        RechargePlan saved = rechargePlanRepository.save(p);
        return new OperatorDtos.PlanResponse(saved.getId(), saved.getOperator().getId(),
                saved.getOperator().getName(), saved.getPlanName(), saved.getPrice(),
                saved.getValidityDays(), saved.getDescription());
    }

    @Caching(evict = {
            @CacheEvict(value = "operators", allEntries = true),
            @CacheEvict(value = "operatorPlans", allEntries = true)
    })
    public String deactivateOperator(Long id) {
        log.info("Deactivating operator: {}", id);
        Operator op = operatorRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Operator not found with id: " + id));
        op.setActive(false);
        operatorRepository.save(op);
        return "Operator deactivated successfully";
    }

    @CacheEvict(value = "operators", allEntries = true)
    public OperatorDtos.OperatorResponse activateOperator(Long id) {
        log.info("Activating operator: {}", id);
        Operator op = operatorRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Operator not found with id: " + id));
        op.setActive(true);
        Operator saved = operatorRepository.save(op);
        return new OperatorDtos.OperatorResponse(saved.getId(), saved.getName(), saved.getCode(), saved.isActive());
    }

    @CacheEvict(value = "operators", allEntries = true)
    public OperatorDtos.OperatorResponse updateOperator(Long id, String name, String code) {
        Operator op = operatorRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Operator not found with id: " + id));
        op.setName(name);
        op.setCode(code);
        Operator saved = operatorRepository.save(op);
        log.info("Operator updated. ID: {}", saved.getId());
        return new OperatorDtos.OperatorResponse(saved.getId(), saved.getName(), saved.getCode(), saved.isActive());
    }

    @CacheEvict(value = "operators", allEntries = true)
    public String deleteOperator(Long id) {
        Operator op = operatorRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Operator not found with id: " + id));
        operatorRepository.delete(op);
        log.info("Operator deleted. ID: {}", id);
        return "Operator deleted successfully";
    }

    @CacheEvict(value = "operatorPlans", allEntries = true)
    public String deletePlan(Long planId) {
        RechargePlan p = rechargePlanRepository.findById(planId)
                .orElseThrow(() -> new RuntimeException("Plan not found with id: " + planId));
        rechargePlanRepository.delete(p);
        log.info("Plan deleted. ID: {}", planId);
        return "Plan deleted successfully";
    }

    public List<OperatorDtos.OperatorResponse> searchOperators(String name) {
        return operatorRepository.findByNameContainingIgnoreCase(name).stream()
                .map(o -> new OperatorDtos.OperatorResponse(o.getId(), o.getName(), o.getCode(), o.isActive()))
                .collect(Collectors.toList());
    }

    public long getOperatorCount() {
        return operatorRepository.countByActiveTrue();
    }
}
