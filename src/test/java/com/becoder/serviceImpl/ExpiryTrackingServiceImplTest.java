package com.becoder.serviceImpl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.becoder.dto.ExpiryBatchResponse;
import com.becoder.entity.Medicine;
import com.becoder.entity.MedicineBatch;
import com.becoder.repository.MedicineBatchRepository;
import com.becoder.service.CurrentUserService;

@ExtendWith(MockitoExtension.class)
class ExpiryTrackingServiceImplTest {

	@Mock
	private MedicineBatchRepository batchRepository;

	@Mock
	private CurrentUserService currentUserService;

	@InjectMocks
	private ExpiryTrackingServiceImpl expiryTrackingService;

	@Test
	void getExpiredBatches_ShouldReturnExpiredBatchesSuccessfully() {

		LocalDate today = LocalDate.now();

		Medicine medicine = new Medicine();
		medicine.setId(101L);
		medicine.setName("Paracetamol");
		medicine.setGenericName("Acetaminophen");
		medicine.setBrand("ABC Pharma");

		MedicineBatch batch = new MedicineBatch();
		batch.setId(1L);
		batch.setMedicine(medicine);
		batch.setBatchNumber("EXP-2026-001");
		batch.setManufacturingDate(today.minusMonths(12));
		batch.setExpiryDate(today.minusDays(5));
		batch.setQuantity(20);
		batch.setPurchasePrice(new BigDecimal("10.00"));
		batch.setSellingPrice(new BigDecimal("15.00"));

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findExpiredBatches(today, 1L)).thenReturn(List.of(batch));

		List<ExpiryBatchResponse> result = expiryTrackingService.getExpiredBatches();

		assertEquals(1, result.size());

		ExpiryBatchResponse response = result.get(0);

		assertEquals(1L, response.getBatchId());
		assertEquals(101L, response.getMedicineId());
		assertEquals("Paracetamol", response.getMedicineName());
		assertEquals("Acetaminophen", response.getGenericName());
		assertEquals("ABC Pharma", response.getBrand());
		assertEquals("EXP-2026-001", response.getBatchNumber());

		assertEquals(today.minusDays(5), response.getExpiryDate());
		assertEquals(20, response.getQuantity());

		assertEquals(new BigDecimal("10.00"), response.getPurchasePrice());
		assertEquals(new BigDecimal("15.00"), response.getSellingPrice());

		assertEquals(-5, response.getDaysUntilExpiry());
		assertEquals("EXPIRED", response.getExpiryStatus());

		verify(currentUserService).getCurrentPharmacyId();
		verify(batchRepository).findExpiredBatches(today, 1L);
	}

	@Test
	void getExpiringSoonBatches_ShouldReturnBatchesWithinSpecifiedDateRange() {

		LocalDate today = LocalDate.now();
		int days = 30;

		Medicine medicine = new Medicine();
		medicine.setId(101L);
		medicine.setName("Paracetamol");
		medicine.setGenericName("Acetaminophen");
		medicine.setBrand("ABC Pharma");

		MedicineBatch batch = new MedicineBatch();
		batch.setId(2L);
		batch.setMedicine(medicine);
		batch.setBatchNumber("EXP-2026-002");
		batch.setManufacturingDate(today.minusMonths(6));
		batch.setExpiryDate(today.plusDays(15));
		batch.setQuantity(50);
		batch.setPurchasePrice(new BigDecimal("20.00"));
		batch.setSellingPrice(new BigDecimal("25.00"));

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findBatchesExpiringBetween(today, today.plusDays(days), 1L)).thenReturn(List.of(batch));

		List<ExpiryBatchResponse> result = expiryTrackingService.getExpiringSoonBatches(days);

		assertEquals(1, result.size());

		ExpiryBatchResponse response = result.get(0);

		assertEquals(2L, response.getBatchId());
		assertEquals("Paracetamol", response.getMedicineName());
		assertEquals("EXP-2026-002", response.getBatchNumber());

		assertEquals(today.plusDays(15), response.getExpiryDate());
		assertEquals(50, response.getQuantity());

		assertEquals(15, response.getDaysUntilExpiry());
		assertEquals("EXPIRING_SOON", response.getExpiryStatus());

		verify(currentUserService).getCurrentPharmacyId();

		verify(batchRepository).findBatchesExpiringBetween(today, today.plusDays(30), 1L);
	}

	@Test
	void getExpiringSoonBatches_ShouldRejectInvalidDays() {

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> expiryTrackingService.getExpiringSoonBatches(0));

		assertEquals("Days must be between 1 and 365", exception.getMessage());

		verify(currentUserService, never()).getCurrentPharmacyId();

		verify(batchRepository, never()).findBatchesExpiringBetween(any(LocalDate.class), any(LocalDate.class),
				anyLong());
	}

	@Test
	void getExpiringSoonBatches_ShouldRejectDaysGreaterThan365() {

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> expiryTrackingService.getExpiringSoonBatches(366));

		assertEquals("Days must be between 1 and 365", exception.getMessage());

		verify(currentUserService, never()).getCurrentPharmacyId();

		verify(batchRepository, never()).findBatchesExpiringBetween(any(LocalDate.class), any(LocalDate.class),
				anyLong());
	}

	@Test
	void getExpiryReport_ShouldCombineExpiredAndExpiringSoonBatches() {

		LocalDate today = LocalDate.now();

		Medicine medicine = new Medicine();
		medicine.setId(101L);
		medicine.setName("Paracetamol");
		medicine.setGenericName("Acetaminophen");
		medicine.setBrand("ABC Pharma");

		MedicineBatch expiredBatch = new MedicineBatch();
		expiredBatch.setId(1L);
		expiredBatch.setMedicine(medicine);
		expiredBatch.setBatchNumber("BATCH-EXPIRED");
		expiredBatch.setExpiryDate(today.minusDays(10));
		expiredBatch.setQuantity(10);
		expiredBatch.setPurchasePrice(new BigDecimal("10.00"));
		expiredBatch.setSellingPrice(new BigDecimal("15.00"));

		MedicineBatch expiringBatch = new MedicineBatch();
		expiringBatch.setId(2L);
		expiringBatch.setMedicine(medicine);
		expiringBatch.setBatchNumber("BATCH-EXPIRING");
		expiringBatch.setExpiryDate(today.plusDays(20));
		expiringBatch.setQuantity(25);
		expiringBatch.setPurchasePrice(new BigDecimal("20.00"));
		expiringBatch.setSellingPrice(new BigDecimal("25.00"));

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findExpiredBatches(today, 1L)).thenReturn(List.of(expiredBatch));

		when(batchRepository.findBatchesExpiringBetween(today, today.plusDays(90), 1L))
				.thenReturn(List.of(expiringBatch));

		List<ExpiryBatchResponse> result = expiryTrackingService.getExpiryReport();

		assertEquals(2, result.size());

		assertEquals(1L, result.get(0).getBatchId());
		assertEquals("BATCH-EXPIRED", result.get(0).getBatchNumber());
		assertEquals(-10, result.get(0).getDaysUntilExpiry());
		assertEquals("EXPIRED", result.get(0).getExpiryStatus());

		assertEquals(2L, result.get(1).getBatchId());
		assertEquals("BATCH-EXPIRING", result.get(1).getBatchNumber());
		assertEquals(20, result.get(1).getDaysUntilExpiry());
		assertEquals("EXPIRING_SOON", result.get(1).getExpiryStatus());

		verify(currentUserService).getCurrentPharmacyId();

		verify(batchRepository).findExpiredBatches(today, 1L);

		verify(batchRepository).findBatchesExpiringBetween(today, today.plusDays(90), 1L);
	}

	@Test
	void getExpiringSoonBatches_ShouldAssignSafeStatusWhenExpiryIsMoreThan30DaysAway() {

		LocalDate today = LocalDate.now();

		Medicine medicine = new Medicine();
		medicine.setId(101L);
		medicine.setName("Paracetamol");
		medicine.setGenericName("Acetaminophen");
		medicine.setBrand("ABC Pharma");

		MedicineBatch batch = new MedicineBatch();
		batch.setId(3L);
		batch.setMedicine(medicine);
		batch.setBatchNumber("BATCH-SAFE");
		batch.setExpiryDate(today.plusDays(60));
		batch.setQuantity(40);
		batch.setPurchasePrice(new BigDecimal("15.00"));
		batch.setSellingPrice(new BigDecimal("20.00"));

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findBatchesExpiringBetween(today, today.plusDays(90), 1L)).thenReturn(List.of(batch));

		List<ExpiryBatchResponse> result = expiryTrackingService.getExpiringSoonBatches(90);

		assertEquals(1, result.size());

		ExpiryBatchResponse response = result.get(0);

		assertEquals(60, response.getDaysUntilExpiry());
		assertEquals("SAFE", response.getExpiryStatus());

		verify(batchRepository).findBatchesExpiringBetween(today, today.plusDays(90), 1L);
	}

	@Test
	void getExpiryReport_ShouldReturnEmptyListWhenNoBatchesExist() {

		LocalDate today = LocalDate.now();

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findExpiredBatches(today, 1L)).thenReturn(List.of());

		when(batchRepository.findBatchesExpiringBetween(today, today.plusDays(90), 1L)).thenReturn(List.of());

		List<ExpiryBatchResponse> result = expiryTrackingService.getExpiryReport();

		assertNotNull(result);
		assertTrue(result.isEmpty());

		verify(batchRepository).findExpiredBatches(today, 1L);

		verify(batchRepository).findBatchesExpiringBetween(today, today.plusDays(90), 1L);
	}

	
	
}
