package com.lpu.payment_service.repository;

import com.lpu.payment_service.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<Payment> findByTransactionId(String transactionId);

    Optional<Payment> findByRechargeId(Long rechargeId);

    List<Payment> findByStatusOrderByCreatedAtDesc(Payment.PaymentStatus status);

    List<Payment> findByPaymentMethodOrderByCreatedAtDesc(Payment.PaymentMethod method);

    long countByStatus(Payment.PaymentStatus status);

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.status = 'SUCCESS'")
    double sumRevenueBySuccessStatus();

    List<Payment> findAllByOrderByCreatedAtDesc();
}
