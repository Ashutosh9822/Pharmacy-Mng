package com.becoder.serviceImpl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.becoder.dto.SupplierRequest;
import com.becoder.dto.SupplierResponse;
import com.becoder.entity.Pharmacy;
import com.becoder.entity.Supplier;
import com.becoder.entity.User;
import com.becoder.exception.SupplierNotFoundException;
import com.becoder.repository.SupplierRepository;
import com.becoder.service.CurrentUserService;

@ExtendWith(MockitoExtension.class)
class SupplierServiceImplTest {

	@Mock
	private SupplierRepository supplierRepository;

	@Mock
	private CurrentUserService currentUserService;

	@InjectMocks
	private SupplierServiceImpl supplierService;

	private Pharmacy pharmacy;
	private User user;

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
	}

	// Tests will be added below.

	@Test
	void createSupplier_ShouldCreateSupplierSuccessfully() {

		when(currentUserService.getCurrentUser()).thenReturn(user);

		when(supplierRepository.save(any(Supplier.class))).thenAnswer(invocation -> {
			Supplier supplier = invocation.getArgument(0);
			supplier.setId(100L);
			return supplier;
		});

		SupplierRequest request = new SupplierRequest();

		request.setName("  ABC Medical Distributors  ");
		request.setContactPerson("Rajesh Kumar");
		request.setEmail("abc@example.com");
		request.setPhone("9876543210");
		request.setAddress("Bhubaneswar, Odisha");
		request.setLeadTimeDays(5);
		request.setIsActive(true);

		SupplierResponse response = supplierService.createSupplier(request);

		assertNotNull(response);

		assertEquals(100L, response.getId());
		assertEquals("ABC Medical Distributors", response.getName());
		assertEquals("Rajesh Kumar", response.getContactPerson());
		assertEquals("abc@example.com", response.getEmail());
		assertEquals("9876543210", response.getPhone());
		assertEquals("Bhubaneswar, Odisha", response.getAddress());

		assertEquals(5, response.getLeadTimeDays());

		assertTrue(response.isActive());
		assertFalse(response.isDeleted());

		verify(currentUserService).getCurrentUser();
		verify(supplierRepository).save(any(Supplier.class));
	}

	@Test
	void createSupplier_ShouldApplyDefaultValues_WhenOptionalFieldsAreNull() {

		when(currentUserService.getCurrentUser()).thenReturn(user);

		when(supplierRepository.save(any(Supplier.class))).thenAnswer(invocation -> {
			Supplier supplier = invocation.getArgument(0);
			supplier.setId(101L);
			return supplier;
		});

		SupplierRequest request = new SupplierRequest();

		request.setName("XYZ Pharma Distributors");
		request.setContactPerson("Amit Kumar");

		// Intentionally leave leadTimeDays and isActive as null.

		SupplierResponse response = supplierService.createSupplier(request);

		assertNotNull(response);

		assertEquals(101L, response.getId());
		assertEquals("XYZ Pharma Distributors", response.getName());

		assertEquals(7, response.getLeadTimeDays());
		assertTrue(response.isActive());
		assertFalse(response.isDeleted());

		verify(currentUserService).getCurrentUser();
		verify(supplierRepository).save(any(Supplier.class));
	}

	@Test
	void createSupplier_ShouldCreateInactiveSupplier_WhenIsActiveIsFalse() {

		when(currentUserService.getCurrentUser()).thenReturn(user);

		when(supplierRepository.save(any(Supplier.class))).thenAnswer(invocation -> {
			Supplier supplier = invocation.getArgument(0);
			supplier.setId(102L);
			return supplier;
		});

		SupplierRequest request = new SupplierRequest();

		request.setName("Inactive Medical Supplier");
		request.setLeadTimeDays(10);
		request.setIsActive(false);

		SupplierResponse response = supplierService.createSupplier(request);

		assertNotNull(response);

		assertEquals(102L, response.getId());
		assertEquals("Inactive Medical Supplier", response.getName());

		assertEquals(10, response.getLeadTimeDays());
		assertFalse(response.isActive());
		assertFalse(response.isDeleted());

		verify(supplierRepository).save(any(Supplier.class));
	}

	@Test
	void getAllSuppliers_ShouldReturnSuppliersForCurrentPharmacy() {

		Supplier supplier1 = new Supplier();
		supplier1.setId(100L);
		supplier1.setName("ABC Distributors");
		supplier1.setPharmacy(pharmacy);
		supplier1.setLeadTimeDays(5);
		supplier1.setActive(true);
		supplier1.setDeleted(false);

		Supplier supplier2 = new Supplier();
		supplier2.setId(101L);
		supplier2.setName("XYZ Medical Supplies");
		supplier2.setPharmacy(pharmacy);
		supplier2.setLeadTimeDays(7);
		supplier2.setActive(false);
		supplier2.setDeleted(false);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(supplierRepository.findByPharmacy_IdAndIsDeletedFalse(1L))
				.thenReturn(new ArrayList<>(List.of(supplier1, supplier2)));

		List<SupplierResponse> responses = supplierService.getAllSuppliers();

		assertNotNull(responses);
		assertEquals(2, responses.size());

		assertEquals("ABC Distributors", responses.get(0).getName());
		assertEquals("XYZ Medical Supplies", responses.get(1).getName());

		assertEquals(5, responses.get(0).getLeadTimeDays());
		assertEquals(7, responses.get(1).getLeadTimeDays());

		assertTrue(responses.get(0).isActive());
		assertFalse(responses.get(1).isActive());

		assertFalse(responses.get(0).isDeleted());
		assertFalse(responses.get(1).isDeleted());

		verify(currentUserService).getCurrentPharmacyId();

		verify(supplierRepository).findByPharmacy_IdAndIsDeletedFalse(1L);
	}

	@Test
	void getActiveSuppliers_ShouldReturnOnlyActiveSuppliersForCurrentPharmacy() {

		Supplier supplier1 = new Supplier();
		supplier1.setId(100L);
		supplier1.setName("ABC Distributors");
		supplier1.setPharmacy(pharmacy);
		supplier1.setLeadTimeDays(5);
		supplier1.setActive(true);
		supplier1.setDeleted(false);

		Supplier supplier2 = new Supplier();
		supplier2.setId(101L);
		supplier2.setName("XYZ Medical Supplies");
		supplier2.setPharmacy(pharmacy);
		supplier2.setLeadTimeDays(7);
		supplier2.setActive(true);
		supplier2.setDeleted(false);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(supplierRepository.findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L))
				.thenReturn(new ArrayList<>(List.of(supplier1, supplier2)));

		List<SupplierResponse> responses = supplierService.getActiveSuppliers();

		assertNotNull(responses);
		assertEquals(2, responses.size());

		assertEquals("ABC Distributors", responses.get(0).getName());
		assertEquals("XYZ Medical Supplies", responses.get(1).getName());

		assertTrue(responses.get(0).isActive());
		assertTrue(responses.get(1).isActive());

		assertFalse(responses.get(0).isDeleted());
		assertFalse(responses.get(1).isDeleted());

		verify(supplierRepository).findByPharmacy_IdAndIsActiveTrueAndIsDeletedFalse(1L);
	}

	@Test
	void getSupplierById_ShouldReturnSupplierSuccessfully() {

		Supplier supplier = new Supplier();
		supplier.setId(100L);
		supplier.setName("ABC Medical Distributors");
		supplier.setContactPerson("Rajesh Kumar");
		supplier.setEmail("abc@example.com");
		supplier.setPhone("9876543210");
		supplier.setAddress("Bhubaneswar, Odisha");
		supplier.setLeadTimeDays(5);
		supplier.setActive(true);
		supplier.setDeleted(false);
		supplier.setPharmacy(pharmacy);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L)).thenReturn(Optional.of(supplier));

		SupplierResponse response = supplierService.getSupplierById(100L);

		assertNotNull(response);

		assertEquals(100L, response.getId());
		assertEquals("ABC Medical Distributors", response.getName());
		assertEquals("Rajesh Kumar", response.getContactPerson());
		assertEquals("abc@example.com", response.getEmail());
		assertEquals("9876543210", response.getPhone());
		assertEquals("Bhubaneswar, Odisha", response.getAddress());

		assertEquals(5, response.getLeadTimeDays());

		assertTrue(response.isActive());
		assertFalse(response.isDeleted());

		verify(supplierRepository).findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L);
	}

	@Test
	void getSupplierById_ShouldThrowException_WhenSupplierDoesNotExistInCurrentPharmacy() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(999L, 1L)).thenReturn(Optional.empty());

		SupplierNotFoundException exception = assertThrows(SupplierNotFoundException.class,
				() -> supplierService.getSupplierById(999L));

		assertEquals("Supplier not found with id: 999", exception.getMessage());

		verify(supplierRepository).findByIdAndPharmacy_IdAndIsDeletedFalse(999L, 1L);

		verify(supplierRepository, never()).save(any(Supplier.class));
	}

	@Test
	void updateSupplier_ShouldUpdateSupplierSuccessfully() {

		Supplier existingSupplier = new Supplier();
		existingSupplier.setId(100L);
		existingSupplier.setName("Old Supplier");
		existingSupplier.setContactPerson("Old Contact");
		existingSupplier.setEmail("old@example.com");
		existingSupplier.setPhone("1111111111");
		existingSupplier.setAddress("Old Address");
		existingSupplier.setLeadTimeDays(7);
		existingSupplier.setActive(true);
		existingSupplier.setDeleted(false);
		existingSupplier.setPharmacy(pharmacy);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L))
				.thenReturn(Optional.of(existingSupplier));

		when(supplierRepository.save(any(Supplier.class))).thenAnswer(invocation -> invocation.getArgument(0));

		SupplierRequest request = new SupplierRequest();

		request.setName("  Updated Medical Supplier  ");
		request.setContactPerson("Rajesh Kumar");
		request.setEmail("updated@example.com");
		request.setPhone("9876543210");
		request.setAddress("Bhubaneswar, Odisha");
		request.setLeadTimeDays(10);
		request.setIsActive(false);

		SupplierResponse response = supplierService.updateSupplier(100L, request);

		assertNotNull(response);

		assertEquals(100L, response.getId());
		assertEquals("Updated Medical Supplier", response.getName());
		assertEquals("Rajesh Kumar", response.getContactPerson());
		assertEquals("updated@example.com", response.getEmail());
		assertEquals("9876543210", response.getPhone());
		assertEquals("Bhubaneswar, Odisha", response.getAddress());

		assertEquals(10, response.getLeadTimeDays());

		assertFalse(response.isActive());
		assertFalse(response.isDeleted());

		assertSame(pharmacy, existingSupplier.getPharmacy());

		verify(supplierRepository).save(existingSupplier);
	}

	@Test
	void updateSupplier_ShouldPreserveOptionalFields_WhenRequestValuesAreNull() {

		Supplier existingSupplier = new Supplier();
		existingSupplier.setId(100L);
		existingSupplier.setName("Old Supplier");
		existingSupplier.setContactPerson("Rajesh Kumar");
		existingSupplier.setEmail("old@example.com");
		existingSupplier.setPhone("9876543210");
		existingSupplier.setAddress("Bhubaneswar, Odisha");
		existingSupplier.setLeadTimeDays(7);
		existingSupplier.setActive(true);
		existingSupplier.setDeleted(false);
		existingSupplier.setPharmacy(pharmacy);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L))
				.thenReturn(Optional.of(existingSupplier));

		when(supplierRepository.save(any(Supplier.class))).thenAnswer(invocation -> invocation.getArgument(0));

		SupplierRequest request = new SupplierRequest();

		request.setName("Updated Supplier");

		// All optional fields intentionally remain null.

		SupplierResponse response = supplierService.updateSupplier(100L, request);

		assertNotNull(response);

		assertEquals("Updated Supplier", response.getName());

		assertEquals("Rajesh Kumar", response.getContactPerson());
		assertEquals("old@example.com", response.getEmail());
		assertEquals("9876543210", response.getPhone());
		assertEquals("Bhubaneswar, Odisha", response.getAddress());

		assertEquals(7, response.getLeadTimeDays());
		assertTrue(response.isActive());

		verify(supplierRepository).save(existingSupplier);
	}

	@Test
	void updateSupplier_ShouldThrowException_WhenSupplierDoesNotExist() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(999L, 1L)).thenReturn(Optional.empty());

		SupplierRequest request = new SupplierRequest();
		request.setName("Updated Supplier");

		SupplierNotFoundException exception = assertThrows(SupplierNotFoundException.class,
				() -> supplierService.updateSupplier(999L, request));

		assertEquals("Supplier not found with id: 999", exception.getMessage());

		verify(supplierRepository, never()).save(any(Supplier.class));
	}

	@Test
	void deleteSupplier_ShouldSoftDeleteSupplierSuccessfully() {

		Supplier supplier = new Supplier();
		supplier.setId(100L);
		supplier.setName("ABC Medical Distributors");
		supplier.setActive(true);
		supplier.setDeleted(false);
		supplier.setPharmacy(pharmacy);

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(100L, 1L)).thenReturn(Optional.of(supplier));

		supplierService.deleteSupplier(100L);

		assertTrue(supplier.isDeleted());
		assertFalse(supplier.isActive());

		verify(supplierRepository, times(1)).save(supplier);
	}

	@Test
	void deleteSupplier_ShouldThrowException_WhenSupplierDoesNotExist() {

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(supplierRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(999L, 1L)).thenReturn(Optional.empty());

		SupplierNotFoundException exception = assertThrows(SupplierNotFoundException.class,
				() -> supplierService.deleteSupplier(999L));

		assertEquals("Supplier not found with id: 999", exception.getMessage());

		verify(supplierRepository, never()).save(any(Supplier.class));
	}
	
	

}
