package com.lpu.operator_service.repository;

import com.lpu.operator_service.entity.Operator;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OperatorRepository extends JpaRepository<Operator, Long> {

    List<Operator> findByActiveTrue();

    List<Operator> findByNameContainingIgnoreCase(String name);

    long countByActiveTrue();
}
