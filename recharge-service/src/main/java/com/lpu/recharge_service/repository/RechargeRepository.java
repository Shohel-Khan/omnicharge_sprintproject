package com.lpu.recharge_service.repository;

import com.lpu.recharge_service.entity.Recharge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RechargeRepository extends JpaRepository<Recharge, Long> {

    List<Recharge> findByUserIdOrderByRechargeDateDesc(Long userId);

    List<Recharge> findByMobileNumberOrderByRechargeDateDesc(String mobileNumber);

    List<Recharge> findByStatusOrderByRechargeDateDesc(Recharge.RechargeStatus status);

    List<Recharge> findByOperatorNameContainingIgnoreCaseOrderByRechargeDateDesc(String operatorName);

    List<Recharge> findTop10ByOrderByRechargeDateDesc();

    long countByStatus(Recharge.RechargeStatus status);

    @Query("SELECT COALESCE(SUM(r.amount), 0) FROM Recharge r WHERE r.status = 'SUCCESS'")
    double sumRevenueBySuccessStatus();

    List<Recharge> findAllByOrderByRechargeDateDesc();
}
