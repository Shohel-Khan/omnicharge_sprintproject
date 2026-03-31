package com.lpu.recharge_service.controller;

import com.lpu.recharge_service.dto.RechargeDtos;
import com.lpu.recharge_service.service.RechargeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/recharges")
@RequiredArgsConstructor
@Tag(name = "Recharge", description = "Mobile recharge operations. Recharge creates PENDING record, payment is handled separately.")
public class RechargeController {

    private final RechargeService rechargeService;

    @PostMapping("/initiate")
    @Operation(summary = "Initiate recharge - creates PENDING record, user must complete payment separately")
    public ResponseEntity<RechargeDtos.ApiResponse<RechargeDtos.RechargeResponse>> initiate(
            @Valid @RequestBody RechargeDtos.RechargeRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(RechargeDtos.ApiResponse.success("Recharge initiated. Complete payment to activate.",
                        rechargeService.initiateRecharge(req)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get single recharge by ID")
    public ResponseEntity<RechargeDtos.ApiResponse<RechargeDtos.RechargeResponse>> byId(@PathVariable Long id) {
        return ResponseEntity.ok(RechargeDtos.ApiResponse.success("Fetched", rechargeService.getRechargeById(id)));
    }

    @GetMapping("/user/{userId}")
    @Operation(summary = "Get recharge history by user (cached in Redis)")
    public ResponseEntity<RechargeDtos.ApiResponse<List<RechargeDtos.RechargeResponse>>> history(
            @PathVariable Long userId) {
        return ResponseEntity.ok(RechargeDtos.ApiResponse.success("Fetched", rechargeService.getRechargeHistory(userId)));
    }

    @GetMapping("/mobile/{mobile}")
    @Operation(summary = "Get recharges by mobile number")
    public ResponseEntity<RechargeDtos.ApiResponse<List<RechargeDtos.RechargeResponse>>> byMobile(
            @PathVariable String mobile) {
        return ResponseEntity.ok(RechargeDtos.ApiResponse.success("Fetched", rechargeService.getRechargesByMobile(mobile)));
    }

    @PutMapping("/{id}/cancel")
    @Operation(summary = "Cancel a PENDING recharge")
    public ResponseEntity<RechargeDtos.ApiResponse<RechargeDtos.RechargeResponse>> cancel(@PathVariable Long id) {
        return ResponseEntity.ok(RechargeDtos.ApiResponse.success("Recharge cancelled", rechargeService.cancelRecharge(id)));
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "Update recharge status (internal use after payment)")
    public ResponseEntity<RechargeDtos.ApiResponse<RechargeDtos.RechargeResponse>> updateStatus(
            @PathVariable Long id, @RequestParam String status) {
        return ResponseEntity.ok(RechargeDtos.ApiResponse.success("Status updated",
                rechargeService.updateRechargeStatus(id, status)));
    }

    @GetMapping("/status/{status}")
    @Operation(summary = "Filter recharges by status (PENDING, SUCCESS, FAILED, CANCELLED)")
    public ResponseEntity<RechargeDtos.ApiResponse<List<RechargeDtos.RechargeResponse>>> byStatus(
            @PathVariable String status) {
        return ResponseEntity.ok(RechargeDtos.ApiResponse.success("Fetched", rechargeService.getByStatus(status)));
    }

    @GetMapping("/operator/{operatorName}")
    @Operation(summary = "Filter recharges by operator name")
    public ResponseEntity<RechargeDtos.ApiResponse<List<RechargeDtos.RechargeResponse>>> byOperator(
            @PathVariable String operatorName) {
        return ResponseEntity.ok(RechargeDtos.ApiResponse.success("Fetched", rechargeService.getByOperator(operatorName)));
    }

    @GetMapping("/recent")
    @Operation(summary = "Get 10 most recent recharges")
    public ResponseEntity<RechargeDtos.ApiResponse<List<RechargeDtos.RechargeResponse>>> recent() {
        return ResponseEntity.ok(RechargeDtos.ApiResponse.success("Fetched", rechargeService.getRecent()));
    }

    @GetMapping
    @Operation(summary = "Get all recharges (admin)")
    public ResponseEntity<RechargeDtos.ApiResponse<List<RechargeDtos.RechargeResponse>>> getAll() {
        return ResponseEntity.ok(RechargeDtos.ApiResponse.success("Fetched", rechargeService.getAll()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a recharge record (admin)")
    public ResponseEntity<RechargeDtos.ApiResponse<String>> delete(@PathVariable Long id) {
        return ResponseEntity.ok(RechargeDtos.ApiResponse.success(rechargeService.deleteRecharge(id), null));
    }

    @GetMapping("/count")
    @Operation(summary = "Get total recharge count")
    public ResponseEntity<RechargeDtos.ApiResponse<Long>> count() {
        return ResponseEntity.ok(RechargeDtos.ApiResponse.success("Fetched", rechargeService.getCount()));
    }

    @GetMapping("/revenue")
    @Operation(summary = "Get recharge revenue statistics (admin)")
    public ResponseEntity<RechargeDtos.ApiResponse<RechargeDtos.RevenueResponse>> revenue() {
        return ResponseEntity.ok(RechargeDtos.ApiResponse.success("Fetched", rechargeService.getRevenueStats()));
    }
}
