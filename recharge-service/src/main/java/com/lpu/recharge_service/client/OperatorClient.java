package com.lpu.recharge_service.client;

import com.lpu.recharge_service.dto.RechargeDtos;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "operator-service")
public interface OperatorClient {

    @GetMapping("/api/operators/plans/{planId}")
    RechargeDtos.OperatorApiResponse getPlanById(@PathVariable Long planId);
}
