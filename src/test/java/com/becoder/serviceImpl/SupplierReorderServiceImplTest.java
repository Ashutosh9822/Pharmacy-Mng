package com.becoder.serviceImpl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.becoder.dto.SupplierReorderResponse;
import com.becoder.repository.MedicineBatchRepository;
import com.becoder.service.CurrentUserService;

@ExtendWith(MockitoExtension.class)
class SupplierReorderServiceImplTest {

	@Mock
	private MedicineBatchRepository batchRepository;

	@Mock
	private CurrentUserService currentUserService;

	@InjectMocks
	private SupplierReorderServiceImpl supplierReorderService;

	@BeforeEach
	void setUp() {
//		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);
	}

	@Test
	void getReorderRecommendations_ShouldReturnRecommendationsSuccessfully() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		Object[] row = { 10L, "ABC Pharma", 20L, "Paracetamol", "Acetaminophen", "PharmaBrand", 5, "500.00" };

		when(batchRepository.findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class), eq(1L)))
				.thenReturn(List.<Object[]>of(row));

		List<SupplierReorderResponse> responses = supplierReorderService.getReorderRecommendations(10, 50);

		assertNotNull(responses);
		assertEquals(1, responses.size());

		SupplierReorderResponse response = responses.get(0);

		assertEquals(10L, response.getSupplierId());
		assertEquals("ABC Pharma", response.getSupplierName());

		assertEquals(20L, response.getMedicineId());
		assertEquals("Paracetamol", response.getMedicineName());
		assertEquals("Acetaminophen", response.getGenericName());
		assertEquals("PharmaBrand", response.getBrand());

		assertEquals(5, response.getTotalAvailableStock());
		assertEquals(10, response.getLowStockThreshold());
		assertEquals(50, response.getTargetStock());

		assertEquals(45, response.getSuggestedReorderQuantity());

		assertEquals(new BigDecimal("100.00"), response.getWeightedAveragePurchasePrice());

		assertEquals(new BigDecimal("4500.00"), response.getEstimatedReorderCost());

		assertEquals("HIGH", response.getReorderPriority());

		verify(currentUserService, times(1)).getCurrentPharmacyId();

		verify(batchRepository, times(1)).findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class), eq(1L));
	}

	@Test
	void getReorderRecommendations_ShouldSkipMedicinesAboveLowStockThreshold() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		Object[] row = { 10L, "ABC Pharma", 20L, "Paracetamol", "Acetaminophen", "PharmaBrand", 15, "1500.00" };

		when(batchRepository.findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class), eq(1L)))
				.thenReturn(List.<Object[]>of(row));

		List<SupplierReorderResponse> responses = supplierReorderService.getReorderRecommendations(10, 50);

		assertNotNull(responses);
		assertTrue(responses.isEmpty());

		verify(batchRepository, times(1)).findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class), eq(1L));
	}

	@Test
	void getReorderRecommendations_ShouldIncludeMedicinesAtLowStockThreshold() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		Object[] row = { 10L, "ABC Pharma", 20L, "Paracetamol", "Acetaminophen", "PharmaBrand", 10, "1000.00" };

		when(batchRepository.findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class), eq(1L)))
				.thenReturn(List.<Object[]>of(row));

		List<SupplierReorderResponse> responses = supplierReorderService.getReorderRecommendations(10, 50);

		assertNotNull(responses);
		assertEquals(1, responses.size());

		SupplierReorderResponse response = responses.get(0);

		assertEquals(10, response.getTotalAvailableStock());
		assertEquals(10, response.getLowStockThreshold());
		assertEquals(40, response.getSuggestedReorderQuantity());
		assertEquals("HIGH", response.getReorderPriority());
	}

	@Test
	void getReorderRecommendations_ShouldCalculateWeightedAveragePurchasePriceCorrectly() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		Object[] row = { 10L, "ABC Pharma", 20L, "Paracetamol", "Acetaminophen", "PharmaBrand", 3, "100.00" };

		when(batchRepository.findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class), eq(1L)))
				.thenReturn(List.<Object[]>of(row));

		List<SupplierReorderResponse> responses = supplierReorderService.getReorderRecommendations(5, 20);

		assertEquals(1, responses.size());

		SupplierReorderResponse response = responses.get(0);

		assertEquals(new java.math.BigDecimal("33.33"), response.getWeightedAveragePurchasePrice());

		assertEquals(new java.math.BigDecimal("566.61"), response.getEstimatedReorderCost());
	}

	@Test
	void getReorderRecommendations_ShouldCalculateSuggestedQuantityAndCostCorrectly() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		Object[] row = { 10L, "ABC Pharma", 20L, "Paracetamol", "Acetaminophen", "PharmaBrand", 8, "800.00" };

		when(batchRepository.findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class), eq(1L)))
				.thenReturn(List.<Object[]>of(row));

		List<SupplierReorderResponse> responses = supplierReorderService.getReorderRecommendations(10, 50);

		assertEquals(1, responses.size());

		SupplierReorderResponse response = responses.get(0);

		assertEquals(42, response.getSuggestedReorderQuantity());

		assertEquals(new java.math.BigDecimal("100.00"), response.getWeightedAveragePurchasePrice());

		assertEquals(new java.math.BigDecimal("4200.00"), response.getEstimatedReorderCost());
	}

	@Test
	void getReorderRecommendations_ShouldAssignCriticalPriorityWhenStockIsZero() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		Object[] row = { 10L, "ABC Pharma", 20L, "Paracetamol", "Acetaminophen", "PharmaBrand", 0, "0.00" };

		when(batchRepository.findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class), eq(1L)))
				.thenReturn(List.<Object[]>of(row));

		List<SupplierReorderResponse> responses = supplierReorderService.getReorderRecommendations(10, 50);

		assertEquals(1, responses.size());

		SupplierReorderResponse response = responses.get(0);

		assertEquals(0, response.getTotalAvailableStock());
		assertEquals(50, response.getSuggestedReorderQuantity());

		assertEquals(BigDecimal.ZERO, response.getWeightedAveragePurchasePrice());

		assertEquals(new BigDecimal("0.00"), response.getEstimatedReorderCost());

		assertEquals("CRITICAL", response.getReorderPriority());
	}

	@Test
	void getReorderRecommendations_ShouldAssignHighPriorityWhenStockIsGreaterThanZero() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		Object[] row = { 10L, "ABC Pharma", 20L, "Paracetamol", "Acetaminophen", "PharmaBrand", 5, "500.00" };

		when(batchRepository.findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class), eq(1L)))
				.thenReturn(List.<Object[]>of(row));

		List<SupplierReorderResponse> responses = supplierReorderService.getReorderRecommendations(10, 50);

		assertEquals(1, responses.size());

		SupplierReorderResponse response = responses.get(0);

		assertEquals(5, response.getTotalAvailableStock());
		assertEquals("HIGH", response.getReorderPriority());
	}

	@Test
	void getReorderRecommendations_ShouldHandleNullTotalPurchaseValue() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		Object[] row = { 10L, "ABC Pharma", 20L, "Paracetamol", "Acetaminophen", "PharmaBrand", 5, null };

		when(batchRepository.findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class), eq(1L)))
				.thenReturn(List.<Object[]>of(row));

		List<SupplierReorderResponse> responses = supplierReorderService.getReorderRecommendations(10, 50);

		assertEquals(1, responses.size());

		SupplierReorderResponse response = responses.get(0);

		assertEquals(BigDecimal.ZERO.setScale(2), response.getWeightedAveragePurchasePrice());

		assertEquals(new BigDecimal("0.00"), response.getEstimatedReorderCost());

		assertEquals(45, response.getSuggestedReorderQuantity());
		assertEquals("HIGH", response.getReorderPriority());
	}

	@Test
	void getReorderRecommendations_ShouldAvoidDivisionByZeroWhenStockIsZero() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		Object[] row = { 10L, "ABC Pharma", 20L, "Paracetamol", "Acetaminophen", "PharmaBrand", 0, "500.00" };

		when(batchRepository.findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class), eq(1L)))
				.thenReturn(List.<Object[]>of(row));

		List<SupplierReorderResponse> responses = supplierReorderService.getReorderRecommendations(10, 50);

		assertEquals(1, responses.size());

		SupplierReorderResponse response = responses.get(0);

		assertEquals(0, response.getTotalAvailableStock());
		assertEquals(50, response.getSuggestedReorderQuantity());

		assertEquals(BigDecimal.ZERO, response.getWeightedAveragePurchasePrice());

		assertEquals(new BigDecimal("0.00"), response.getEstimatedReorderCost());

		assertEquals("CRITICAL", response.getReorderPriority());
	}

	@Test
	void getReorderRecommendations_ShouldRejectNegativeLowStockThreshold() {

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> supplierReorderService.getReorderRecommendations(-1, 50));

		assertEquals("Low-stock threshold cannot be negative", exception.getMessage());

		verify(currentUserService, never()).getCurrentPharmacyId();

		verify(batchRepository, never()).findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class),
				anyLong());
	}

	@Test
	void getReorderRecommendations_ShouldRejectTargetStockLessThanOne() {

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> supplierReorderService.getReorderRecommendations(10, 0));

		assertEquals("Target stock must be at least 1", exception.getMessage());

		verify(currentUserService, never()).getCurrentPharmacyId();

		verify(batchRepository, never()).findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class),
				anyLong());
	}

	@Test
	void getReorderRecommendations_ShouldRejectTargetStockEqualToLowStockThreshold() {

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> supplierReorderService.getReorderRecommendations(10, 10));

		assertEquals("Target stock must exceed the low-stock threshold", exception.getMessage());

		verify(currentUserService, never()).getCurrentPharmacyId();

		verify(batchRepository, never()).findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class),
				anyLong());
	}

	@Test
	void getReorderRecommendations_ShouldRejectTargetStockBelowLowStockThreshold() {

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> supplierReorderService.getReorderRecommendations(10, 5));

		assertEquals("Target stock must exceed the low-stock threshold", exception.getMessage());

		verify(currentUserService, never()).getCurrentPharmacyId();

		verify(batchRepository, never()).findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class),
				anyLong());
	}

	@Test
	void getReorderRecommendationsBySupplier_ShouldReturnOnlyRequestedSupplierRecommendations() {

		Object[] supplierOneRow = { 10L, "ABC Pharma", 20L, "Paracetamol", "Acetaminophen", "PharmaBrand", 5,
				"500.00" };

		Object[] supplierTwoRow = { 11L, "XYZ Pharma", 21L, "Cetirizine", "Cetirizine", "HealthBrand", 3, "300.00" };

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class), eq(1L)))
				.thenReturn(List.of(supplierOneRow, supplierTwoRow));

		List<SupplierReorderResponse> result = supplierReorderService.getReorderRecommendationsBySupplier(10L, 10, 50);

		assertEquals(1, result.size());

		assertEquals(10L, result.get(0).getSupplierId());
		assertEquals("ABC Pharma", result.get(0).getSupplierName());
		assertEquals(20L, result.get(0).getMedicineId());
		assertEquals("Paracetamol", result.get(0).getMedicineName());

		verify(currentUserService).getCurrentPharmacyId();

		verify(batchRepository).findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class), eq(1L));
	}

	@Test
	void getReorderRecommendationsBySupplier_ShouldReturnEmptyListWhenSupplierHasNoMatchingRecommendations() {

		Object[] supplierRow = { 10L, "ABC Pharma", 20L, "Paracetamol", "Acetaminophen", "PharmaBrand", 5, "500.00" };

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class), eq(1L)))
				.thenReturn(java.util.Collections.singletonList(supplierRow));

		List<SupplierReorderResponse> result = supplierReorderService.getReorderRecommendationsBySupplier(99L, 10, 50);

		assertNotNull(result);
		assertTrue(result.isEmpty());

		verify(currentUserService).getCurrentPharmacyId();

		verify(batchRepository).findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class), eq(1L));
	}

	@Test
	void getReorderRecommendationsBySupplier_ShouldRejectNullSupplierId() {

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> supplierReorderService.getReorderRecommendationsBySupplier(null, 10, 50));

		assertEquals("Supplier ID must be a positive number", exception.getMessage());

		verify(currentUserService, never()).getCurrentPharmacyId();

		verify(batchRepository, never()).findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class),
				anyLong());
	}

	@Test
	void getReorderRecommendationsBySupplier_ShouldRejectZeroSupplierId() {

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> supplierReorderService.getReorderRecommendationsBySupplier(0L, 10, 50));

		assertEquals("Supplier ID must be a positive number", exception.getMessage());

		verify(currentUserService, never()).getCurrentPharmacyId();

		verify(batchRepository, never()).findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class),
				anyLong());
	}

	@Test
	void getReorderRecommendationsBySupplier_ShouldRejectNegativeSupplierId() {

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> supplierReorderService.getReorderRecommendationsBySupplier(-5L, 10, 50));

		assertEquals("Supplier ID must be a positive number", exception.getMessage());

		verify(currentUserService, never()).getCurrentPharmacyId();

		verify(batchRepository, never()).findUsableStockBySupplierAndMedicine(any(java.time.LocalDate.class),
				anyLong());
	}
	
	

}