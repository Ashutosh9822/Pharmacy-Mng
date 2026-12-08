package com.becoder.serviceImpl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.becoder.dto.MedicineRequest;
import com.becoder.dto.MedicineResponse;
import com.becoder.entity.Category;
import com.becoder.entity.Medicine;
import com.becoder.entity.Pharmacy;
import com.becoder.entity.User;
import com.becoder.exception.CategoryNotFoundException;
import com.becoder.exception.DuplicateBarcodeException;
import com.becoder.exception.MedicineNotFoundException;
import com.becoder.repository.CategoryRepository;
import com.becoder.repository.MedicineRepository;
import com.becoder.service.CurrentUserService;

@ExtendWith(MockitoExtension.class)
class MedicineServiceImplTest {

	@Mock
	private MedicineRepository medicineRepository;

	@Mock
	private CategoryRepository categoryRepository;

	@Mock
	private CurrentUserService currentUserService;

	@InjectMocks
	private MedicineServiceImpl medicineService;

	private Pharmacy pharmacy;
	private User user;
	private Category category;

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

		category = new Category();
		category.setId(20L);
		category.setName("Analgesics");
		category.setActive(true);
		category.setDeleted(false);
	}

	@Test
	void createMedicine_ShouldCreateMedicineSuccessfully() {

		// Arrange
		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(currentUserService.getCurrentUser()).thenReturn(user);

		when(categoryRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L)).thenReturn(Optional.of(category));

		when(medicineRepository.existsByBarcodeIgnoreCaseAndPharmacy_IdAndIsDeletedFalse("123456789", 1L))
				.thenReturn(false);

		when(medicineRepository.save(any(Medicine.class))).thenAnswer(invocation -> {
			Medicine savedMedicine = invocation.getArgument(0);
			savedMedicine.setId(100L);
			return savedMedicine;
		});

		MedicineRequest request = new MedicineRequest();

		request.setName("  Paracetamol  ");
		request.setGenericName("Paracetamol");
		request.setBrand("Dolo");
		request.setDosageForm("Tablet");
		request.setStrength("650mg");
		request.setBarcode(" 123456789 ");
		request.setDescription("Pain relief medicine");
		request.setCategoryId(20L);
		request.setHsnCode("30049099");
		request.setGstRate(new BigDecimal("5.00"));
		request.setIsActive(true);

		// Act
		MedicineResponse response = medicineService.createMedicine(request);

		// Assert
		assertNotNull(response);

		assertEquals(100L, response.getId());
		assertEquals("Paracetamol", response.getName());
		assertEquals("Paracetamol", response.getGenericName());
		assertEquals("Dolo", response.getBrand());
		assertEquals("Tablet", response.getDosageForm());
		assertEquals("650mg", response.getStrength());
		assertEquals("123456789", response.getBarcode());
		assertEquals(20L, response.getCategoryId());
		assertEquals("Analgesics", response.getCategoryName());
		assertEquals("30049099", response.getHsnCode());
		assertEquals(new BigDecimal("5.00"), response.getGstRate());
		assertTrue(response.isActive());
		assertFalse(response.isDeleted());

		// Verify pharmacy assignment and persistence.
		verify(medicineRepository).save(any(Medicine.class));

		verify(medicineRepository).existsByBarcodeIgnoreCaseAndPharmacy_IdAndIsDeletedFalse("123456789", 1L);

		verify(categoryRepository).findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L);
	}

	@Test
	void createMedicine_ShouldThrowException_WhenBarcodeAlreadyExists() {

		// Arrange
		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(categoryRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L)).thenReturn(Optional.of(category));

		when(medicineRepository.existsByBarcodeIgnoreCaseAndPharmacy_IdAndIsDeletedFalse("123456789", 1L))
				.thenReturn(true);

		MedicineRequest request = new MedicineRequest();

		request.setName("Paracetamol");
		request.setCategoryId(20L);
		request.setBarcode("123456789");

		// Act & Assert
		DuplicateBarcodeException exception = assertThrows(DuplicateBarcodeException.class,
				() -> medicineService.createMedicine(request));

		assertEquals("A medicine with barcode '123456789' already exists in this pharmacy", exception.getMessage());

		// Verify that no medicine was saved.
		verify(medicineRepository, never()).save(any(Medicine.class));
	}

	@Test
	void createMedicine_ShouldThrowException_WhenCategoryIsNotFoundOrInactive() {

		// Arrange
		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(categoryRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L)).thenReturn(Optional.empty());

		MedicineRequest request = new MedicineRequest();

		request.setName("Paracetamol");
		request.setCategoryId(20L);
		request.setBarcode("123456789");

		// Act & Assert
		CategoryNotFoundException exception = assertThrows(CategoryNotFoundException.class,
				() -> medicineService.createMedicine(request));

		assertEquals("Active category not found with id: 20", exception.getMessage());

		// Verify that barcode validation and medicine saving never happen.
		verify(medicineRepository, never()).existsByBarcodeIgnoreCaseAndPharmacy_IdAndIsDeletedFalse(anyString(),
				anyLong());

		verify(medicineRepository, never()).save(any(Medicine.class));
	}

	@Test
	void createMedicine_ShouldThrowException_WhenCategoryIsInactive() {

		// Arrange
		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		category.setActive(false);

		when(categoryRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L)).thenReturn(Optional.of(category));

		MedicineRequest request = new MedicineRequest();

		request.setName("Paracetamol");
		request.setCategoryId(20L);
		request.setBarcode("123456789");

		// Act & Assert
		CategoryNotFoundException exception = assertThrows(CategoryNotFoundException.class,
				() -> medicineService.createMedicine(request));

		assertEquals("Active category not found with id: 20", exception.getMessage());

		// Verify that no barcode validation or persistence occurred.
		verify(medicineRepository, never()).existsByBarcodeIgnoreCaseAndPharmacy_IdAndIsDeletedFalse(anyString(),
				anyLong());

		verify(medicineRepository, never()).save(any(Medicine.class));
	}

	@Test
	void createMedicine_ShouldApplyDefaultValues_WhenOptionalFieldsAreNull() {

		// Arrange
		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(currentUserService.getCurrentUser()).thenReturn(user);

		when(categoryRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L)).thenReturn(Optional.of(category));

		when(medicineRepository.save(any(Medicine.class))).thenAnswer(invocation -> {
			Medicine savedMedicine = invocation.getArgument(0);
			savedMedicine.setId(101L);
			return savedMedicine;
		});

		MedicineRequest request = new MedicineRequest();

		request.setName("Vitamin C");
		request.setCategoryId(20L);

		// Optional fields intentionally left null.

		// Act
		MedicineResponse response = medicineService.createMedicine(request);

		// Assert
		assertNotNull(response);

		assertEquals(101L, response.getId());
		assertEquals("Vitamin C", response.getName());
		assertNull(response.getBarcode());

		assertEquals(BigDecimal.ZERO, response.getGstRate());

		assertTrue(response.isActive());
		assertFalse(response.isDeleted());

		verify(medicineRepository).save(any(Medicine.class));

		// Blank barcode should not trigger duplicate checking.
		verify(medicineRepository, never()).existsByBarcodeIgnoreCaseAndPharmacy_IdAndIsDeletedFalse(anyString(),
				anyLong());
	}

	@Test
	void updateMedicine_ShouldUpdateSuccessfully_AndPreserveOptionalFields() {

		// Arrange
		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		Medicine existingMedicine = new Medicine();
		existingMedicine.setId(100L);
		existingMedicine.setName("Old Medicine");
		existingMedicine.setBarcode("OLD123");
		existingMedicine.setCategory(category);
		existingMedicine.setPharmacy(pharmacy);
		existingMedicine.setActive(true);
		existingMedicine.setDeleted(false);
		existingMedicine.setHsnCode("30049099");
		existingMedicine.setGstRate(new BigDecimal("5.00"));

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L))
				.thenReturn(Optional.of(existingMedicine));

		when(categoryRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L)).thenReturn(Optional.of(category));

		when(medicineRepository.existsByBarcodeIgnoreCaseAndIdNotAndPharmacy_IdAndIsDeletedFalse("NEW123", 100L, 1L))
				.thenReturn(false);

		when(medicineRepository.save(any(Medicine.class))).thenAnswer(invocation -> invocation.getArgument(0));

		MedicineRequest request = new MedicineRequest();

		request.setName("  Updated Paracetamol  ");
		request.setGenericName("Paracetamol");
		request.setBrand("Dolo");
		request.setDosageForm("Tablet");
		request.setStrength("650mg");
		request.setBarcode(" NEW123 ");
		request.setDescription("Updated medicine description");
		request.setCategoryId(20L);

		// HSN, GST and active status intentionally left null.

		// Act
		MedicineResponse response = medicineService.updateMedicine(100L, request);

		// Assert
		assertNotNull(response);

		assertEquals(100L, response.getId());
		assertEquals("Updated Paracetamol", response.getName());
		assertEquals("Paracetamol", response.getGenericName());
		assertEquals("Dolo", response.getBrand());
		assertEquals("Tablet", response.getDosageForm());
		assertEquals("650mg", response.getStrength());
		assertEquals("NEW123", response.getBarcode());
		assertEquals("Updated medicine description", response.getDescription());

		assertEquals("30049099", response.getHsnCode());
		assertEquals(new BigDecimal("5.00"), response.getGstRate());

		assertTrue(response.isActive());
		assertFalse(response.isDeleted());

		verify(medicineRepository).save(existingMedicine);

		verify(medicineRepository).existsByBarcodeIgnoreCaseAndIdNotAndPharmacy_IdAndIsDeletedFalse("NEW123", 100L, 1L);
	}

	@Test
	void updateMedicine_ShouldThrowException_WhenBarcodeAlreadyExists() {

		// Arrange
		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		Medicine existingMedicine = new Medicine();
		existingMedicine.setId(100L);
		existingMedicine.setName("Old Medicine");
		existingMedicine.setCategory(category);
		existingMedicine.setPharmacy(pharmacy);
		existingMedicine.setActive(true);
		existingMedicine.setDeleted(false);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L))
				.thenReturn(Optional.of(existingMedicine));

		when(categoryRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L)).thenReturn(Optional.of(category));

		when(medicineRepository.existsByBarcodeIgnoreCaseAndIdNotAndPharmacy_IdAndIsDeletedFalse("DUPLICATE123", 100L,
				1L)).thenReturn(true);

		MedicineRequest request = new MedicineRequest();

		request.setName("Updated Medicine");
		request.setCategoryId(20L);
		request.setBarcode("DUPLICATE123");

		// Act & Assert
		DuplicateBarcodeException exception = assertThrows(DuplicateBarcodeException.class,
				() -> medicineService.updateMedicine(100L, request));

		assertEquals("A medicine with barcode 'DUPLICATE123' already exists in this pharmacy", exception.getMessage());

		// Verify that the medicine was not saved.
		verify(medicineRepository, never()).save(any(Medicine.class));
	}

	@Test
	void updateMedicine_ShouldThrowException_WhenMedicineDoesNotExistInCurrentPharmacy() {

		// Arrange
		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(999L, 1L)).thenReturn(Optional.empty());

		MedicineRequest request = new MedicineRequest();

		request.setName("Updated Medicine");
		request.setCategoryId(20L);
		request.setBarcode("NEW123");

		// Act & Assert
		MedicineNotFoundException exception = assertThrows(MedicineNotFoundException.class,
				() -> medicineService.updateMedicine(999L, request));

		assertEquals("Medicine not found with id: 999", exception.getMessage());

		// Category and barcode validation should never happen.
		verify(categoryRepository, never()).findByIdAndPharmacy_IdAndIsDeletedFalse(anyLong(), anyLong());

		verify(medicineRepository, never())
				.existsByBarcodeIgnoreCaseAndIdNotAndPharmacy_IdAndIsDeletedFalse(anyString(), anyLong(), anyLong());

		// No medicine should be saved.
		verify(medicineRepository, never()).save(any(Medicine.class));
	}

	@Test
	void deleteMedicine_ShouldSoftDeleteMedicineSuccessfully() {

		Medicine medicine = new Medicine();
		medicine.setId(100L);
		medicine.setName("Paracetamol");
		medicine.setCategory(category);
		medicine.setPharmacy(pharmacy);
		medicine.setActive(true);
		medicine.setDeleted(false);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L)).thenReturn(Optional.of(medicine));

		when(medicineRepository.save(any(Medicine.class))).thenAnswer(invocation -> invocation.getArgument(0));

		medicineService.deleteMedicine(100L);

		assertTrue(medicine.isDeleted());
		assertFalse(medicine.isActive());

		verify(medicineRepository).findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L);

		verify(medicineRepository).save(medicine);
	}

	@Test
	void deleteMedicine_ShouldThrowException_WhenMedicineDoesNotExist() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(999L, 1L)).thenReturn(Optional.empty());

		MedicineNotFoundException exception = assertThrows(MedicineNotFoundException.class,
				() -> medicineService.deleteMedicine(999L));

		assertEquals("Medicine not found with id: 999", exception.getMessage());

		verify(medicineRepository, never()).save(any(Medicine.class));
	}

	@Test
	void getMedicineById_ShouldReturnMedicineSuccessfully() {

		Medicine medicine = new Medicine();
		medicine.setId(100L);
		medicine.setName("Paracetamol");
		medicine.setGenericName("Paracetamol");
		medicine.setBrand("Dolo");
		medicine.setDosageForm("Tablet");
		medicine.setStrength("650mg");
		medicine.setBarcode("123456789");
		medicine.setDescription("Pain relief medicine");
		medicine.setCategory(category);
		medicine.setPharmacy(pharmacy);
		medicine.setActive(true);
		medicine.setDeleted(false);
		medicine.setHsnCode("30049099");
		medicine.setGstRate(new BigDecimal("5.00"));

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L)).thenReturn(Optional.of(medicine));

		MedicineResponse response = medicineService.getMedicineById(100L);

		assertNotNull(response);
		assertEquals(100L, response.getId());
		assertEquals("Paracetamol", response.getName());
		assertEquals("Paracetamol", response.getGenericName());
		assertEquals("Dolo", response.getBrand());
		assertEquals("Tablet", response.getDosageForm());
		assertEquals("650mg", response.getStrength());
		assertEquals("123456789", response.getBarcode());
		assertEquals("Analgesics", response.getCategoryName());
		assertEquals("30049099", response.getHsnCode());
		assertEquals(new BigDecimal("5.00"), response.getGstRate());
		assertTrue(response.isActive());
		assertFalse(response.isDeleted());

		verify(medicineRepository).findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L);
	}

	@Test
	void getMedicineById_ShouldThrowException_WhenMedicineDoesNotExistInCurrentPharmacy() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(200L, 1L)).thenReturn(Optional.empty());

		MedicineNotFoundException exception = assertThrows(MedicineNotFoundException.class,
				() -> medicineService.getMedicineById(200L));

		assertEquals("Medicine not found with id: 200", exception.getMessage());

		verify(medicineRepository).findByIdAndPharmacy_IdAndIsDeletedFalse(200L, 1L);

		verify(medicineRepository, never()).save(any(Medicine.class));
	}

	@Test
	void getAllMedicines_ShouldReturnMedicinesForCurrentPharmacy() {

		Medicine medicine1 = new Medicine();
		medicine1.setId(100L);
		medicine1.setName("Paracetamol");
		medicine1.setGenericName("Paracetamol");
		medicine1.setCategory(category);
		medicine1.setPharmacy(pharmacy);
		medicine1.setActive(true);
		medicine1.setDeleted(false);

		Medicine medicine2 = new Medicine();
		medicine2.setId(101L);
		medicine2.setName("Vitamin C");
		medicine2.setGenericName("Ascorbic Acid");
		medicine2.setCategory(category);
		medicine2.setPharmacy(pharmacy);
		medicine2.setActive(true);
		medicine2.setDeleted(false);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByPharmacy_IdAndIsDeletedFalse(1L))
				.thenReturn(new ArrayList<>(List.of(medicine1, medicine2)));

		List<MedicineResponse> responses = medicineService.getAllMedicines();

		assertNotNull(responses);
		assertEquals(2, responses.size());

		assertEquals("Paracetamol", responses.get(0).getName());
		assertEquals("Vitamin C", responses.get(1).getName());

		verify(medicineRepository).findByPharmacy_IdAndIsDeletedFalse(1L);
	}

	@Test
	void getActiveMedicines_ShouldReturnOnlyActiveMedicinesForCurrentPharmacy() {

		Medicine medicine1 = new Medicine();
		medicine1.setId(100L);
		medicine1.setName("Paracetamol");
		medicine1.setCategory(category);
		medicine1.setPharmacy(pharmacy);
		medicine1.setActive(true);
		medicine1.setDeleted(false);

		Medicine medicine2 = new Medicine();
		medicine2.setId(101L);
		medicine2.setName("Vitamin C");
		medicine2.setCategory(category);
		medicine2.setPharmacy(pharmacy);
		medicine2.setActive(true);
		medicine2.setDeleted(false);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L))
				.thenReturn(new ArrayList<>(List.of(medicine1, medicine2)));

		List<MedicineResponse> responses = medicineService.getActiveMedicines();

		assertNotNull(responses);
		assertEquals(2, responses.size());

		assertTrue(responses.get(0).isActive());
		assertTrue(responses.get(1).isActive());

		assertEquals("Paracetamol", responses.get(0).getName());
		assertEquals("Vitamin C", responses.get(1).getName());

		verify(medicineRepository).findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L);
	}

	@Test
	void updateMedicine_ShouldThrowException_WhenCategoryIsInactive() {

		Medicine existingMedicine = new Medicine();
		existingMedicine.setId(100L);
		existingMedicine.setName("Old Medicine");
		existingMedicine.setCategory(category);
		existingMedicine.setPharmacy(pharmacy);
		existingMedicine.setActive(true);
		existingMedicine.setDeleted(false);

		Category inactiveCategory = new Category();
		inactiveCategory.setId(30L);
		inactiveCategory.setName("Inactive Category");
		inactiveCategory.setActive(false);
		inactiveCategory.setDeleted(false);
		inactiveCategory.setPharmacy(pharmacy);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L))
				.thenReturn(Optional.of(existingMedicine));

		when(categoryRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(30L, 1L))
				.thenReturn(Optional.of(inactiveCategory));

		MedicineRequest request = new MedicineRequest();
		request.setName("Updated Medicine");
		request.setCategoryId(30L);
		request.setBarcode("NEW123");

		CategoryNotFoundException exception = assertThrows(CategoryNotFoundException.class,
				() -> medicineService.updateMedicine(100L, request));

		assertEquals("Active category not found with id: 30", exception.getMessage());

		verify(medicineRepository, never()).save(any(Medicine.class));

		verify(medicineRepository, never())
				.existsByBarcodeIgnoreCaseAndIdNotAndPharmacy_IdAndIsDeletedFalse(anyString(), anyLong(), anyLong());
	}

	@Test
	void updateMedicine_ShouldSkipBarcodeValidation_WhenBarcodeIsNull() {

		Medicine existingMedicine = new Medicine();
		existingMedicine.setId(100L);
		existingMedicine.setName("Old Medicine");
		existingMedicine.setBarcode("OLD123");
		existingMedicine.setCategory(category);
		existingMedicine.setPharmacy(pharmacy);
		existingMedicine.setActive(true);
		existingMedicine.setDeleted(false);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(medicineRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L))
				.thenReturn(Optional.of(existingMedicine));

		when(categoryRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(20L, 1L)).thenReturn(Optional.of(category));

		when(medicineRepository.save(any(Medicine.class))).thenAnswer(invocation -> invocation.getArgument(0));

		MedicineRequest request = new MedicineRequest();
		request.setName("Updated Medicine");
		request.setCategoryId(20L);
		request.setBarcode(null);

		MedicineResponse response = medicineService.updateMedicine(100L, request);

		assertNotNull(response);
		assertEquals("Updated Medicine", response.getName());
		assertEquals("OLD123", response.getBarcode());

		verify(medicineRepository, never())
				.existsByBarcodeIgnoreCaseAndIdNotAndPharmacy_IdAndIsDeletedFalse(anyString(), anyLong(), anyLong());

		verify(medicineRepository).save(existingMedicine);
	}

	
	
}
