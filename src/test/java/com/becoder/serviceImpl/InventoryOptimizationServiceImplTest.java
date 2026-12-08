package com.becoder.serviceImpl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.becoder.entity.Medicine;
import com.becoder.repository.MedicineBatchRepository;
import com.becoder.repository.MedicineRepository;
import com.becoder.service.CurrentUserService;

@ExtendWith(MockitoExtension.class)
class InventoryOptimizationServiceImplTest {

	@Mock
	private MedicineBatchRepository batchRepository;

	@Mock
	private MedicineRepository medicineRepository;

	@Mock
	private CurrentUserService currentUserService;

	@InjectMocks
	private InventoryOptimizationServiceImpl inventoryOptimizationService;

	@Test
	void getInventoryReport_ShouldReturnInventoryReportSuccessfully() {

		Medicine medicine1 = new Medicine();
		medicine1.setId(101L);
		medicine1.setName("Paracetamol");
		medicine1.setGenericName("Acetaminophen");
		medicine1.setBrand("PharmaBrand");

		Medicine medicine2 = new Medicine();
		medicine2.setId(102L);
		medicine2.setName("Cetirizine");
		medicine2.setGenericName("Cetirizine");
		medicine2.setBrand("HealthBrand");

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findUsableStockByMedicine(any(java.time.LocalDate.class), eq(1L)))
				.thenReturn(List.of(new Object[] { 101L, 5 }, new Object[] { 102L, 25 }));

		when(medicineRepository.findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L))
				.thenReturn(List.of(medicine1, medicine2));

		List<com.becoder.dto.InventoryOptimizationResponse> result = inventoryOptimizationService.getInventoryReport(10,
				50);

		assertNotNull(result);
		assertEquals(2, result.size());

		assertEquals(101L, result.get(0).getMedicineId());
		assertEquals("Paracetamol", result.get(0).getMedicineName());
		assertEquals("Acetaminophen", result.get(0).getGenericName());
		assertEquals("PharmaBrand", result.get(0).getBrand());
		assertEquals(5, result.get(0).getTotalAvailableStock());
		assertEquals(45, result.get(0).getSuggestedReorderQuantity());
		assertEquals("LOW_STOCK", result.get(0).getStockStatus());

		assertEquals(102L, result.get(1).getMedicineId());
		assertEquals("Cetirizine", result.get(1).getMedicineName());
		assertEquals(25, result.get(1).getTotalAvailableStock());
		assertEquals(25, result.get(1).getSuggestedReorderQuantity());
		assertEquals("SUFFICIENT_STOCK", result.get(1).getStockStatus());

		verify(currentUserService).getCurrentPharmacyId();

		verify(batchRepository).findUsableStockByMedicine(any(java.time.LocalDate.class), eq(1L));

		verify(medicineRepository).findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L);
	}

	@Test
	void getInventoryReport_ShouldAssignZeroStockWhenNoUsableBatchExists() {

		Medicine medicine = new Medicine();
		medicine.setId(101L);
		medicine.setName("Paracetamol");
		medicine.setGenericName("Acetaminophen");
		medicine.setBrand("PharmaBrand");

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findUsableStockByMedicine(any(java.time.LocalDate.class), eq(1L))).thenReturn(List.of());

		when(medicineRepository.findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L)).thenReturn(List.of(medicine));

		List<com.becoder.dto.InventoryOptimizationResponse> result = inventoryOptimizationService.getInventoryReport(10,
				50);

		assertNotNull(result);
		assertEquals(1, result.size());

		assertEquals(101L, result.get(0).getMedicineId());
		assertEquals(0, result.get(0).getTotalAvailableStock());
		assertEquals(50, result.get(0).getSuggestedReorderQuantity());
		assertEquals("LOW_STOCK", result.get(0).getStockStatus());
	}

	@Test
	void getInventoryReport_ShouldCalculateSuggestedReorderQuantityCorrectly() {

		Medicine medicine = new Medicine();
		medicine.setId(101L);
		medicine.setName("Paracetamol");

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findUsableStockByMedicine(any(java.time.LocalDate.class), eq(1L)))
				.thenReturn(java.util.Collections.singletonList(new Object[] { 101L, 20 }));

		when(medicineRepository.findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L)).thenReturn(List.of(medicine));

		List<com.becoder.dto.InventoryOptimizationResponse> result = inventoryOptimizationService.getInventoryReport(10,
				50);

		assertEquals(1, result.size());

		assertEquals(20, result.get(0).getTotalAvailableStock());
		assertEquals(50, result.get(0).getTargetStock());
		assertEquals(30, result.get(0).getSuggestedReorderQuantity());
		assertEquals("SUFFICIENT_STOCK", result.get(0).getStockStatus());
	}

	@Test
	void getLowStockMedicines_ShouldReturnOnlyLowStockMedicines() {

		Medicine medicine1 = new Medicine();
		medicine1.setId(101L);
		medicine1.setName("Paracetamol");

		Medicine medicine2 = new Medicine();
		medicine2.setId(102L);
		medicine2.setName("Cetirizine");

		Medicine medicine3 = new Medicine();
		medicine3.setId(103L);
		medicine3.setName("Azithromycin");

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findUsableStockByMedicine(any(java.time.LocalDate.class), eq(1L)))
				.thenReturn(List.of(new Object[] { 101L, 5 }, new Object[] { 102L, 10 }, new Object[] { 103L, 25 }));

		when(medicineRepository.findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L))
				.thenReturn(List.of(medicine1, medicine2, medicine3));

		List<com.becoder.dto.InventoryOptimizationResponse> result = inventoryOptimizationService
				.getLowStockMedicines(10, 50);

		assertNotNull(result);
		assertEquals(2, result.size());

		assertEquals(101L, result.get(0).getMedicineId());
		assertEquals("LOW_STOCK", result.get(0).getStockStatus());

		assertEquals(102L, result.get(1).getMedicineId());
		assertEquals("LOW_STOCK", result.get(1).getStockStatus());

//		verify(inventoryOptimizationService, never()).getLowStockMedicines(10, 50);
	}

	@Test
	void getLowStockMedicines_ShouldReturnEmptyListWhenAllMedicinesHaveSufficientStock() {

		Medicine medicine1 = new Medicine();
		medicine1.setId(101L);
		medicine1.setName("Paracetamol");

		Medicine medicine2 = new Medicine();
		medicine2.setId(102L);
		medicine2.setName("Cetirizine");

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findUsableStockByMedicine(any(java.time.LocalDate.class), eq(1L)))
				.thenReturn(List.of(new Object[] { 101L, 20 }, new Object[] { 102L, 35 }));

		when(medicineRepository.findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L))
				.thenReturn(List.of(medicine1, medicine2));

		List<com.becoder.dto.InventoryOptimizationResponse> result = inventoryOptimizationService
				.getLowStockMedicines(10, 50);

		assertNotNull(result);
		assertTrue(result.isEmpty());
	}

	@Test
	void getInventoryReport_ShouldRejectNegativeLowStockThreshold() {

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> inventoryOptimizationService.getInventoryReport(-1, 50));

		assertEquals("Low-stock threshold cannot be negative", exception.getMessage());

		verify(currentUserService, never()).getCurrentPharmacyId();

		verify(batchRepository, never()).findUsableStockByMedicine(any(java.time.LocalDate.class), anyLong());

		verify(medicineRepository, never()).findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(anyLong());
	}

	@Test
	void getInventoryReport_ShouldRejectTargetStockLessThanOne() {

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> inventoryOptimizationService.getInventoryReport(10, 0));

		assertEquals("Target stock must be at least 1", exception.getMessage());

		verify(currentUserService, never()).getCurrentPharmacyId();

		verify(batchRepository, never()).findUsableStockByMedicine(any(java.time.LocalDate.class), anyLong());

		verify(medicineRepository, never()).findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(anyLong());
	}

	@Test
	void getInventoryReport_ShouldRejectTargetStockEqualToLowStockThreshold() {

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> inventoryOptimizationService.getInventoryReport(10, 10));

		assertEquals("Target stock must be greater than the low-stock threshold", exception.getMessage());

		verify(currentUserService, never()).getCurrentPharmacyId();

		verify(batchRepository, never()).findUsableStockByMedicine(any(java.time.LocalDate.class), anyLong());

		verify(medicineRepository, never()).findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(anyLong());
	}
	
	

}
