package com.becoder.serviceImpl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.becoder.dto.DashboardSummaryResponse;
import com.becoder.repository.MedicineBatchRepository;
import com.becoder.repository.MedicineRepository;
import com.becoder.repository.SupplierRepository;
import com.becoder.service.CurrentUserService;
import com.becoder.service.ExpiryTrackingService;
import com.becoder.service.InventoryOptimizationService;
import com.becoder.service.SupplierReorderService;

@ExtendWith(MockitoExtension.class)
class DashboardServiceImplTest {

	@Mock
	private MedicineRepository medicineRepository;

	@Mock
	private SupplierRepository supplierRepository;

	@Mock
	private MedicineBatchRepository medicineBatchRepository;

	@Mock
	private ExpiryTrackingService expiryTrackingService;

	@Mock
	private InventoryOptimizationService inventoryOptimizationService;

	@Mock
	private SupplierReorderService supplierReorderService;

	@Mock
	private CurrentUserService currentUserService;

	@InjectMocks
	private DashboardServiceImpl dashboardService;

	@BeforeEach
	void setUp() {
		// No common stubbing here.
		// Each test will define only the stubbing it needs.
	}

	@Test
	void getDashboardSummary_ShouldReturnCorrectDashboardSummary() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L))
				.thenReturn(List.of(new com.becoder.entity.Medicine(), new com.becoder.entity.Medicine(),
						new com.becoder.entity.Medicine()));

		when(supplierRepository.findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L))
				.thenReturn(List.of(new com.becoder.entity.Supplier(), new com.becoder.entity.Supplier()));

		when(medicineBatchRepository.findUsableStockByMedicine(any(java.time.LocalDate.class), eq(1L))).thenReturn(
				List.of(new Object[] { 101L, 50L }, new Object[] { 102L, 30L }, new Object[] { 103L, 18L }));

		when(expiryTrackingService.getExpiredBatches()).thenReturn(
				List.of(new com.becoder.dto.ExpiryBatchResponse(), new com.becoder.dto.ExpiryBatchResponse()));

		when(expiryTrackingService.getExpiringSoonBatches(30))
				.thenReturn(List.of(new com.becoder.dto.ExpiryBatchResponse(),
						new com.becoder.dto.ExpiryBatchResponse(), new com.becoder.dto.ExpiryBatchResponse()));

		when(inventoryOptimizationService.getLowStockMedicines(10, 50))
				.thenReturn(List.of(new com.becoder.dto.InventoryOptimizationResponse(),
						new com.becoder.dto.InventoryOptimizationResponse()));

		when(supplierReorderService.getReorderRecommendations(10, 50))
				.thenReturn(List.of(new com.becoder.dto.SupplierReorderResponse(),
						new com.becoder.dto.SupplierReorderResponse(), new com.becoder.dto.SupplierReorderResponse()));

		DashboardSummaryResponse result = dashboardService.getDashboardSummary();

		assertNotNull(result);

		assertEquals(3L, result.getTotalActiveMedicines());
		assertEquals(2L, result.getTotalActiveSuppliers());
		assertEquals(98L, result.getTotalUsableStock());
		assertEquals(2L, result.getTotalExpiredBatches());
		assertEquals(3L, result.getTotalExpiringSoonBatches());
		assertEquals(2L, result.getTotalLowStockMedicines());
		assertEquals(3L, result.getTotalReorderRecommendations());

		verify(currentUserService).getCurrentPharmacyId();

		verify(medicineRepository).findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L);

		verify(supplierRepository).findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L);

		verify(medicineBatchRepository).findUsableStockByMedicine(any(java.time.LocalDate.class), eq(1L));

		verify(expiryTrackingService).getExpiredBatches();
		verify(expiryTrackingService).getExpiringSoonBatches(30);

		verify(inventoryOptimizationService).getLowStockMedicines(10, 50);

		verify(supplierReorderService).getReorderRecommendations(10, 50);
	}

	@Test
	void getDashboardSummary_ShouldReturnZeroWhenNoDataExists() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L)).thenReturn(List.of());

		when(supplierRepository.findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L)).thenReturn(List.of());

		when(medicineBatchRepository.findUsableStockByMedicine(any(java.time.LocalDate.class), eq(1L)))
				.thenReturn(List.of());

		when(expiryTrackingService.getExpiredBatches()).thenReturn(List.of());

		when(expiryTrackingService.getExpiringSoonBatches(30)).thenReturn(List.of());

		when(inventoryOptimizationService.getLowStockMedicines(10, 50)).thenReturn(List.of());

		when(supplierReorderService.getReorderRecommendations(10, 50)).thenReturn(List.of());

		DashboardSummaryResponse result = dashboardService.getDashboardSummary();

		assertNotNull(result);

		assertEquals(0L, result.getTotalActiveMedicines());
		assertEquals(0L, result.getTotalActiveSuppliers());
		assertEquals(0L, result.getTotalUsableStock());
		assertEquals(0L, result.getTotalExpiredBatches());
		assertEquals(0L, result.getTotalExpiringSoonBatches());
		assertEquals(0L, result.getTotalLowStockMedicines());
		assertEquals(0L, result.getTotalReorderRecommendations());
	}

	@Test
	void getDashboardSummary_ShouldIgnoreNullStockValues() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L)).thenReturn(List.of());

		when(supplierRepository.findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L)).thenReturn(List.of());

		when(medicineBatchRepository.findUsableStockByMedicine(any(java.time.LocalDate.class), eq(1L))).thenReturn(
				List.of(new Object[] { 101L, 50L }, new Object[] { 102L, null }, new Object[] { 103L, 30L }));

		when(expiryTrackingService.getExpiredBatches()).thenReturn(List.of());

		when(expiryTrackingService.getExpiringSoonBatches(30)).thenReturn(List.of());

		when(inventoryOptimizationService.getLowStockMedicines(10, 50)).thenReturn(List.of());

		when(supplierReorderService.getReorderRecommendations(10, 50)).thenReturn(List.of());

		DashboardSummaryResponse result = dashboardService.getDashboardSummary();

		assertEquals(80L, result.getTotalUsableStock());
	}

	@Test
	void getDashboardSummary_ShouldFetchDataForAuthenticatedPharmacy() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L)).thenReturn(List.of());

		when(supplierRepository.findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L)).thenReturn(List.of());

		when(medicineBatchRepository.findUsableStockByMedicine(any(java.time.LocalDate.class), eq(1L)))
				.thenReturn(List.of());

		when(expiryTrackingService.getExpiredBatches()).thenReturn(List.of());

		when(expiryTrackingService.getExpiringSoonBatches(30)).thenReturn(List.of());

		when(inventoryOptimizationService.getLowStockMedicines(10, 50)).thenReturn(List.of());

		when(supplierReorderService.getReorderRecommendations(10, 50)).thenReturn(List.of());

		dashboardService.getDashboardSummary();

		verify(currentUserService).getCurrentPharmacyId();

		verify(medicineRepository).findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L);

		verify(supplierRepository).findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L);

		verify(medicineBatchRepository).findUsableStockByMedicine(any(java.time.LocalDate.class), eq(1L));
	}

	@Test
	void getDashboardSummary_ShouldUseCorrectDefaultThresholds() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L)).thenReturn(List.of());

		when(supplierRepository.findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L)).thenReturn(List.of());

		when(medicineBatchRepository.findUsableStockByMedicine(any(java.time.LocalDate.class), eq(1L)))
				.thenReturn(List.of());

		when(expiryTrackingService.getExpiredBatches()).thenReturn(List.of());

		when(expiryTrackingService.getExpiringSoonBatches(30)).thenReturn(List.of());

		when(inventoryOptimizationService.getLowStockMedicines(10, 50)).thenReturn(List.of());

		when(supplierReorderService.getReorderRecommendations(10, 50)).thenReturn(List.of());

		dashboardService.getDashboardSummary();

		verify(expiryTrackingService).getExpiringSoonBatches(30);

		verify(inventoryOptimizationService).getLowStockMedicines(10, 50);

		verify(supplierReorderService).getReorderRecommendations(10, 50);
	}
	
	

}
