package com.becoder.serviceImpl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.becoder.dto.SaleItemRequest;
import com.becoder.dto.SalePaymentRequest;
import com.becoder.dto.SaleRequest;
import com.becoder.dto.SaleResponse;
import com.becoder.entity.Medicine;
import com.becoder.entity.MedicineBatch;
import com.becoder.entity.PaymentMethod;
import com.becoder.entity.Pharmacy;
import com.becoder.entity.Sale;
import com.becoder.entity.SaleItem;
import com.becoder.entity.SalePayment;
import com.becoder.entity.SaleStatus;
import com.becoder.entity.StockMovement;
import com.becoder.entity.StockMovementType;
import com.becoder.entity.User;
import com.becoder.dto.BatchSelectionMode;
import com.becoder.dto.ManualBatchAllocationRequest;
import com.becoder.repository.SaleRepository;
import com.becoder.repository.SaleItemRepository;
import com.becoder.repository.SalePaymentRepository;
import com.becoder.repository.CustomerRepository;
import com.becoder.repository.MedicineRepository;
import com.becoder.repository.MedicineBatchRepository;
import com.becoder.repository.StockMovementRepository;
import com.becoder.service.CurrentUserService;

import jakarta.persistence.EntityNotFoundException;

@ExtendWith(MockitoExtension.class)
class SaleServiceImplTest {

	@Mock
	private SaleRepository saleRepository;

	@Mock
	private SaleItemRepository saleItemRepository;

	@Mock
	private SalePaymentRepository salePaymentRepository;

	@Mock
	private CustomerRepository customerRepository;

	@Mock
	private MedicineRepository medicineRepository;

	@Mock
	private MedicineBatchRepository medicineBatchRepository;

	@Mock
	private StockMovementRepository stockMovementRepository;

	@Mock
	private CurrentUserService currentUserService;

	@InjectMocks
	private SaleServiceImpl saleService;

	private Pharmacy pharmacy;
	private User user;
	private Medicine medicine;

	private MedicineBatch earlierBatch;
	private MedicineBatch laterBatch;

	private List<SaleItem> savedItems;
	private List<SalePayment> savedPayments;
	private List<StockMovement> savedMovements;

	@BeforeEach
	void setUp() {

		pharmacy = new Pharmacy();
		pharmacy.setId(1L);

		user = new User();
		user.setId(10L);
		user.setPharmacy(pharmacy);

		medicine = new Medicine();
		medicine.setId(100L);
		medicine.setName("Paracetamol");
		medicine.setPharmacy(pharmacy);
		medicine.setGstRate(BigDecimal.ZERO);

		earlierBatch = new MedicineBatch();
		earlierBatch.setId(201L);
		earlierBatch.setMedicine(medicine);
		earlierBatch.setPharmacy(pharmacy);
		earlierBatch.setBatchNumber("BATCH-001");
		earlierBatch.setQuantity(5);
		earlierBatch.setExpiryDate(LocalDate.now().plusDays(30));
		earlierBatch.setSellingPrice(new BigDecimal("10.00"));

		laterBatch = new MedicineBatch();
		laterBatch.setId(202L);
		laterBatch.setMedicine(medicine);
		laterBatch.setPharmacy(pharmacy);
		laterBatch.setBatchNumber("BATCH-002");
		laterBatch.setQuantity(10);
		laterBatch.setExpiryDate(LocalDate.now().plusDays(60));
		laterBatch.setSellingPrice(new BigDecimal("10.00"));

		savedItems = new ArrayList<>();
		savedPayments = new ArrayList<>();
		savedMovements = new ArrayList<>();
	}

	@Test
	void createSale_ShouldSelectEarliestExpiryBatch_WhenAutomaticFEFOIsSelected() {

		// Arrange

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(currentUserService.getCurrentUser()).thenReturn(user);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L)).thenReturn(Optional.of(medicine));

		// Deliberately provide the later-expiring batch first.
		// The service should sort batches using FEFO.
		when(medicineBatchRepository.findByMedicine_IdAndPharmacy_IdAndIsDeletedFalse(100L, 1L))
				.thenReturn(Arrays.asList(laterBatch, earlierBatch));

		when(medicineBatchRepository.findByIdAndPharmacyIdAndIsDeletedFalseForUpdate(201L, 1L))
				.thenReturn(Optional.of(earlierBatch));

		when(saleRepository.existsByPharmacy_IdAndInvoiceNumber(eq(1L), anyString())).thenReturn(false);

		when(saleRepository.save(any(Sale.class))).thenAnswer(invocation -> {
			Sale sale = invocation.getArgument(0);
			sale.setId(500L);
			return sale;
		});

		when(saleItemRepository.save(any(SaleItem.class))).thenAnswer(invocation -> {
			SaleItem item = invocation.getArgument(0);
			savedItems.add(item);
			return item;
		});

		when(salePaymentRepository.save(any(SalePayment.class))).thenAnswer(invocation -> {
			SalePayment payment = invocation.getArgument(0);
			savedPayments.add(payment);
			return payment;
		});

		when(medicineBatchRepository.save(any(MedicineBatch.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		when(stockMovementRepository.save(any(StockMovement.class))).thenAnswer(invocation -> {
			StockMovement movement = invocation.getArgument(0);
			savedMovements.add(movement);
			return movement;
		});

		when(saleItemRepository.findBySale_IdAndSale_Pharmacy_Id(500L, 1L)).thenAnswer(invocation -> savedItems);

		when(salePaymentRepository.findBySale_IdAndSale_Pharmacy_Id(500L, 1L)).thenAnswer(invocation -> savedPayments);

		// Build request
		SaleItemRequest itemRequest = new SaleItemRequest();
		itemRequest.setMedicineId(100L);
		itemRequest.setQuantity(2);
		itemRequest.setBatchSelectionMode(BatchSelectionMode.AUTOMATIC_FEFO);

		SalePaymentRequest paymentRequest = new SalePaymentRequest();
		paymentRequest.setPaymentMethod(PaymentMethod.CASH);
		paymentRequest.setAmount(new BigDecimal("20.00"));

		SaleRequest request = new SaleRequest();
		request.setItems(List.of(itemRequest));
		request.setPayments(List.of(paymentRequest));
		request.setDiscountAmount(BigDecimal.ZERO);

		// Act
		SaleResponse response = saleService.createSale(request);

		// Assert

		assertNotNull(response);

		assertEquals(SaleStatus.COMPLETED, response.getSaleStatus());

		assertEquals(0, new BigDecimal("20.00").compareTo(response.getSubtotal()));

		assertEquals(0, new BigDecimal("20.00").compareTo(response.getTotalAmount()));

		// FEFO: earliest-expiring batch should be selected.
		assertEquals(3, earlierBatch.getQuantity());

		// Later-expiring batch should remain untouched.
		assertEquals(10, laterBatch.getQuantity());

		assertEquals(1, savedItems.size());

		assertEquals(201L, savedItems.get(0).getBatch().getId());

		assertEquals(2, savedItems.get(0).getQuantity());

		assertEquals(1, savedPayments.size());

		assertEquals(PaymentMethod.CASH, savedPayments.get(0).getPaymentMethod());

		assertEquals(1, savedMovements.size());

		assertEquals(StockMovementType.STOCK_OUT, savedMovements.get(0).getMovementType());

		assertEquals(2, savedMovements.get(0).getQuantity());

		verify(saleRepository, times(1)).save(any(Sale.class));

		verify(saleItemRepository, times(1)).save(any(SaleItem.class));

		verify(salePaymentRepository, times(1)).save(any(SalePayment.class));

		verify(stockMovementRepository, times(1)).save(any(StockMovement.class));
	}

	@Test
	void createSale_ShouldThrowException_WhenStockIsInsufficient() {

		// Arrange

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(currentUserService.getCurrentUser()).thenReturn(user);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L)).thenReturn(Optional.of(medicine));

		// Only 5 usable units are available.
		when(medicineBatchRepository.findByMedicine_IdAndPharmacy_IdAndIsDeletedFalse(100L, 1L))
				.thenReturn(new ArrayList<>(List.of(earlierBatch)));

		when(medicineBatchRepository.findByIdAndPharmacyIdAndIsDeletedFalseForUpdate(201L, 1L))
				.thenReturn(Optional.of(earlierBatch));

		// Request 10 units.
		SaleItemRequest itemRequest = new SaleItemRequest();
		itemRequest.setMedicineId(100L);
		itemRequest.setQuantity(10);
		itemRequest.setBatchSelectionMode(BatchSelectionMode.AUTOMATIC_FEFO);

		SaleRequest request = new SaleRequest();
		request.setItems(List.of(itemRequest));
		request.setDiscountAmount(BigDecimal.ZERO);

		// Act & Assert

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> saleService.createSale(request));

		assertEquals("Insufficient usable stock for Paracetamol. Shortage: 5", exception.getMessage());

		// Verify stock has not been changed.
		assertEquals(5, earlierBatch.getQuantity());

		// Verify no sale-related records were saved.
		verify(saleRepository, never()).save(any(Sale.class));

		verify(saleItemRepository, never()).save(any(SaleItem.class));

		verify(salePaymentRepository, never()).save(any(SalePayment.class));

		verify(stockMovementRepository, never()).save(any(StockMovement.class));

		verify(medicineBatchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void createSale_ShouldRejectExpiredBatches_WhenAutomaticFEFOIsSelected() {

		// Arrange

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(currentUserService.getCurrentUser()).thenReturn(user);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L)).thenReturn(Optional.of(medicine));

		MedicineBatch expiredBatch = new MedicineBatch();
		expiredBatch.setId(203L);
		expiredBatch.setMedicine(medicine);
		expiredBatch.setPharmacy(pharmacy);
		expiredBatch.setBatchNumber("EXPIRED-001");
		expiredBatch.setQuantity(10);
		expiredBatch.setExpiryDate(LocalDate.now().minusDays(1));
		expiredBatch.setSellingPrice(new BigDecimal("10.00"));

		when(medicineBatchRepository.findByMedicine_IdAndPharmacy_IdAndIsDeletedFalse(100L, 1L))
				.thenReturn(new ArrayList<>(List.of(expiredBatch)));

		when(medicineBatchRepository.findByIdAndPharmacyIdAndIsDeletedFalseForUpdate(203L, 1L))
				.thenReturn(Optional.of(expiredBatch));

		SaleItemRequest itemRequest = new SaleItemRequest();
		itemRequest.setMedicineId(100L);
		itemRequest.setQuantity(2);
		itemRequest.setBatchSelectionMode(BatchSelectionMode.AUTOMATIC_FEFO);

		SaleRequest request = new SaleRequest();
		request.setItems(List.of(itemRequest));
		request.setDiscountAmount(BigDecimal.ZERO);

		// Act & Assert

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> saleService.createSale(request));

		assertEquals("Insufficient usable stock for Paracetamol. Shortage: 2", exception.getMessage());

		// Expired batch stock must remain unchanged.
		assertEquals(10, expiredBatch.getQuantity());

		verify(saleRepository, never()).save(any(Sale.class));
		verify(saleItemRepository, never()).save(any(SaleItem.class));
		verify(salePaymentRepository, never()).save(any(SalePayment.class));
		verify(stockMovementRepository, never()).save(any(StockMovement.class));
		verify(medicineBatchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void createSale_ShouldUseSelectedBatch_WhenManualSelectionIsUsed() {

		// Arrange

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(currentUserService.getCurrentUser()).thenReturn(user);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L)).thenReturn(Optional.of(medicine));

		when(medicineBatchRepository.findByIdAndPharmacyIdAndIsDeletedFalseForUpdate(202L, 1L))
				.thenReturn(Optional.of(laterBatch));

		when(saleRepository.existsByPharmacy_IdAndInvoiceNumber(eq(1L), anyString())).thenReturn(false);

		when(saleRepository.save(any(Sale.class))).thenAnswer(invocation -> {
			Sale sale = invocation.getArgument(0);
			sale.setId(501L);
			return sale;
		});

		when(saleItemRepository.save(any(SaleItem.class))).thenAnswer(invocation -> {
			SaleItem item = invocation.getArgument(0);
			savedItems.add(item);
			return item;
		});

		when(salePaymentRepository.save(any(SalePayment.class))).thenAnswer(invocation -> {
			SalePayment payment = invocation.getArgument(0);
			savedPayments.add(payment);
			return payment;
		});

		when(medicineBatchRepository.save(any(MedicineBatch.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		when(stockMovementRepository.save(any(StockMovement.class))).thenAnswer(invocation -> {
			StockMovement movement = invocation.getArgument(0);
			savedMovements.add(movement);
			return movement;
		});

		when(saleItemRepository.findBySale_IdAndSale_Pharmacy_Id(501L, 1L)).thenAnswer(invocation -> savedItems);

		when(salePaymentRepository.findBySale_IdAndSale_Pharmacy_Id(501L, 1L)).thenAnswer(invocation -> savedPayments);

		ManualBatchAllocationRequest manualAllocation = new ManualBatchAllocationRequest();

		manualAllocation.setBatchId(202L);
		manualAllocation.setQuantity(3);

		SaleItemRequest itemRequest = new SaleItemRequest();
		itemRequest.setMedicineId(100L);
		itemRequest.setQuantity(3);
		itemRequest.setBatchSelectionMode(BatchSelectionMode.MANUAL);
		itemRequest.setManualAllocations(List.of(manualAllocation));

		SalePaymentRequest paymentRequest = new SalePaymentRequest();
		paymentRequest.setPaymentMethod(PaymentMethod.CASH);
		paymentRequest.setAmount(new BigDecimal("30.00"));

		SaleRequest request = new SaleRequest();
		request.setItems(List.of(itemRequest));
		request.setPayments(List.of(paymentRequest));
		request.setDiscountAmount(BigDecimal.ZERO);

		// Act

		SaleResponse response = saleService.createSale(request);

		// Assert

		assertNotNull(response);

		assertEquals(SaleStatus.COMPLETED, response.getSaleStatus());

		// Manually selected Batch B should decrease from 10 to 7.
		assertEquals(7, laterBatch.getQuantity());

		// Batch A must remain unchanged.
		assertEquals(5, earlierBatch.getQuantity());

		assertEquals(1, savedItems.size());

		assertEquals(202L, savedItems.get(0).getBatch().getId());

		assertEquals(3, savedItems.get(0).getQuantity());

		assertEquals(1, savedPayments.size());

		assertEquals(1, savedMovements.size());

		assertEquals(StockMovementType.STOCK_OUT, savedMovements.get(0).getMovementType());

		assertEquals(3, savedMovements.get(0).getQuantity());
	}

	@Test
	void createSale_ShouldRejectSale_WhenPaymentAmountDoesNotMatchTotal() {

		// Arrange

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(currentUserService.getCurrentUser()).thenReturn(user);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L)).thenReturn(Optional.of(medicine));

		when(medicineBatchRepository.findByMedicine_IdAndPharmacy_IdAndIsDeletedFalse(100L, 1L))
				.thenReturn(new ArrayList<>(List.of(earlierBatch)));

		when(medicineBatchRepository.findByIdAndPharmacyIdAndIsDeletedFalseForUpdate(201L, 1L))
				.thenReturn(Optional.of(earlierBatch));

		SaleItemRequest itemRequest = new SaleItemRequest();
		itemRequest.setMedicineId(100L);
		itemRequest.setQuantity(2);
		itemRequest.setBatchSelectionMode(BatchSelectionMode.AUTOMATIC_FEFO);

		SalePaymentRequest paymentRequest = new SalePaymentRequest();
		paymentRequest.setPaymentMethod(PaymentMethod.CASH);
		paymentRequest.setAmount(new BigDecimal("15.00"));

		SaleRequest request = new SaleRequest();
		request.setItems(List.of(itemRequest));
		request.setPayments(List.of(paymentRequest));
		request.setDiscountAmount(BigDecimal.ZERO);

		// Act & Assert

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> saleService.createSale(request));

		// Verify stock has not been changed.
		assertEquals(5, earlierBatch.getQuantity());

		// Verify no sale-related records were saved.
		verify(saleRepository, never()).save(any(Sale.class));
		verify(saleItemRepository, never()).save(any(SaleItem.class));
		verify(salePaymentRepository, never()).save(any(SalePayment.class));
		verify(stockMovementRepository, never()).save(any(StockMovement.class));
		verify(medicineBatchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void createSale_ShouldRejectNegativeDiscount() {

		// Arrange
		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(currentUserService.getCurrentUser()).thenReturn(user);

		SaleRequest request = new SaleRequest();
		request.setDiscountAmount(new BigDecimal("-10.00"));

		// Act & Assert
		assertThrows(IllegalArgumentException.class, () -> saleService.createSale(request));

		// Verify no database records were saved.
		verify(saleRepository, never()).save(any(Sale.class));
		verify(saleItemRepository, never()).save(any(SaleItem.class));
		verify(salePaymentRepository, never()).save(any(SalePayment.class));
		verify(stockMovementRepository, never()).save(any(StockMovement.class));
		verify(medicineBatchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void createSale_ShouldRejectDiscountGreaterThanSubtotal() {

		// Arrange
		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(currentUserService.getCurrentUser()).thenReturn(user);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L)).thenReturn(Optional.of(medicine));

		when(medicineBatchRepository.findByMedicine_IdAndPharmacy_IdAndIsDeletedFalse(100L, 1L))
				.thenReturn(new ArrayList<>(List.of(earlierBatch)));

		when(medicineBatchRepository.findByIdAndPharmacyIdAndIsDeletedFalseForUpdate(201L, 1L))
				.thenReturn(Optional.of(earlierBatch));

		SaleItemRequest itemRequest = new SaleItemRequest();
		itemRequest.setMedicineId(100L);
		itemRequest.setQuantity(2);
		itemRequest.setBatchSelectionMode(BatchSelectionMode.AUTOMATIC_FEFO);

		SaleRequest request = new SaleRequest();
		request.setItems(List.of(itemRequest));
		request.setDiscountAmount(new BigDecimal("25.00"));

		// Act & Assert

		assertThrows(IllegalArgumentException.class, () -> saleService.createSale(request));

		// Stock must remain unchanged.
		assertEquals(5, earlierBatch.getQuantity());

		// No database records should be saved.
		verify(saleRepository, never()).save(any(Sale.class));
		verify(saleItemRepository, never()).save(any(SaleItem.class));
		verify(salePaymentRepository, never()).save(any(SalePayment.class));
		verify(stockMovementRepository, never()).save(any(StockMovement.class));
		verify(medicineBatchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void createSale_ShouldRejectManualAllocations_WhenAllocatedQuantityDoesNotMatchRequestedQuantity() {

		// Arrange
		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(currentUserService.getCurrentUser()).thenReturn(user);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L)).thenReturn(Optional.of(medicine));

		ManualBatchAllocationRequest allocation = new ManualBatchAllocationRequest();

		allocation.setBatchId(202L);
		allocation.setQuantity(2);

		SaleItemRequest itemRequest = new SaleItemRequest();
		itemRequest.setMedicineId(100L);
		itemRequest.setQuantity(3);
		itemRequest.setBatchSelectionMode(BatchSelectionMode.MANUAL);
		itemRequest.setManualAllocations(List.of(allocation));

		SaleRequest request = new SaleRequest();
		request.setItems(List.of(itemRequest));
		request.setDiscountAmount(BigDecimal.ZERO);

		// Act & Assert

		assertThrows(IllegalArgumentException.class, () -> saleService.createSale(request));

		// No stock changes or database writes.
		assertEquals(5, earlierBatch.getQuantity());
		assertEquals(10, laterBatch.getQuantity());

		verify(saleRepository, never()).save(any(Sale.class));
		verify(saleItemRepository, never()).save(any(SaleItem.class));
		verify(salePaymentRepository, never()).save(any(SalePayment.class));
		verify(stockMovementRepository, never()).save(any(StockMovement.class));
		verify(medicineBatchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void createSale_ShouldRejectDuplicateBatchIds_WhenManualSelectionIsUsed() {

		// Arrange

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(currentUserService.getCurrentUser()).thenReturn(user);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L)).thenReturn(Optional.of(medicine));

		ManualBatchAllocationRequest allocation1 = new ManualBatchAllocationRequest();
		allocation1.setBatchId(202L);
		allocation1.setQuantity(2);

		ManualBatchAllocationRequest allocation2 = new ManualBatchAllocationRequest();
		allocation2.setBatchId(202L);
		allocation2.setQuantity(3);

		SaleItemRequest itemRequest = new SaleItemRequest();
		itemRequest.setMedicineId(100L);
		itemRequest.setQuantity(5);
		itemRequest.setBatchSelectionMode(BatchSelectionMode.MANUAL);
		itemRequest.setManualAllocations(List.of(allocation1, allocation2));

		SaleRequest request = new SaleRequest();
		request.setItems(List.of(itemRequest));
		request.setDiscountAmount(BigDecimal.ZERO);

		// Act & Assert

		assertThrows(IllegalArgumentException.class, () -> saleService.createSale(request));

		// Verify stock remains unchanged.
		assertEquals(5, earlierBatch.getQuantity());
		assertEquals(10, laterBatch.getQuantity());

		// Verify no database writes occurred.
		verify(saleRepository, never()).save(any(Sale.class));
		verify(saleItemRepository, never()).save(any(SaleItem.class));
		verify(salePaymentRepository, never()).save(any(SalePayment.class));
		verify(stockMovementRepository, never()).save(any(StockMovement.class));
		verify(medicineBatchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void createSale_ShouldRejectManualAllocation_WhenBatchStockIsInsufficient() {

		// Arrange

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(currentUserService.getCurrentUser()).thenReturn(user);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L)).thenReturn(Optional.of(medicine));

		when(medicineBatchRepository.findByIdAndPharmacyIdAndIsDeletedFalseForUpdate(202L, 1L))
				.thenReturn(Optional.of(laterBatch));

		ManualBatchAllocationRequest allocation = new ManualBatchAllocationRequest();

		allocation.setBatchId(202L);
		allocation.setQuantity(12);

		SaleItemRequest itemRequest = new SaleItemRequest();
		itemRequest.setMedicineId(100L);
		itemRequest.setQuantity(12);
		itemRequest.setBatchSelectionMode(BatchSelectionMode.MANUAL);
		itemRequest.setManualAllocations(List.of(allocation));

		SaleRequest request = new SaleRequest();
		request.setItems(List.of(itemRequest));
		request.setDiscountAmount(BigDecimal.ZERO);

		// Act & Assert

		assertThrows(IllegalArgumentException.class, () -> saleService.createSale(request));

		// Verify neither batch was modified.
		assertEquals(5, earlierBatch.getQuantity());
		assertEquals(10, laterBatch.getQuantity());

		// Verify no records were saved.
		verify(saleRepository, never()).save(any(Sale.class));
		verify(saleItemRepository, never()).save(any(SaleItem.class));
		verify(salePaymentRepository, never()).save(any(SalePayment.class));
		verify(stockMovementRepository, never()).save(any(StockMovement.class));
		verify(medicineBatchRepository, never()).save(any(MedicineBatch.class));
	}

	@Test
	void cancelSale_ShouldRestoreBatchStock_WhenSaleIsCancelled() {

		// Arrange

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		Sale sale = new Sale();
		sale.setId(500L);
		sale.setPharmacy(pharmacy);
		sale.setInvoiceNumber("INV-1-20261128-TEST1234");
		sale.setSaleStatus(SaleStatus.COMPLETED);
		sale.setSubtotal(new BigDecimal("20.00"));
		sale.setDiscountAmount(BigDecimal.ZERO);
		sale.setTaxAmount(BigDecimal.ZERO);
		sale.setTotalAmount(new BigDecimal("20.00"));

		// Batch currently has 3 units because 2 units were sold.
		earlierBatch.setQuantity(3);

		SaleItem saleItem = new SaleItem();
		saleItem.setSale(sale);
		saleItem.setMedicine(medicine);
		saleItem.setBatch(earlierBatch);
		saleItem.setQuantity(2);
		saleItem.setUnitPrice(new BigDecimal("10.00"));
		saleItem.setDiscountAmount(BigDecimal.ZERO);
		saleItem.setGstRate(BigDecimal.ZERO);
		saleItem.setTaxAmount(BigDecimal.ZERO);
		saleItem.setLineTotal(new BigDecimal("20.00"));

		when(saleRepository.findByIdAndPharmacyIdForUpdate(500L, 1L)).thenReturn(Optional.of(sale));

		when(saleItemRepository.findBySale_IdAndSale_Pharmacy_Id(500L, 1L)).thenReturn(List.of(saleItem));

		when(medicineBatchRepository.findByIdAndPharmacyIdAndIsDeletedFalseForUpdate(201L, 1L))
				.thenReturn(Optional.of(earlierBatch));

		when(medicineBatchRepository.save(any(MedicineBatch.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		when(stockMovementRepository.save(any(StockMovement.class))).thenAnswer(invocation -> {
			StockMovement movement = invocation.getArgument(0);
			savedMovements.add(movement);
			return movement;
		});

		when(saleRepository.save(any(Sale.class))).thenAnswer(invocation -> invocation.getArgument(0));

		when(saleItemRepository.findBySale_IdAndSale_Pharmacy_Id(500L, 1L)).thenReturn(List.of(saleItem));

		when(salePaymentRepository.findBySale_IdAndSale_Pharmacy_Id(500L, 1L)).thenReturn(List.of());

		// Act

		SaleResponse response = saleService.cancelSale(500L);

		// Assert

		assertNotNull(response);

		assertEquals(SaleStatus.CANCELLED, sale.getSaleStatus());

		// Stock should be restored from 3 to 5.
		assertEquals(5, earlierBatch.getQuantity());

		// Verify stock movement.
		assertEquals(1, savedMovements.size());

		StockMovement movement = savedMovements.get(0);

		assertEquals(StockMovementType.STOCK_IN, movement.getMovementType());

		assertEquals(2, movement.getQuantity());

		assertEquals("Sale cancelled - stock restored", movement.getReason());

		assertEquals(sale.getInvoiceNumber(), movement.getReferenceNumber());

		// Verify persistence operations.
		verify(medicineBatchRepository, times(1)).save(earlierBatch);

		verify(stockMovementRepository, times(1)).save(any(StockMovement.class));

		verify(saleRepository, times(1)).save(sale);
	}

	@Test
	void cancelSale_ShouldThrowException_WhenSaleIsAlreadyCancelled() {

		// Arrange

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		Sale sale = new Sale();
		sale.setId(500L);
		sale.setPharmacy(pharmacy);
		sale.setSaleStatus(SaleStatus.CANCELLED);

		when(saleRepository.findByIdAndPharmacyIdForUpdate(500L, 1L)).thenReturn(Optional.of(sale));

		int originalStock = earlierBatch.getQuantity();

		// Act & Assert

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> saleService.cancelSale(500L));

		assertEquals("This sale has already been cancelled.", exception.getMessage());

		// Stock must not change.
		assertEquals(originalStock, earlierBatch.getQuantity());

		// No restoration or persistence should occur.
		verify(saleItemRepository, never()).findBySale_IdAndSale_Pharmacy_Id(anyLong(), anyLong());

		verify(medicineBatchRepository, never()).save(any(MedicineBatch.class));

		verify(stockMovementRepository, never()).save(any(StockMovement.class));

		verify(saleRepository, never()).save(any(Sale.class));
	}

	@Test
	void cancelSale_ShouldThrowException_WhenSaleDoesNotExist() {

		// Arrange

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(saleRepository.findByIdAndPharmacyIdForUpdate(999L, 1L)).thenReturn(Optional.empty());

		// Act & Assert

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> saleService.cancelSale(999L));

		assertEquals("Sale not found with id: 999", exception.getMessage());

		// Verify no stock or sale records were modified.
		verify(saleItemRepository, never()).findBySale_IdAndSale_Pharmacy_Id(anyLong(), anyLong());

		verify(medicineBatchRepository, never()).save(any(MedicineBatch.class));

		verify(stockMovementRepository, never()).save(any(StockMovement.class));

		verify(saleRepository, never()).save(any(Sale.class));
	}

	@Test
	void getSaleById_ShouldThrowException_WhenSaleBelongsToAnotherPharmacy() {

		// Arrange
		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(saleRepository.findByIdAndPharmacy_Id(500L, 1L)).thenReturn(Optional.empty());

		// Act & Assert
		EntityNotFoundException exception = assertThrows(EntityNotFoundException.class,
				() -> saleService.getSaleById(500L));

		assertEquals("Sale not found.", exception.getMessage());

		// Verify tenant-scoped lookup.
		verify(saleRepository).findByIdAndPharmacy_Id(500L, 1L);

		// Verify that no sale details were retrieved.
		verify(saleItemRepository, never()).findBySale_IdAndSale_Pharmacy_Id(anyLong(), anyLong());

		verify(salePaymentRepository, never()).findBySale_IdAndSale_Pharmacy_Id(anyLong(), anyLong());
	}

	@Test
	void createSale_ShouldRejectSale_WhenQuantityIsZero() {

		// Arrange
		// Arrange
		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(currentUserService.getCurrentUser()).thenReturn(user);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L)).thenReturn(Optional.of(medicine));

		SaleRequest request = new SaleRequest();

		SaleItemRequest itemRequest = new SaleItemRequest();
		itemRequest.setMedicineId(100L);
		itemRequest.setQuantity(0);
		itemRequest.setBatchSelectionMode(BatchSelectionMode.AUTOMATIC_FEFO);

		request.setItems(List.of(itemRequest));

		// Act & Assert
		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> saleService.createSale(request));

		assertEquals("Requested quantity must be greater than zero.", exception.getMessage());

		// Verify that no stock or sale records were modified.
		verify(medicineBatchRepository, never()).save(any(MedicineBatch.class));

		verify(stockMovementRepository, never()).save(any(StockMovement.class));

		verify(saleRepository, never()).save(any(Sale.class));
	}

	@Test
	void createSale_ShouldRejectSale_WhenQuantityIsNegative() {

		// Arrange
		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(currentUserService.getCurrentUser()).thenReturn(user);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L)).thenReturn(Optional.of(medicine));

		SaleRequest request = new SaleRequest();

		SaleItemRequest itemRequest = new SaleItemRequest();
		itemRequest.setMedicineId(100L);
		itemRequest.setQuantity(-5);
		itemRequest.setBatchSelectionMode(BatchSelectionMode.AUTOMATIC_FEFO);

		request.setItems(List.of(itemRequest));

		// Act & Assert
		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> saleService.createSale(request));

		assertEquals("Requested quantity must be greater than zero.", exception.getMessage());

		verify(medicineBatchRepository, never()).save(any(MedicineBatch.class));

		verify(stockMovementRepository, never()).save(any(StockMovement.class));

		verify(saleRepository, never()).save(any(Sale.class));
	}

}
