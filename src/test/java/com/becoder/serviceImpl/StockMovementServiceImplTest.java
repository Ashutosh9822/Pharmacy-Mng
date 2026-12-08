package com.becoder.serviceImpl;

import static org.junit.jupiter.api.Assertions.*;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.becoder.dto.StockMovementRequest;
import com.becoder.dto.StockMovementResponse;
import com.becoder.entity.Medicine;
import com.becoder.entity.MedicineBatch;
import com.becoder.entity.Pharmacy;
import com.becoder.entity.StockMovement;
import com.becoder.entity.StockMovementType;
import com.becoder.exception.InsufficientStockException;
import com.becoder.exception.MedicineBatchNotFoundException;
import com.becoder.repository.MedicineBatchRepository;
import com.becoder.repository.StockMovementRepository;
import com.becoder.service.CurrentUserService;

@ExtendWith(MockitoExtension.class)
class StockMovementServiceImplTest {

	@Mock
	private MedicineBatchRepository batchRepository;

	@Mock
	private StockMovementRepository movementRepository;

	@Mock
	private CurrentUserService currentUserService;

	@InjectMocks
	private StockMovementServiceImpl stockMovementService;

	private Pharmacy pharmacy;
	private Medicine medicine;
	private MedicineBatch batch;

	@BeforeEach
	void setUp() {

		pharmacy = new Pharmacy();
		pharmacy.setId(1L);
		pharmacy.setPharmacyName("Pharmacy A");

		medicine = new Medicine();
		medicine.setId(20L);
		medicine.setName("Paracetamol");
		medicine.setPharmacy(pharmacy);

		batch = new MedicineBatch();
		batch.setId(100L);
		batch.setPharmacy(pharmacy);
		batch.setMedicine(medicine);
		batch.setBatchNumber("BATCH-001");
		batch.setQuantity(100);
		batch.setDeleted(false);
	}

	@Test
	void stockIn_ShouldIncreaseBatchQuantitySuccessfully() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findByIdAndPharmacyIdAndIsDeletedFalseForUpdate(100L, 1L)).thenReturn(Optional.of(batch));

		when(batchRepository.save(any(MedicineBatch.class))).thenAnswer(invocation -> invocation.getArgument(0));

		when(movementRepository.save(any(StockMovement.class))).thenAnswer(invocation -> {
			StockMovement movement = invocation.getArgument(0);
			return movement;
		});

		StockMovementRequest request = new StockMovementRequest();
		request.setBatchId(100L);
		request.setQuantity(50);
		request.setReason("New stock received");
		request.setReferenceNumber("PO-001");

		StockMovementResponse response = stockMovementService.stockIn(request);

		assertNotNull(response);

		assertEquals(100L, response.getBatchId());
		assertEquals("BATCH-001", response.getBatchNumber());

		assertEquals(20L, response.getMedicineId());
		assertEquals("Paracetamol", response.getMedicineName());

		assertEquals(StockMovementType.STOCK_IN, response.getMovementType());

		assertEquals(50, response.getQuantity());
		assertEquals(150, response.getQuantityAfterMovement());

		assertEquals("New stock received", response.getReason());
		assertEquals("PO-001", response.getReferenceNumber());

		assertEquals(150, batch.getQuantity());

		verify(batchRepository, times(1)).save(batch);
		verify(movementRepository, times(1)).save(any(StockMovement.class));
	}

	@Test
	void stockIn_ShouldTreatNullCurrentQuantityAsZero() {

		batch.setQuantity(null);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findByIdAndPharmacyIdAndIsDeletedFalseForUpdate(100L, 1L)).thenReturn(Optional.of(batch));

		when(batchRepository.save(any(MedicineBatch.class))).thenAnswer(invocation -> invocation.getArgument(0));

		when(movementRepository.save(any(StockMovement.class))).thenAnswer(invocation -> invocation.getArgument(0));

		StockMovementRequest request = new StockMovementRequest();
		request.setBatchId(100L);
		request.setQuantity(20);
		request.setReason("Initial stock received");
		request.setReferenceNumber("PO-002");

		StockMovementResponse response = stockMovementService.stockIn(request);

		assertNotNull(response);
		assertEquals(20, response.getQuantity());
		assertEquals(20, response.getQuantityAfterMovement());
		assertEquals(20, batch.getQuantity());
		assertEquals(StockMovementType.STOCK_IN, response.getMovementType());

		verify(batchRepository, times(1)).save(batch);
		verify(movementRepository, times(1)).save(any(StockMovement.class));
	}

	@Test
	void stockIn_ShouldThrowArithmeticException_WhenQuantityOverflows() {

		batch.setQuantity(Integer.MAX_VALUE);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findByIdAndPharmacyIdAndIsDeletedFalseForUpdate(100L, 1L)).thenReturn(Optional.of(batch));

		StockMovementRequest request = new StockMovementRequest();
		request.setBatchId(100L);
		request.setQuantity(1);
		request.setReason("Overflow test");

		assertThrows(ArithmeticException.class, () -> stockMovementService.stockIn(request));

		assertEquals(Integer.MAX_VALUE, batch.getQuantity());

		verify(batchRepository, never()).save(any(MedicineBatch.class));
		verify(movementRepository, never()).save(any(StockMovement.class));
	}

	@Test
	void stockIn_ShouldThrowException_WhenBatchDoesNotBelongToCurrentPharmacy() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findByIdAndPharmacyIdAndIsDeletedFalseForUpdate(100L, 1L)).thenReturn(Optional.empty());

		StockMovementRequest request = new StockMovementRequest();
		request.setBatchId(100L);
		request.setQuantity(20);
		request.setReason("New stock received");

		assertThrows(MedicineBatchNotFoundException.class, () -> stockMovementService.stockIn(request));

		verify(batchRepository, never()).save(any(MedicineBatch.class));
		verify(movementRepository, never()).save(any(StockMovement.class));
	}

	@Test
	void stockOut_ShouldDecreaseBatchQuantitySuccessfully() {

		batch.setQuantity(100);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findByIdAndPharmacyIdAndIsDeletedFalseForUpdate(100L, 1L)).thenReturn(Optional.of(batch));

		when(batchRepository.save(any(MedicineBatch.class))).thenAnswer(invocation -> invocation.getArgument(0));

		when(movementRepository.save(any(StockMovement.class))).thenAnswer(invocation -> invocation.getArgument(0));

		StockMovementRequest request = new StockMovementRequest();
		request.setBatchId(100L);
		request.setQuantity(30);
		request.setReason("Medicine sold");
		request.setReferenceNumber("SALE-001");

		StockMovementResponse response = stockMovementService.stockOut(request);

		assertNotNull(response);
		assertEquals(100L, response.getBatchId());
		assertEquals("BATCH-001", response.getBatchNumber());
		assertEquals(20L, response.getMedicineId());
		assertEquals("Paracetamol", response.getMedicineName());
		assertEquals(StockMovementType.STOCK_OUT, response.getMovementType());
		assertEquals(30, response.getQuantity());
		assertEquals(70, response.getQuantityAfterMovement());
		assertEquals("Medicine sold", response.getReason());
		assertEquals("SALE-001", response.getReferenceNumber());

		assertEquals(70, batch.getQuantity());

		verify(batchRepository, times(1)).save(batch);
		verify(movementRepository, times(1)).save(any(StockMovement.class));
	}

	@Test
	void stockOut_ShouldAllowStockToReachZero() {

		batch.setQuantity(50);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findByIdAndPharmacyIdAndIsDeletedFalseForUpdate(100L, 1L)).thenReturn(Optional.of(batch));

		when(batchRepository.save(any(MedicineBatch.class))).thenAnswer(invocation -> invocation.getArgument(0));

		when(movementRepository.save(any(StockMovement.class))).thenAnswer(invocation -> invocation.getArgument(0));

		StockMovementRequest request = new StockMovementRequest();
		request.setBatchId(100L);
		request.setQuantity(50);
		request.setReason("Complete stock sold");

		StockMovementResponse response = stockMovementService.stockOut(request);

		assertNotNull(response);
		assertEquals(StockMovementType.STOCK_OUT, response.getMovementType());
		assertEquals(50, response.getQuantity());
		assertEquals(0, response.getQuantityAfterMovement());
		assertEquals(0, batch.getQuantity());

		verify(batchRepository, times(1)).save(batch);
		verify(movementRepository, times(1)).save(any(StockMovement.class));
	}

	@Test
	void stockOut_ShouldThrowInsufficientStockException_WhenRequestedQuantityExceedsAvailable() {

		batch.setQuantity(20);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findByIdAndPharmacyIdAndIsDeletedFalseForUpdate(100L, 1L)).thenReturn(Optional.of(batch));

		StockMovementRequest request = new StockMovementRequest();
		request.setBatchId(100L);
		request.setQuantity(30);
		request.setReason("Medicine sold");

		InsufficientStockException exception = assertThrows(InsufficientStockException.class,
				() -> stockMovementService.stockOut(request));

		assertEquals("Insufficient stock. Available quantity: 20, requested quantity: 30", exception.getMessage());

		assertEquals(20, batch.getQuantity());

		verify(batchRepository, never()).save(any(MedicineBatch.class));
		verify(movementRepository, never()).save(any(StockMovement.class));
	}

	@Test
	void stockOut_ShouldThrowInsufficientStockException_WhenCurrentQuantityIsNull() {

		batch.setQuantity(null);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findByIdAndPharmacyIdAndIsDeletedFalseForUpdate(100L, 1L)).thenReturn(Optional.of(batch));

		StockMovementRequest request = new StockMovementRequest();
		request.setBatchId(100L);
		request.setQuantity(10);
		request.setReason("Medicine sold");

		InsufficientStockException exception = assertThrows(InsufficientStockException.class,
				() -> stockMovementService.stockOut(request));

		assertEquals("Insufficient stock. Available quantity: 0, requested quantity: 10", exception.getMessage());

		assertNull(batch.getQuantity());

		verify(batchRepository, never()).save(any(MedicineBatch.class));
		verify(movementRepository, never()).save(any(StockMovement.class));
	}

	@Test
	void stockOut_ShouldThrowException_WhenBatchDoesNotBelongToCurrentPharmacy() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findByIdAndPharmacyIdAndIsDeletedFalseForUpdate(100L, 1L)).thenReturn(Optional.empty());

		StockMovementRequest request = new StockMovementRequest();
		request.setBatchId(100L);
		request.setQuantity(10);
		request.setReason("Medicine sold");

		assertThrows(MedicineBatchNotFoundException.class, () -> stockMovementService.stockOut(request));

		verify(batchRepository, never()).save(any(MedicineBatch.class));
		verify(movementRepository, never()).save(any(StockMovement.class));
	}

	@Test
	void getAllMovements_ShouldReturnMovementsForCurrentPharmacy() {

		StockMovement movement = new StockMovement();
		movement.setBatch(batch);
		movement.setMovementType(StockMovementType.STOCK_IN);
		movement.setQuantity(50);
		movement.setReason("New stock received");
		movement.setReferenceNumber("PO-001");

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(movementRepository.findByBatch_Pharmacy_IdOrderByCreatedAtDesc(1L))
				.thenReturn(java.util.List.of(movement));

		java.util.List<StockMovementResponse> responses = stockMovementService.getAllMovements();

		assertNotNull(responses);
		assertEquals(1, responses.size());

		StockMovementResponse response = responses.get(0);

		assertEquals(100L, response.getBatchId());
		assertEquals("BATCH-001", response.getBatchNumber());
		assertEquals(20L, response.getMedicineId());
		assertEquals("Paracetamol", response.getMedicineName());
		assertEquals(StockMovementType.STOCK_IN, response.getMovementType());
		assertEquals(50, response.getQuantity());
		assertNull(response.getQuantityAfterMovement());
		assertEquals("New stock received", response.getReason());
		assertEquals("PO-001", response.getReferenceNumber());

		verify(currentUserService, times(1)).getCurrentPharmacyId();

		verify(movementRepository, times(1)).findByBatch_Pharmacy_IdOrderByCreatedAtDesc(1L);
	}

	@Test
	void getMovementsByBatch_ShouldReturnMovementsSuccessfully() {

		StockMovement movement = new StockMovement();
		movement.setBatch(batch);
		movement.setMovementType(StockMovementType.STOCK_OUT);
		movement.setQuantity(10);
		movement.setReason("Medicine sold");
		movement.setReferenceNumber("SALE-001");

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L)).thenReturn(Optional.of(batch));

		when(movementRepository.findByBatch_IdAndBatch_Pharmacy_IdOrderByCreatedAtDesc(100L, 1L))
				.thenReturn(java.util.List.of(movement));

		java.util.List<StockMovementResponse> responses = stockMovementService.getMovementsByBatch(100L);

		assertNotNull(responses);
		assertEquals(1, responses.size());

		StockMovementResponse response = responses.get(0);

		assertEquals(100L, response.getBatchId());
		assertEquals("BATCH-001", response.getBatchNumber());
		assertEquals(20L, response.getMedicineId());
		assertEquals("Paracetamol", response.getMedicineName());
		assertEquals(StockMovementType.STOCK_OUT, response.getMovementType());
		assertEquals(10, response.getQuantity());
		assertNull(response.getQuantityAfterMovement());
		assertEquals("Medicine sold", response.getReason());
		assertEquals("SALE-001", response.getReferenceNumber());

		verify(batchRepository, times(1)).findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L);

		verify(movementRepository, times(1)).findByBatch_IdAndBatch_Pharmacy_IdOrderByCreatedAtDesc(100L, 1L);
	}

	@Test
	void getMovementsByBatch_ShouldThrowException_WhenBatchDoesNotBelongToCurrentPharmacy() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(batchRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L)).thenReturn(Optional.empty());

		assertThrows(MedicineBatchNotFoundException.class, () -> stockMovementService.getMovementsByBatch(100L));

		verify(batchRepository, times(1)).findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L);

		verify(movementRepository, never()).findByBatch_IdAndBatch_Pharmacy_IdOrderByCreatedAtDesc(anyLong(),
				anyLong());
	}
	
	

}
