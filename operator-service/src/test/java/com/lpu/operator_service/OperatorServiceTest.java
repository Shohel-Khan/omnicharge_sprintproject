package com.lpu.operator_service;

import com.lpu.operator_service.dto.OperatorDtos;
import com.lpu.operator_service.entity.Operator;
import com.lpu.operator_service.entity.RechargePlan;
import com.lpu.operator_service.repository.OperatorRepository;
import com.lpu.operator_service.repository.RechargePlanRepository;
import com.lpu.operator_service.service.OperatorService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class OperatorServiceTest {

    @Mock private OperatorRepository operatorRepository;
    @Mock private RechargePlanRepository rechargePlanRepository;

    @InjectMocks
    private OperatorService operatorService;

    private Operator jio;
    private Operator airtel;
    private RechargePlan jioPlan;
    private RechargePlan airtelPlan;

    @BeforeEach
    void setUp() {
        jio = new Operator();
        jio.setId(1L);
        jio.setName("Jio");
        jio.setCode("JIO");
        jio.setActive(true);

        airtel = new Operator();
        airtel.setId(2L);
        airtel.setName("Airtel");
        airtel.setCode("AIRTEL");
        airtel.setActive(true);

        jioPlan = new RechargePlan();
        jioPlan.setId(1L);
        jioPlan.setOperator(jio);
        jioPlan.setPlanName("Unlimited 84 Days");
        jioPlan.setPrice(299.0);
        jioPlan.setValidityDays(84);
        jioPlan.setDescription("Unlimited calls + 2GB/day");
        jioPlan.setActive(true);

        airtelPlan = new RechargePlan();
        airtelPlan.setId(2L);
        airtelPlan.setOperator(airtel);
        airtelPlan.setPlanName("Smart Recharge 28");
        airtelPlan.setPrice(199.0);
        airtelPlan.setValidityDays(28);
        airtelPlan.setDescription("1.5GB/day + 100 SMS");
        airtelPlan.setActive(true);
    }

    // ═══════════════════════════════════════════════════════════════════
    // OPERATOR CRUD TESTS (8 tests)
    // ═══════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("getAllOperators: returns active operators")
    void testGetAllOperators() {
        when(operatorRepository.findByActiveTrue()).thenReturn(List.of(jio, airtel));

        List<OperatorDtos.OperatorResponse> result = operatorService.getAllOperators();

        assertEquals(2, result.size());
        assertEquals("Jio", result.get(0).getName());
        assertEquals("Airtel", result.get(1).getName());
    }

    @Test
    @DisplayName("getAllOperators: no active operators → empty list")
    void testGetAllOperators_empty() {
        when(operatorRepository.findByActiveTrue()).thenReturn(List.of());
        assertEquals(0, operatorService.getAllOperators().size());
    }

    @Test
    @DisplayName("getOperatorById: existing ID → returns operator")
    void testGetOperatorById_success() {
        when(operatorRepository.findById(1L)).thenReturn(Optional.of(jio));

        OperatorDtos.OperatorResponse result = operatorService.getOperatorById(1L);

        assertEquals("Jio", result.getName());
        assertEquals("JIO", result.getCode());
        assertTrue(result.isActive());
    }

    @Test
    @DisplayName("getOperatorById: not found → throws RuntimeException")
    void testGetOperatorById_notFound_throws() {
        when(operatorRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> operatorService.getOperatorById(99L));
    }

    @Test
    @DisplayName("addOperator: saves and returns new operator")
    void testAddOperator() {
        when(operatorRepository.save(any(Operator.class))).thenReturn(jio);

        OperatorDtos.OperatorResponse result = operatorService.addOperator("Jio", "JIO");

        assertEquals("Jio", result.getName());
        assertTrue(result.isActive());
        verify(operatorRepository).save(any(Operator.class));
    }

    @Test
    @DisplayName("addOperator: sets active=true by default")
    void testAddOperator_defaultActive() {
        when(operatorRepository.save(any(Operator.class))).thenReturn(airtel);

        operatorService.addOperator("Airtel", "AIRTEL");

        ArgumentCaptor<Operator> captor = ArgumentCaptor.forClass(Operator.class);
        verify(operatorRepository).save(captor.capture());
        assertTrue(captor.getValue().isActive());
    }

    @Test
    @DisplayName("updateOperator: updates name and code")
    void testUpdateOperator() {
        when(operatorRepository.findById(1L)).thenReturn(Optional.of(jio));
        Operator updated = new Operator();
        updated.setId(1L);
        updated.setName("Jio Plus");
        updated.setCode("JIOPLUS");
        updated.setActive(true);
        when(operatorRepository.save(any())).thenReturn(updated);

        OperatorDtos.OperatorResponse result = operatorService.updateOperator(1L, "Jio Plus", "JIOPLUS");

        assertEquals("Jio Plus", result.getName());
        assertEquals("JIOPLUS", result.getCode());
    }

    @Test
    @DisplayName("deleteOperator: existing → deletes successfully")
    void testDeleteOperator() {
        when(operatorRepository.findById(1L)).thenReturn(Optional.of(jio));

        String result = operatorService.deleteOperator(1L);

        assertEquals("Operator deleted successfully", result);
        verify(operatorRepository).delete(jio);
    }

    // ═══════════════════════════════════════════════════════════════════
    // OPERATOR STATUS TESTS (3 tests)
    // ═══════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("deactivateOperator: sets active=false")
    void testDeactivateOperator() {
        when(operatorRepository.findById(1L)).thenReturn(Optional.of(jio));
        when(operatorRepository.save(any(Operator.class))).thenReturn(jio);

        String result = operatorService.deactivateOperator(1L);

        assertEquals("Operator deactivated successfully", result);
    }

    @Test
    @DisplayName("activateOperator: sets active=true")
    void testActivateOperator() {
        jio.setActive(false);
        when(operatorRepository.findById(1L)).thenReturn(Optional.of(jio));
        Operator activated = new Operator();
        activated.setId(1L);
        activated.setName("Jio");
        activated.setCode("JIO");
        activated.setActive(true);
        when(operatorRepository.save(any())).thenReturn(activated);

        OperatorDtos.OperatorResponse result = operatorService.activateOperator(1L);

        assertTrue(result.isActive());
    }

    @Test
    @DisplayName("deactivateOperator: not found → throws")
    void testDeactivateOperator_notFound_throws() {
        when(operatorRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> operatorService.deactivateOperator(99L));
    }

    // ═══════════════════════════════════════════════════════════════════
    // PLAN CRUD TESTS (8 tests)
    // ═══════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("getPlanById: existing → returns plan details")
    void testGetPlanById() {
        when(rechargePlanRepository.findById(1L)).thenReturn(Optional.of(jioPlan));

        OperatorDtos.PlanResponse result = operatorService.getPlanById(1L);

        assertEquals("Unlimited 84 Days", result.getPlanName());
        assertEquals(299.0, result.getPrice());
        assertEquals(84, result.getValidityDays());
        assertEquals("Jio", result.getOperatorName());
    }

    @Test
    @DisplayName("getPlanById: not found → throws RuntimeException")
    void testGetPlanById_notFound_throws() {
        when(rechargePlanRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> operatorService.getPlanById(99L));
    }

    @Test
    @DisplayName("getPlansByOperator: returns active plans")
    void testGetPlansByOperator() {
        when(operatorRepository.findById(1L)).thenReturn(Optional.of(jio));
        when(rechargePlanRepository.findByOperatorIdAndActiveTrue(1L)).thenReturn(List.of(jioPlan));

        List<OperatorDtos.PlanResponse> result = operatorService.getPlansByOperator(1L);

        assertEquals(1, result.size());
        assertEquals("Unlimited 84 Days", result.get(0).getPlanName());
    }

    @Test
    @DisplayName("getPlansByOperator: operator not found → throws")
    void testGetPlansByOperator_operatorNotFound_throws() {
        when(operatorRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> operatorService.getPlansByOperator(99L));
    }

    @Test
    @DisplayName("getAllPlans: returns all active plans")
    void testGetAllPlans() {
        when(rechargePlanRepository.findByActiveTrue()).thenReturn(List.of(jioPlan, airtelPlan));

        List<OperatorDtos.PlanResponse> result = operatorService.getAllPlans();

        assertEquals(2, result.size());
    }

    @Test
    @DisplayName("addPlan: creates plan for operator")
    void testAddPlan() {
        when(operatorRepository.findById(1L)).thenReturn(Optional.of(jio));
        when(rechargePlanRepository.save(any(RechargePlan.class))).thenReturn(jioPlan);

        OperatorDtos.PlanResponse result = operatorService.addPlan(1L, "Test Plan", 199.0, 28, "Test");

        assertNotNull(result);
        assertEquals("Jio", result.getOperatorName());
    }

    @Test
    @DisplayName("updatePlan: updates price and validity")
    void testUpdatePlan() {
        RechargePlan updated = new RechargePlan();
        updated.setId(1L);
        updated.setOperator(jio);
        updated.setPlanName("Unlimited 84 Days");
        updated.setPrice(349.0);
        updated.setValidityDays(90);
        updated.setDescription("Updated plan");
        when(rechargePlanRepository.findById(1L)).thenReturn(Optional.of(jioPlan));
        when(rechargePlanRepository.save(any())).thenReturn(updated);

        OperatorDtos.PlanResponse result = operatorService.updatePlan(1L, 349.0, 90);

        assertEquals(349.0, result.getPrice());
        assertEquals(90, result.getValidityDays());
    }

    @Test
    @DisplayName("deletePlan: existing → deleted successfully")
    void testDeletePlan() {
        when(rechargePlanRepository.findById(1L)).thenReturn(Optional.of(jioPlan));

        String result = operatorService.deletePlan(1L);

        assertEquals("Plan deleted successfully", result);
        verify(rechargePlanRepository).delete(jioPlan);
    }

    // ═══════════════════════════════════════════════════════════════════
    // SEARCH & UTILITY TESTS (4 tests)
    // ═══════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("searchOperators: finds by partial name")
    void testSearchOperators() {
        when(operatorRepository.findByNameContainingIgnoreCase("ji")).thenReturn(List.of(jio));

        List<OperatorDtos.OperatorResponse> result = operatorService.searchOperators("ji");

        assertEquals(1, result.size());
        assertEquals("Jio", result.get(0).getName());
    }

    @Test
    @DisplayName("searchOperators: no match → empty list")
    void testSearchOperators_noMatch() {
        when(operatorRepository.findByNameContainingIgnoreCase("xyz")).thenReturn(List.of());
        assertEquals(0, operatorService.searchOperators("xyz").size());
    }

    @Test
    @DisplayName("getOperatorCount: returns active count")
    void testGetOperatorCount() {
        when(operatorRepository.countByActiveTrue()).thenReturn(5L);
        assertEquals(5L, operatorService.getOperatorCount());
    }

    @Test
    @DisplayName("deletePlan: not found → throws RuntimeException")
    void testDeletePlan_notFound_throws() {
        when(rechargePlanRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> operatorService.deletePlan(99L));
    }
}
