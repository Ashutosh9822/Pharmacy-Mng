package com.becoder.serviceImpl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.becoder.dto.CustomerRequest;
import com.becoder.dto.CustomerResponse;
import com.becoder.entity.Customer;
import com.becoder.entity.Pharmacy;
import com.becoder.repository.CustomerRepository;
import com.becoder.repository.PharmacyRepository;
import com.becoder.service.CurrentUserService;

import jakarta.persistence.EntityNotFoundException;

@ExtendWith(MockitoExtension.class)
class CustomerServiceImplTest {

	@Mock
	private CustomerRepository customerRepository;

	@Mock
	private PharmacyRepository pharmacyRepository;

	@Mock
	private CurrentUserService currentUserService;

	@InjectMocks
	private CustomerServiceImpl customerService;

	@Test
	void createCustomer_ShouldSaveAndReturnCustomerSuccessfully() {

		CustomerRequest request = new CustomerRequest();
		request.setFullName("  Rahul Sharma  ");
		request.setPhone("9876543210");
		request.setEmail("rahul@example.com");
		request.setAddress("Bhubaneswar");

		Pharmacy pharmacy = new Pharmacy();

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(pharmacyRepository.findById(1L)).thenReturn(Optional.of(pharmacy));

		when(customerRepository.save(any(Customer.class))).thenAnswer(invocation -> {
			Customer customer = invocation.getArgument(0);
			customer.setId(10L);
			return customer;
		});

		CustomerResponse response = customerService.createCustomer(request);

		assertNotNull(response);

		assertEquals(10L, response.getId());
		assertEquals("Rahul Sharma", response.getFullName());
		assertEquals("9876543210", response.getPhone());
		assertEquals("rahul@example.com", response.getEmail());
		assertEquals("Bhubaneswar", response.getAddress());

		verify(currentUserService).getCurrentPharmacyId();
		verify(pharmacyRepository).findById(1L);
		verify(customerRepository).save(any(Customer.class));
	}

	@Test
	void createCustomer_ShouldThrowExceptionWhenPharmacyNotFound() {

		CustomerRequest request = new CustomerRequest();
		request.setFullName("Rahul Sharma");
		request.setPhone("9876543210");
		request.setEmail("rahul@example.com");
		request.setAddress("Bhubaneswar");

		when(currentUserService.getCurrentPharmacyId()).thenReturn(1L);

		when(pharmacyRepository.findById(1L)).thenReturn(Optional.empty());

		EntityNotFoundException exception = assertThrows(EntityNotFoundException.class,
				() -> customerService.createCustomer(request));

		assertEquals("Pharmacy not found", exception.getMessage());

		verify(customerRepository, never()).save(any(Customer.class));
	}

	@Test
	void getAllCustomers_ShouldReturnCustomersForCurrentPharmacy() {

		Long pharmacyId = 1L;

		Customer customer = new Customer();
		customer.setId(10L);
		customer.setFullName("Rahul Sharma");
		customer.setPhone("9876543210");
		customer.setEmail("rahul@example.com");
		customer.setAddress("Bhubaneswar");

		when(currentUserService.getCurrentPharmacyId()).thenReturn(pharmacyId);

		when(customerRepository.findByPharmacy_IdAndIsDeletedFalse(pharmacyId)).thenReturn(java.util.List.of(customer));

		java.util.List<CustomerResponse> responses = customerService.getAllCustomers();

		assertNotNull(responses);
		assertEquals(1, responses.size());

		assertEquals(10L, responses.get(0).getId());
		assertEquals("Rahul Sharma", responses.get(0).getFullName());
		assertEquals("9876543210", responses.get(0).getPhone());

		verify(customerRepository).findByPharmacy_IdAndIsDeletedFalse(pharmacyId);
	}

	@Test
	void getCustomerById_ShouldReturnCustomerForCurrentPharmacy() {

		Long customerId = 10L;
		Long pharmacyId = 1L;

		Customer customer = new Customer();
		customer.setId(customerId);
		customer.setFullName("Rahul Sharma");
		customer.setPhone("9876543210");
		customer.setEmail("rahul@example.com");
		customer.setAddress("Bhubaneswar");

		when(currentUserService.getCurrentPharmacyId()).thenReturn(pharmacyId);

		when(customerRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(customerId, pharmacyId))
				.thenReturn(Optional.of(customer));

		CustomerResponse response = customerService.getCustomerById(customerId);

		assertNotNull(response);
		assertEquals(customerId, response.getId());
		assertEquals("Rahul Sharma", response.getFullName());
		assertEquals("9876543210", response.getPhone());
		assertEquals("rahul@example.com", response.getEmail());
		assertEquals("Bhubaneswar", response.getAddress());

		verify(customerRepository).findByIdAndPharmacy_IdAndIsDeletedFalse(customerId, pharmacyId);
	}

	@Test
	void getCustomerById_ShouldThrowExceptionWhenCustomerNotFound() {

		Long customerId = 99L;
		Long pharmacyId = 1L;

		when(currentUserService.getCurrentPharmacyId()).thenReturn(pharmacyId);

		when(customerRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(customerId, pharmacyId))
				.thenReturn(Optional.empty());

		EntityNotFoundException exception = assertThrows(EntityNotFoundException.class,
				() -> customerService.getCustomerById(customerId));

		assertEquals("Customer not found with ID: 99", exception.getMessage());

		verify(customerRepository).findByIdAndPharmacy_IdAndIsDeletedFalse(customerId, pharmacyId);
	}

	@Test
	void searchCustomersByName_ShouldReturnMatchingCustomers() {

		Long pharmacyId = 1L;

		Customer customer = new Customer();
		customer.setId(10L);
		customer.setFullName("Rahul Sharma");
		customer.setPhone("9876543210");
		customer.setEmail("rahul@example.com");
		customer.setAddress("Bhubaneswar");

		when(currentUserService.getCurrentPharmacyId()).thenReturn(pharmacyId);

		when(customerRepository.findByPharmacy_IdAndFullNameContainingIgnoreCaseAndIsDeletedFalse(pharmacyId, "Rahul"))
				.thenReturn(java.util.List.of(customer));

		java.util.List<CustomerResponse> responses = customerService.searchCustomersByName("  Rahul  ");

		assertNotNull(responses);
		assertEquals(1, responses.size());
		assertEquals(10L, responses.get(0).getId());
		assertEquals("Rahul Sharma", responses.get(0).getFullName());

		verify(customerRepository).findByPharmacy_IdAndFullNameContainingIgnoreCaseAndIsDeletedFalse(pharmacyId,
				"Rahul");
	}

	@Test
	void searchCustomersByName_ShouldReturnAllCustomersWhenSearchIsBlank() {

		Long pharmacyId = 1L;

		Customer customer = new Customer();
		customer.setId(10L);
		customer.setFullName("Rahul Sharma");
		customer.setPhone("9876543210");
		customer.setEmail("rahul@example.com");
		customer.setAddress("Bhubaneswar");

		when(currentUserService.getCurrentPharmacyId()).thenReturn(pharmacyId);

		when(customerRepository.findByPharmacy_IdAndIsDeletedFalse(pharmacyId)).thenReturn(java.util.List.of(customer));

		java.util.List<CustomerResponse> responses = customerService.searchCustomersByName("   ");

		assertNotNull(responses);
		assertEquals(1, responses.size());
		assertEquals("Rahul Sharma", responses.get(0).getFullName());

		verify(customerRepository).findByPharmacy_IdAndIsDeletedFalse(pharmacyId);

		verify(customerRepository, never()).findByPharmacy_IdAndFullNameContainingIgnoreCaseAndIsDeletedFalse(anyLong(),
				anyString());
	}

	@Test
	void updateCustomer_ShouldUpdateExistingCustomerSuccessfully() {

		Long customerId = 10L;
		Long pharmacyId = 1L;

		Customer customer = new Customer();
		customer.setId(customerId);
		customer.setFullName("Rahul Sharma");
		customer.setPhone("9876543210");
		customer.setEmail("old@example.com");
		customer.setAddress("Cuttack");

		CustomerRequest request = new CustomerRequest();
		request.setFullName("  Rahul Kumar  ");
		request.setPhone("9123456780");
		request.setEmail("rahul.kumar@example.com");
		request.setAddress("Bhubaneswar");

		when(currentUserService.getCurrentPharmacyId()).thenReturn(pharmacyId);

		when(customerRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(customerId, pharmacyId))
				.thenReturn(Optional.of(customer));

		when(customerRepository.save(any(Customer.class))).thenAnswer(invocation -> invocation.getArgument(0));

		CustomerResponse response = customerService.updateCustomer(customerId, request);

		assertNotNull(response);
		assertEquals(customerId, response.getId());
		assertEquals("Rahul Kumar", response.getFullName());
		assertEquals("9123456780", response.getPhone());
		assertEquals("rahul.kumar@example.com", response.getEmail());
		assertEquals("Bhubaneswar", response.getAddress());

		verify(customerRepository).save(customer);
	}

	@Test
	void deleteCustomer_ShouldSoftDeleteCustomerSuccessfully() {

		Long customerId = 10L;
		Long pharmacyId = 1L;

		Customer customer = new Customer();
		customer.setId(customerId);
		customer.setFullName("Rahul Sharma");

		when(currentUserService.getCurrentPharmacyId()).thenReturn(pharmacyId);

		when(customerRepository.findByIdAndPharmacy_IdAndIsDeletedFalse(customerId, pharmacyId))
				.thenReturn(Optional.of(customer));

		when(customerRepository.save(any(Customer.class))).thenAnswer(invocation -> invocation.getArgument(0));

		assertDoesNotThrow(() -> customerService.deleteCustomer(customerId));

		assertTrue(customer.isDeleted());

		verify(customerRepository).findByIdAndPharmacy_IdAndIsDeletedFalse(customerId, pharmacyId);

		verify(customerRepository).save(customer);
	}

	
	
}
