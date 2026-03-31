package com.lpu.recharge_service.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@Entity
@Table(name = "recharges")
public class Recharge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false, length = 15)
    private String mobileNumber;

    @Column(nullable = false)
    private Long operatorId;

    @Column(nullable = false)
    private String operatorName;

    @Column(nullable = false)
    private Long planId;

    @Column(nullable = false)
    private String planName;

    @Column(nullable = false)
    private Double amount;

    @Column(nullable = false)
    private Integer validityDays;

    @Column(nullable = false)
    private String paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RechargeStatus status;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime rechargeDate;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    public enum RechargeStatus {
        PENDING, SUCCESS, FAILED, CANCELLED
    }
}
