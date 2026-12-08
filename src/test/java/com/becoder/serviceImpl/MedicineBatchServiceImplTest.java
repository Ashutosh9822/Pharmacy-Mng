package com.becoder.serviceImpl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import com.becoder.exception.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import java.util.Optional;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.becoder.dto.MedicineBatchRequest;
import com.becoder.dto.MedicineBatchResponse;
import com.becoder.entity.Medicine;
import com.becoder.entity.MedicineBatch;
import com.becoder.entity.Pharmacy;
import com.becoder.entity.Supplier;
import com.becoder.entity.User;
import com.becoder.repository.MedicineBatchRepository;
import com.becoder.repository.MedicineRepository;
import com.becoder.repository.SupplierRepository;
import com.becoder.service.CurrentUserService;

@ExtendWith(MockitoExtension.class)
class MedicineBatchServiceImplTest {

	@Mock
	private MedicineBatchRepository batchRepository;

	@Mock
	private MedicineRepository medicineRepository;

	@Mock
	private SupplierRepository supplierRepository;

	@Mock
	private CurrentUserService currentUserService;

	@InjectMocks
	private MedicineBatchServiceImpl batchService;

	private Pharmacy pharmacy;
	private User user;
	private Medicine medicine;
	private Supplier supplier;

	@BeforeEach
	void setUp() {

		pharmacy = new Pharmacy();
		pharmacy.setId(1L);
		pharmacy.setPharmacyName("Pharmacy A");
		pharmacy.setActive(true);

		user = new User();
		user.setId(10L);
		user.setFullName("Pharmacy Owner");
		user.setPharmacy(pharmacy);

		medicine = new Medicine();
		medicine.setId(20L);
		medicine.setName("Paracetamol");
		medicine.setActive(true);
		medicine.setDeleted(false);
		medicine.setPharmacy(pharmacy);

		supplier = new Supplier();
		supplier.setId(30L);
		supplier.setName("ABC Medical Distributors");
		supplier.setActive(true);
		supplier.setDeleted(false);
		supplier.setPharmacy(pharmacy);
	}

	@Test
	void createBatch_ShouldCreateBatchSuccessfully() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);
		when(currentUserService.getCurrentUser()).thenReturn(user);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L))
				.thenReturn(java.util.Optional.of(medicine));

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(30L, 1L))
				.thenReturn(java.util.Optional.of(supplier));

		when(batchRepository.existsByMedicine_IdAndBatchNumberIgnoreCaseAndPharmacy_IdAndIsDeletedFalse(20L,
				"BATCH-001", 1L)).thenReturn(false);

		MedicineBatchRequest request = new MedicineBatchRequest();

		request.setMedicineId(20L);
		request.setSupplierId(30L);
		request.setBatchNumber(" BATCH-001 ");
		request.setQuantity(100);
		request.setManufacturingDate(LocalDate.of(2026, 1, 1));
		request.setExpiryDate(LocalDate.of(2028, 1, 1));
		request.setPurchasePrice(new BigDecimal("10.00"));
		request.setSellingPrice(new BigDecimal("15.00"));

		when(batchRepository.save(any(MedicineBatch.class))).thenAnswer(invocation -> {

			MedicineBatch saved = invocation.getArgument(0);
			saved.setId(100L);

			return saved;
		});

		MedicineBatchResponse response = batchService.createBatch(request);

		assertNotNull(response);

		assertEquals(100L, response.getId());
		assertEquals(20L, response.getMedicineId());
		assertEquals("Paracetamol", response.getMedicineName());

		assertEquals(30L, response.getSupplierId());
		assertEquals("ABC Medical Distributors", response.getSupplierName());

		assertEquals("BATCH-001", response.getBatchNumber());
		assertEquals(100, response.getQuantity());

		assertEquals(LocalDate.of(2026, 1, 1), response.getManufacturingDate());
		assertEquals(LocalDate.of(2028, 1, 1), response.getExpiryDate());

		assertEquals(new BigDecimal("10.00"), response.getPurchasePrice());
		assertEquals(new BigDecimal("15.00"), response.getSellingPrice());

		assertFalse(response.isDeleted());

		verify(batchRepository, times(1)).save(any(MedicineBatch.class));
	}

	@Test
	void createBatch_ShouldThrowException_WhenBatchNumberAlreadyExists() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L)).thenReturn(Optional.of(medicine));

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(30L, 1L)).thenReturn(Optional.of(supplier));

		when(batchRepository.existsByMedicine_IdAndBatchNumberIgnoreCaseAndPharmacy_IdAndIsDeletedFalse(20L,
				"BATCH-001", 1L)).thenReturn(true);

		MedicineBatchRequest request = new MedicineBatchRequest();
		request.setMedicineId(20L);
		request.setSupplierId(30L);
		request.setBatchNumber("BATCH-001");
		request.setQuantity(100);
		request.setManufacturingDate(LocalDate.of(2026, 1, 1));
		request.setExpiryDate(LocalDate.of(2028, 1, 1));
		request.setPurchasePrice(new BigDecimal("10.00"));
		request.setSellingPrice(new BigDecimal("15.00"));

		assertThrows(DuplicateMedicineBatchException.class, () -> batchService.createBatch(request));

		verify(batchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void createBatch_ShouldThrowException_WhenMedicineDoesNotExist() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L)).thenReturn(Optional.empty());

		MedicineBatchRequest request = new MedicineBatchRequest();
		request.setMedicineId(20L);
		request.setSupplierId(30L);
		request.setBatchNumber("BATCH-002");
		request.setQuantity(100);
		request.setManufacturingDate(LocalDate.of(2026, 1, 1));
		request.setExpiryDate(LocalDate.of(2028, 1, 1));
		request.setPurchasePrice(new BigDecimal("10.00"));
		request.setSellingPrice(new BigDecimal("15.00"));

		assertThrows(MedicineNotFoundException.class, () -> batchService.createBatch(request));

		verify(supplierRepository, never()).findByIdAndPharmacy_IdAndIsDeletedFalse(anyLong(), anyLong());

		verify(batchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void createBatch_ShouldThrowException_WhenMedicineIsInactive() {

		medicine.setActive(false);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L)).thenReturn(Optional.of(medicine));

		MedicineBatchRequest request = new MedicineBatchRequest();
		request.setMedicineId(20L);
		request.setSupplierId(30L);
		request.setBatchNumber("BATCH-003");
		request.setQuantity(100);
		request.setManufacturingDate(LocalDate.of(2026, 1, 1));
		request.setExpiryDate(LocalDate.of(2028, 1, 1));
		request.setPurchasePrice(new BigDecimal("10.00"));
		request.setSellingPrice(new BigDecimal("15.00"));

		assertThrows(MedicineNotFoundException.class, () -> batchService.createBatch(request));

		verify(supplierRepository, never()).findByIdAndPharmacy_IdAndIsDeletedFalse(anyLong(), anyLong());

		verify(batchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void createBatch_ShouldThrowException_WhenSupplierDoesNotExist() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L)).thenReturn(Optional.of(medicine));

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(30L, 1L)).thenReturn(Optional.empty());

		MedicineBatchRequest request = new MedicineBatchRequest();
		request.setMedicineId(20L);
		request.setSupplierId(30L);
		request.setBatchNumber("BATCH-004");
		request.setQuantity(100);
		request.setManufacturingDate(LocalDate.of(2026, 1, 1));
		request.setExpiryDate(LocalDate.of(2028, 1, 1));
		request.setPurchasePrice(new BigDecimal("10.00"));
		request.setSellingPrice(new BigDecimal("15.00"));

		assertThrows(SupplierNotFoundException.class, () -> batchService.createBatch(request));

		verify(batchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void createBatch_ShouldThrowException_WhenSupplierIsInactive() {

		supplier.setActive(false);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L)).thenReturn(Optional.of(medicine));

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(30L, 1L)).thenReturn(Optional.of(supplier));

		MedicineBatchRequest request = new MedicineBatchRequest();
		request.setMedicineId(20L);
		request.setSupplierId(30L);
		request.setBatchNumber("BATCH-005");
		request.setQuantity(100);
		request.setManufacturingDate(LocalDate.of(2026, 1, 1));
		request.setExpiryDate(LocalDate.of(2028, 1, 1));
		request.setPurchasePrice(new BigDecimal("10.00"));
		request.setSellingPrice(new BigDecimal("15.00"));

		assertThrows(SupplierNotFoundException.class, () -> batchService.createBatch(request));

		verify(batchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void createBatch_ShouldThrowException_WhenExpiryDateIsMissing() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L)).thenReturn(Optional.of(medicine));

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(30L, 1L)).thenReturn(Optional.of(supplier));

		MedicineBatchRequest request = new MedicineBatchRequest();
		request.setMedicineId(20L);
		request.setSupplierId(30L);
		request.setBatchNumber("BATCH-006");
		request.setQuantity(100);
		request.setManufacturingDate(LocalDate.of(2026, 1, 1));
		request.setExpiryDate(null);
		request.setPurchasePrice(new BigDecimal("10.00"));
		request.setSellingPrice(new BigDecimal("15.00"));

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> batchService.createBatch(request));

		assertEquals("Expiry date is required", exception.getMessage());

		verify(batchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void createBatch_ShouldThrowException_WhenManufacturingDateIsAfterExpiryDate() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L)).thenReturn(Optional.of(medicine));

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(30L, 1L)).thenReturn(Optional.of(supplier));

		MedicineBatchRequest request = new MedicineBatchRequest();
		request.setMedicineId(20L);
		request.setSupplierId(30L);
		request.setBatchNumber("BATCH-007");
		request.setQuantity(100);

		// Manufacturing date is later than expiry date
		request.setManufacturingDate(LocalDate.of(2028, 1, 1));
		request.setExpiryDate(LocalDate.of(2027, 1, 1));

		request.setPurchasePrice(new BigDecimal("10.00"));
		request.setSellingPrice(new BigDecimal("15.00"));

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> batchService.createBatch(request));

		assertEquals("Manufacturing date cannot be after expiry date", exception.getMessage());

		verify(batchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void createBatch_ShouldThrowException_WhenPurchasePriceIsMissing() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L)).thenReturn(Optional.of(medicine));

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(30L, 1L)).thenReturn(Optional.of(supplier));

		MedicineBatchRequest request = new MedicineBatchRequest();
		request.setMedicineId(20L);
		request.setSupplierId(30L);
		request.setBatchNumber("BATCH-008");
		request.setQuantity(100);
		request.setManufacturingDate(LocalDate.of(2026, 1, 1));
		request.setExpiryDate(LocalDate.of(2028, 1, 1));
		request.setPurchasePrice(null);
		request.setSellingPrice(new BigDecimal("15.00"));

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> batchService.createBatch(request));

		assertEquals("Purchase price and selling price are required", exception.getMessage());

		verify(batchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void createBatch_ShouldThrowException_WhenSellingPriceIsMissing() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L)).thenReturn(Optional.of(medicine));

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(30L, 1L)).thenReturn(Optional.of(supplier));

		MedicineBatchRequest request = new MedicineBatchRequest();
		request.setMedicineId(20L);
		request.setSupplierId(30L);
		request.setBatchNumber("BATCH-009");
		request.setQuantity(100);
		request.setManufacturingDate(LocalDate.of(2026, 1, 1));
		request.setExpiryDate(LocalDate.of(2028, 1, 1));
		request.setPurchasePrice(new BigDecimal("10.00"));
		request.setSellingPrice(null);

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> batchService.createBatch(request));

		assertEquals("Purchase price and selling price are required", exception.getMessage());

		verify(batchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void createBatch_ShouldThrowException_WhenPurchasePriceIsNegative() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L)).thenReturn(Optional.of(medicine));

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(30L, 1L)).thenReturn(Optional.of(supplier));

		MedicineBatchRequest request = new MedicineBatchRequest();
		request.setMedicineId(20L);
		request.setSupplierId(30L);
		request.setBatchNumber("BATCH-010");
		request.setQuantity(100);
		request.setManufacturingDate(LocalDate.of(2026, 1, 1));
		request.setExpiryDate(LocalDate.of(2028, 1, 1));
		request.setPurchasePrice(new BigDecimal("-10.00"));
		request.setSellingPrice(new BigDecimal("15.00"));

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> batchService.createBatch(request));

		assertEquals("Prices cannot be negative", exception.getMessage());

		verify(batchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void createBatch_ShouldThrowException_WhenSellingPriceIsNegative() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L)).thenReturn(Optional.of(medicine));

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(30L, 1L)).thenReturn(Optional.of(supplier));

		MedicineBatchRequest request = new MedicineBatchRequest();
		request.setMedicineId(20L);
		request.setSupplierId(30L);
		request.setBatchNumber("BATCH-011");
		request.setQuantity(100);
		request.setManufacturingDate(LocalDate.of(2026, 1, 1));
		request.setExpiryDate(LocalDate.of(2028, 1, 1));
		request.setPurchasePrice(new BigDecimal("10.00"));
		request.setSellingPrice(new BigDecimal("-15.00"));

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> batchService.createBatch(request));

		assertEquals("Prices cannot be negative", exception.getMessage());

		verify(batchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void getAllBatches_ShouldReturnBatchesForCurrentPharmacy() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		MedicineBatch batch = new MedicineBatch();
		batch.setId(100L);
		batch.setPharmacy(pharmacy);
		batch.setMedicine(medicine);
		batch.setSupplier(supplier);
		batch.setBatchNumber("BATCH-001");
		batch.setQuantity(100);
		batch.setManufacturingDate(LocalDate.of(2026, 1, 1));
		batch.setExpiryDate(LocalDate.of(2028, 1, 1));
		batch.setPurchasePrice(new BigDecimal("10.00"));
		batch.setSellingPrice(new BigDecimal("15.00"));
		batch.setDeleted(false);

		when(batchRepository.findByPharmacy_IdAndIsDeletedFalse(1L)).thenReturn(java.util.List.of(batch));

		java.util.List<MedicineBatchResponse> responses = batchService.getAllBatches();

		assertNotNull(responses);
		assertEquals(1, responses.size());

		MedicineBatchResponse response = responses.get(0);

		assertEquals(100L, response.getId());
		assertEquals(20L, response.getMedicineId());
		assertEquals("Paracetamol", response.getMedicineName());
		assertEquals(30L, response.getSupplierId());
		assertEquals("ABC Medical Distributors", response.getSupplierName());
		assertEquals("BATCH-001", response.getBatchNumber());
		assertEquals(100, response.getQuantity());
		assertFalse(response.isDeleted());

		verify(batchRepository, times(1)).findByPharmacy_IdAndIsDeletedFalse(1L);
	}

	@Test
	void getBatchById_ShouldReturnBatchSuccessfully() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		MedicineBatch batch = new MedicineBatch();
		batch.setId(100L);
		batch.setPharmacy(pharmacy);
		batch.setMedicine(medicine);
		batch.setSupplier(supplier);
		batch.setBatchNumber("BATCH-014");
		batch.setQuantity(75);
		batch.setManufacturingDate(LocalDate.of(2026, 1, 1));
		batch.setExpiryDate(LocalDate.of(2028, 1, 1));
		batch.setPurchasePrice(new BigDecimal("12.00"));
		batch.setSellingPrice(new BigDecimal("18.00"));
		batch.setDeleted(false);

		when(batchRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L))
				.thenReturn(java.util.Optional.of(batch));

		MedicineBatchResponse response = batchService.getBatchById(100L);

		assertNotNull(response);
		assertEquals(100L, response.getId());
		assertEquals("BATCH-014", response.getBatchNumber());
		assertEquals(75, response.getQuantity());
		assertEquals(20L, response.getMedicineId());
		assertEquals("Paracetamol", response.getMedicineName());
		assertEquals(30L, response.getSupplierId());
		assertEquals("ABC Medical Distributors", response.getSupplierName());
		assertEquals(new BigDecimal("12.00"), response.getPurchasePrice());
		assertEquals(new BigDecimal("18.00"), response.getSellingPrice());

		verify(batchRepository, times(1)).findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L);
	}

	@Test
	void getBatchById_ShouldThrowException_WhenBatchDoesNotBelongToCurrentPharmacy() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		// Batch ID 200 belongs to another pharmacy.
		// The pharmacy-scoped repository lookup returns empty.
		when(batchRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(200L, 1L)).thenReturn(java.util.Optional.empty());

		assertThrows(com.becoder.exception.MedicineBatchNotFoundException.class, () -> batchService.getBatchById(200L));

		verify(batchRepository, times(1)).findByIdAndPharmacy_IdAndIsDeletedFalse(200L, 1L);
	}

	@Test
	void deleteBatch_ShouldSoftDeleteBatchSuccessfully() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		MedicineBatch batch = new MedicineBatch();
		batch.setId(100L);
		batch.setPharmacy(pharmacy);
		batch.setMedicine(medicine);
		batch.setSupplier(supplier);
		batch.setBatchNumber("BATCH-016");
		batch.setQuantity(100);
		batch.setDeleted(false);

		when(batchRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L)).thenReturn(Optional.of(batch));

		batchService.deleteBatch(100L);

		assertTrue(batch.isDeleted());

		verify(batchRepository, times(1)).save(batch);

		verify(batchRepository, never()).delete(any(MedicineBatch.class));
	}

	@Test
	void deleteBatch_ShouldThrowException_WhenBatchDoesNotBelongToCurrentPharmacy() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(200L, 1L)).thenReturn(java.util.Optional.empty());

		assertThrows(com.becoder.exception.MedicineBatchNotFoundException.class, () -> batchService.deleteBatch(200L));

		verify(batchRepository, never()).save(any(MedicineBatch.class));

		verify(batchRepository, never()).delete(any(MedicineBatch.class));
	}

	@Test
	void updateBatch_ShouldUpdateBatchSuccessfully() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		MedicineBatch existingBatch = new MedicineBatch();
		existingBatch.setId(100L);
		existingBatch.setPharmacy(pharmacy);
		existingBatch.setMedicine(medicine);
		existingBatch.setSupplier(supplier);
		existingBatch.setBatchNumber("BATCH-OLD");
		existingBatch.setQuantity(50);
		existingBatch.setManufacturingDate(LocalDate.of(2025, 1, 1));
		existingBatch.setExpiryDate(LocalDate.of(2027, 1, 1));
		existingBatch.setPurchasePrice(new BigDecimal("8.00"));
		existingBatch.setSellingPrice(new BigDecimal("12.00"));
		existingBatch.setDeleted(false);

		when(batchRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L))
				.thenReturn(java.util.Optional.of(existingBatch));

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L))
				.thenReturn(java.util.Optional.of(medicine));

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(30L, 1L))
				.thenReturn(java.util.Optional.of(supplier));

		when(batchRepository.existsByMedicine_IdAndBatchNumberIgnoreCaseAndIdNotAndPharmacy_IdAndIsDeletedFalse(20L,
				"BATCH-018", 100L, 1L)).thenReturn(false);

		MedicineBatchRequest request = new MedicineBatchRequest();
		request.setMedicineId(20L);
		request.setSupplierId(30L);
		request.setBatchNumber(" BATCH-018 ");
		request.setQuantity(150);
		request.setManufacturingDate(LocalDate.of(2026, 2, 1));
		request.setExpiryDate(LocalDate.of(2029, 2, 1));
		request.setPurchasePrice(new BigDecimal("14.00"));
		request.setSellingPrice(new BigDecimal("20.00"));

		when(batchRepository.save(any(MedicineBatch.class))).thenAnswer(invocation -> invocation.getArgument(0));

		MedicineBatchResponse response = batchService.updateBatch(100L, request);

		assertNotNull(response);
		assertEquals(100L, response.getId());
		assertEquals("BATCH-018", response.getBatchNumber());
		assertEquals(150, response.getQuantity());
		assertEquals(LocalDate.of(2026, 2, 1), response.getManufacturingDate());
		assertEquals(LocalDate.of(2029, 2, 1), response.getExpiryDate());
		assertEquals(new BigDecimal("14.00"), response.getPurchasePrice());
		assertEquals(new BigDecimal("20.00"), response.getSellingPrice());
		assertFalse(response.isDeleted());

		verify(batchRepository, times(1)).save(existingBatch);
	}

	@Test
	void updateBatch_ShouldThrowException_WhenBatchNumberAlreadyExists() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		MedicineBatch existingBatch = new MedicineBatch();
		existingBatch.setId(100L);
		existingBatch.setPharmacy(pharmacy);
		existingBatch.setMedicine(medicine);
		existingBatch.setSupplier(supplier);
		existingBatch.setBatchNumber("BATCH-OLD");
		existingBatch.setQuantity(50);
		existingBatch.setExpiryDate(LocalDate.of(2028, 1, 1));
		existingBatch.setPurchasePrice(new BigDecimal("8.00"));
		existingBatch.setSellingPrice(new BigDecimal("12.00"));
		existingBatch.setDeleted(false);

		when(batchRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L))
				.thenReturn(java.util.Optional.of(existingBatch));

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L))
				.thenReturn(java.util.Optional.of(medicine));

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(30L, 1L))
				.thenReturn(java.util.Optional.of(supplier));

		when(batchRepository.existsByMedicine_IdAndBatchNumberIgnoreCaseAndIdNotAndPharmacy_IdAndIsDeletedFalse(20L,
				"BATCH-019", 100L, 1L)).thenReturn(true);

		MedicineBatchRequest request = new MedicineBatchRequest();
		request.setMedicineId(20L);
		request.setSupplierId(30L);
		request.setBatchNumber("BATCH-019");
		request.setQuantity(100);
		request.setManufacturingDate(LocalDate.of(2026, 1, 1));
		request.setExpiryDate(LocalDate.of(2029, 1, 1));
		request.setPurchasePrice(new BigDecimal("10.00"));
		request.setSellingPrice(new BigDecimal("15.00"));

		assertThrows(com.becoder.exception.DuplicateMedicineBatchException.class,
				() -> batchService.updateBatch(100L, request));

		verify(batchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void updateBatch_ShouldThrowException_WhenMedicineDoesNotExist() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		MedicineBatch existingBatch = new MedicineBatch();
		existingBatch.setId(100L);
		existingBatch.setPharmacy(pharmacy);
		existingBatch.setMedicine(medicine);
		existingBatch.setSupplier(supplier);
		existingBatch.setBatchNumber("BATCH-OLD");
		existingBatch.setQuantity(50);
		existingBatch.setExpiryDate(LocalDate.of(2028, 1, 1));
		existingBatch.setPurchasePrice(new BigDecimal("8.00"));
		existingBatch.setSellingPrice(new BigDecimal("12.00"));
		existingBatch.setDeleted(false);

		when(batchRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L))
				.thenReturn(java.util.Optional.of(existingBatch));

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L))
				.thenReturn(java.util.Optional.empty());

		MedicineBatchRequest request = new MedicineBatchRequest();
		request.setMedicineId(20L);
		request.setSupplierId(30L);
		request.setBatchNumber("BATCH-020");
		request.setQuantity(100);
		request.setExpiryDate(LocalDate.of(2029, 1, 1));
		request.setPurchasePrice(new BigDecimal("10.00"));
		request.setSellingPrice(new BigDecimal("15.00"));

		assertThrows(com.becoder.exception.MedicineNotFoundException.class,
				() -> batchService.updateBatch(100L, request));

		verify(batchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void updateBatch_ShouldThrowException_WhenMedicineIsInactive() {

		medicine.setActive(false);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		MedicineBatch existingBatch = new MedicineBatch();
		existingBatch.setId(100L);
		existingBatch.setPharmacy(pharmacy);
		existingBatch.setMedicine(medicine);
		existingBatch.setSupplier(supplier);
		existingBatch.setBatchNumber("BATCH-OLD");
		existingBatch.setQuantity(50);
		existingBatch.setExpiryDate(LocalDate.of(2028, 1, 1));
		existingBatch.setPurchasePrice(new BigDecimal("8.00"));
		existingBatch.setSellingPrice(new BigDecimal("12.00"));
		existingBatch.setDeleted(false);

		when(batchRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L))
				.thenReturn(java.util.Optional.of(existingBatch));

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L))
				.thenReturn(java.util.Optional.of(medicine));

		MedicineBatchRequest request = new MedicineBatchRequest();
		request.setMedicineId(20L);
		request.setSupplierId(30L);
		request.setBatchNumber("BATCH-021");
		request.setQuantity(100);
		request.setExpiryDate(LocalDate.of(2029, 1, 1));
		request.setPurchasePrice(new BigDecimal("10.00"));
		request.setSellingPrice(new BigDecimal("15.00"));

		assertThrows(com.becoder.exception.MedicineNotFoundException.class,
				() -> batchService.updateBatch(100L, request));

		verify(supplierRepository, never()).findByIdAndPharmacy_IdAndIsDeletedFalse(anyLong(), anyLong());

		verify(batchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void updateBatch_ShouldThrowException_WhenSupplierDoesNotExist() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		MedicineBatch existingBatch = new MedicineBatch();
		existingBatch.setId(100L);
		existingBatch.setPharmacy(pharmacy);
		existingBatch.setMedicine(medicine);
		existingBatch.setSupplier(supplier);
		existingBatch.setBatchNumber("BATCH-OLD");
		existingBatch.setQuantity(50);
		existingBatch.setExpiryDate(LocalDate.of(2028, 1, 1));
		existingBatch.setPurchasePrice(new BigDecimal("8.00"));
		existingBatch.setSellingPrice(new BigDecimal("12.00"));
		existingBatch.setDeleted(false);

		when(batchRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L))
				.thenReturn(java.util.Optional.of(existingBatch));

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L))
				.thenReturn(java.util.Optional.of(medicine));

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(30L, 1L))
				.thenReturn(java.util.Optional.empty());

		MedicineBatchRequest request = new MedicineBatchRequest();
		request.setMedicineId(20L);
		request.setSupplierId(30L);
		request.setBatchNumber("BATCH-022");
		request.setQuantity(100);
		request.setExpiryDate(LocalDate.of(2029, 1, 1));
		request.setPurchasePrice(new BigDecimal("10.00"));
		request.setSellingPrice(new BigDecimal("15.00"));

		assertThrows(com.becoder.exception.SupplierNotFoundException.class,
				() -> batchService.updateBatch(100L, request));

		verify(batchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void updateBatch_ShouldThrowException_WhenSupplierIsInactive() {

		supplier.setActive(false);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		MedicineBatch existingBatch = new MedicineBatch();
		existingBatch.setId(100L);
		existingBatch.setPharmacy(pharmacy);
		existingBatch.setMedicine(medicine);
		existingBatch.setSupplier(supplier);
		existingBatch.setBatchNumber("BATCH-OLD");
		existingBatch.setQuantity(50);
		existingBatch.setExpiryDate(LocalDate.of(2028, 1, 1));
		existingBatch.setPurchasePrice(new BigDecimal("8.00"));
		existingBatch.setSellingPrice(new BigDecimal("12.00"));
		existingBatch.setDeleted(false);

		when(batchRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L))
				.thenReturn(java.util.Optional.of(existingBatch));

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L))
				.thenReturn(java.util.Optional.of(medicine));

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(30L, 1L))
				.thenReturn(java.util.Optional.of(supplier));

		MedicineBatchRequest request = new MedicineBatchRequest();
		request.setMedicineId(20L);
		request.setSupplierId(30L);
		request.setBatchNumber("BATCH-023");
		request.setQuantity(100);
		request.setExpiryDate(LocalDate.of(2029, 1, 1));
		request.setPurchasePrice(new BigDecimal("10.00"));
		request.setSellingPrice(new BigDecimal("15.00"));

		assertThrows(com.becoder.exception.SupplierNotFoundException.class,
				() -> batchService.updateBatch(100L, request));

		verify(batchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void getBatchesByMedicine_ShouldReturnBatchesSuccessfully() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L))
				.thenReturn(java.util.Optional.of(medicine));

		MedicineBatch batch = new MedicineBatch();
		batch.setId(100L);
		batch.setPharmacy(pharmacy);
		batch.setMedicine(medicine);
		batch.setSupplier(supplier);
		batch.setBatchNumber("BATCH-024");
		batch.setQuantity(80);
		batch.setManufacturingDate(LocalDate.of(2026, 1, 1));
		batch.setExpiryDate(LocalDate.of(2028, 1, 1));
		batch.setPurchasePrice(new BigDecimal("10.00"));
		batch.setSellingPrice(new BigDecimal("15.00"));
		batch.setDeleted(false);

		when(batchRepository.findByMedicine_IdAndPharmacy_IdAndIsDeletedFalse(20L, 1L))
				.thenReturn(java.util.List.of(batch));

		java.util.List<MedicineBatchResponse> responses = batchService.getBatchesByMedicine(20L);

		assertNotNull(responses);
		assertEquals(1, responses.size());

		MedicineBatchResponse response = responses.get(0);

		assertEquals(100L, response.getId());
		assertEquals(20L, response.getMedicineId());
		assertEquals("Paracetamol", response.getMedicineName());
		assertEquals("BATCH-024", response.getBatchNumber());
		assertEquals(80, response.getQuantity());

		verify(batchRepository, times(1)).findByMedicine_IdAndPharmacy_IdAndIsDeletedFalse(20L, 1L);
	}

	@Test
	void getBatchesBySupplier_ShouldReturnBatchesSuccessfully() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(30L, 1L))
				.thenReturn(java.util.Optional.of(supplier));

		MedicineBatch batch = new MedicineBatch();
		batch.setId(100L);
		batch.setPharmacy(pharmacy);
		batch.setMedicine(medicine);
		batch.setSupplier(supplier);
		batch.setBatchNumber("BATCH-025");
		batch.setQuantity(90);
		batch.setManufacturingDate(LocalDate.of(2026, 1, 1));
		batch.setExpiryDate(LocalDate.of(2028, 1, 1));
		batch.setPurchasePrice(new BigDecimal("11.00"));
		batch.setSellingPrice(new BigDecimal("16.00"));
		batch.setDeleted(false);

		when(batchRepository.findBySupplier_IdAndPharmacy_IdAndIsDeletedFalse(30L, 1L))
				.thenReturn(java.util.List.of(batch));

		java.util.List<MedicineBatchResponse> responses = batchService.getBatchesBySupplier(30L);

		assertNotNull(responses);
		assertEquals(1, responses.size());

		MedicineBatchResponse response = responses.get(0);

		assertEquals(100L, response.getId());
		assertEquals(30L, response.getSupplierId());
		assertEquals("ABC Medical Distributors", response.getSupplierName());
		assertEquals(20L, response.getMedicineId());
		assertEquals("Paracetamol", response.getMedicineName());
		assertEquals("BATCH-025", response.getBatchNumber());
		assertEquals(90, response.getQuantity());

		verify(batchRepository, times(1)).findBySupplier_IdAndPharmacy_IdAndIsDeletedFalse(30L, 1L);
	}
	
	

}