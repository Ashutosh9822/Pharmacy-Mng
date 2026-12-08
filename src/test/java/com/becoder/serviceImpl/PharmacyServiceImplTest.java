package com.becoder.serviceImpl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import com.becoder.dto.PharmacyProfileRequest;
import com.becoder.dto.PharmacyProfileResponse;
import com.becoder.entity.Pharmacy;
import com.becoder.entity.User;
import com.becoder.repository.PharmacyRepository;
import com.becoder.service.CurrentUserService;

@ExtendWith(MockitoExtension.class)
class PharmacyServiceImplTest {

	@Mock
	private PharmacyRepository pharmacyRepository;

	@Mock
	private CurrentUserService currentUserService;

	@InjectMocks
	private PharmacyServiceImpl pharmacyService;

	@Test
	void getPharmacyProfile_ShouldReturnProfileSuccessfully() {

		Pharmacy pharmacy = new Pharmacy();
		pharmacy.setId(1L);
		pharmacy.setPharmacyName("HealthCare Pharmacy");
		pharmacy.setEmail("healthcare@example.com");
		pharmacy.setPhone("9876543210");
		pharmacy.setAddress("Bhubaneswar");
		pharmacy.setActive(true);

		User admin = new User();
		admin.setRole("ADMIN");
		admin.setPharmacy(pharmacy);

		when(currentUserService.getCurrentUser()).thenReturn(admin);

		var response = pharmacyService.getPharmacyProfile();

		assertNotNull(response);
		assertEquals(1L, response.getId());
		assertEquals("HealthCare Pharmacy", response.getPharmacyName());
		assertEquals("healthcare@example.com", response.getEmail());
		assertEquals("9876543210", response.getPhone());
		assertEquals("Bhubaneswar", response.getAddress());
		assertTrue(response.isActive());

		verify(currentUserService).getCurrentUser();
		verifyNoInteractions(pharmacyRepository);
	}

	@Test
	void getPharmacyProfile_ShouldThrowExceptionWhenUserIsNotAdmin() {

		User currentUser = new User();
		currentUser.setRole("USER");

		when(currentUserService.getCurrentUser()).thenReturn(currentUser);

		AccessDeniedException exception = assertThrows(AccessDeniedException.class,
				() -> pharmacyService.getPharmacyProfile());

		assertEquals("Only administrators can access pharmacy settings", exception.getMessage());

		verifyNoInteractions(pharmacyRepository);
	}

	@Test
	void getPharmacyProfile_ShouldThrowExceptionWhenPharmacyIsInactive() {

		Pharmacy pharmacy = new Pharmacy();
		pharmacy.setId(1L);
		pharmacy.setPharmacyName("HealthCare Pharmacy");
		pharmacy.setActive(false);

		User admin = new User();
		admin.setRole("ADMIN");
		admin.setPharmacy(pharmacy);

		when(currentUserService.getCurrentUser()).thenReturn(admin);

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> pharmacyService.getPharmacyProfile());

		assertEquals("Active pharmacy not found", exception.getMessage());

		verifyNoInteractions(pharmacyRepository);
	}

	@Test
	void getPharmacyProfile_ShouldThrowExceptionWhenPharmacyIsNull() {

		User admin = new User();
		admin.setRole("ADMIN");
		admin.setPharmacy(null);

		when(currentUserService.getCurrentUser()).thenReturn(admin);

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> pharmacyService.getPharmacyProfile());

		assertEquals("Active pharmacy not found", exception.getMessage());

		verifyNoInteractions(pharmacyRepository);
	}

	@Test
	void updatePharmacyProfile_ShouldUpdateProfileSuccessfully() {

		Pharmacy pharmacy = new Pharmacy();
		pharmacy.setId(1L);
		pharmacy.setPharmacyName("Old Pharmacy");
		pharmacy.setEmail("old@example.com");
		pharmacy.setPhone("9876543210");
		pharmacy.setAddress("Cuttack");
		pharmacy.setActive(true);

		User admin = new User();
		admin.setRole("ADMIN");
		admin.setPharmacy(pharmacy);

		PharmacyProfileRequest request = new PharmacyProfileRequest();
		request.setPharmacyName("  HealthCare Pharmacy  ");
		request.setEmail("  HEALTHCARE@EXAMPLE.COM  ");
		request.setPhone("  9123456780  ");
		request.setAddress("  Bhubaneswar  ");

		when(currentUserService.getCurrentUser()).thenReturn(admin);

		when(pharmacyRepository.existsByEmailIgnoreCase("healthcare@example.com")).thenReturn(false);

		when(pharmacyRepository.save(any(Pharmacy.class))).thenAnswer(invocation -> invocation.getArgument(0));

		var response = pharmacyService.updatePharmacyProfile(request);

		assertNotNull(response);
		assertEquals(1L, response.getId());
		assertEquals("HealthCare Pharmacy", response.getPharmacyName());
		assertEquals("healthcare@example.com", response.getEmail());
		assertEquals("9123456780", response.getPhone());
		assertEquals("Bhubaneswar", response.getAddress());
		assertTrue(response.isActive());

		verify(pharmacyRepository).existsByEmailIgnoreCase("healthcare@example.com");

		verify(pharmacyRepository).save(pharmacy);
	}

	@Test
	void updatePharmacyProfile_ShouldThrowExceptionWhenUserIsNotAdmin() {

		User currentUser = new User();
		currentUser.setRole("USER");

		PharmacyProfileRequest request = new PharmacyProfileRequest();
		request.setPharmacyName("HealthCare Pharmacy");
		request.setEmail("healthcare@example.com");

		when(currentUserService.getCurrentUser()).thenReturn(currentUser);

		AccessDeniedException exception = assertThrows(AccessDeniedException.class,
				() -> pharmacyService.updatePharmacyProfile(request));

		assertEquals("Only administrators can update pharmacy settings", exception.getMessage());

		verifyNoInteractions(pharmacyRepository);
	}

	@Test
	void updatePharmacyProfile_ShouldThrowExceptionWhenPharmacyIsInactive() {

		Pharmacy pharmacy = new Pharmacy();
		pharmacy.setId(1L);
		pharmacy.setEmail("old@example.com");
		pharmacy.setActive(false);

		User admin = new User();
		admin.setRole("ADMIN");
		admin.setPharmacy(pharmacy);

		PharmacyProfileRequest request = new PharmacyProfileRequest();
		request.setPharmacyName("HealthCare Pharmacy");
		request.setEmail("healthcare@example.com");

		when(currentUserService.getCurrentUser()).thenReturn(admin);

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> pharmacyService.updatePharmacyProfile(request));

		assertEquals("Active pharmacy not found", exception.getMessage());

		verifyNoInteractions(pharmacyRepository);
	}

	@Test
	void updatePharmacyProfile_ShouldThrowExceptionWhenPharmacyIsNull() {

		User admin = new User();
		admin.setRole("ADMIN");
		admin.setPharmacy(null);

		PharmacyProfileRequest request = new PharmacyProfileRequest();
		request.setPharmacyName("HealthCare Pharmacy");
		request.setEmail("healthcare@example.com");

		when(currentUserService.getCurrentUser()).thenReturn(admin);

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> pharmacyService.updatePharmacyProfile(request));

		assertEquals("Active pharmacy not found", exception.getMessage());

		verifyNoInteractions(pharmacyRepository);
	}

	@Test
	void updatePharmacyProfile_ShouldThrowExceptionWhenEmailAlreadyExists() {

		Pharmacy pharmacy = new Pharmacy();
		pharmacy.setId(1L);
		pharmacy.setEmail("old@example.com");
		pharmacy.setActive(true);

		User admin = new User();
		admin.setRole("ADMIN");
		admin.setPharmacy(pharmacy);

		PharmacyProfileRequest request = new PharmacyProfileRequest();
		request.setPharmacyName("HealthCare Pharmacy");
		request.setEmail("existing@example.com");

		when(currentUserService.getCurrentUser()).thenReturn(admin);
		when(pharmacyRepository.existsByEmailIgnoreCase("existing@example.com")).thenReturn(true);

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> pharmacyService.updatePharmacyProfile(request));

		assertEquals("This email is already registered with another pharmacy", exception.getMessage());

		verify(pharmacyRepository).existsByEmailIgnoreCase("existing@example.com");
		verify(pharmacyRepository, never()).save(any(Pharmacy.class));
	}

	@Test
	void updatePharmacyProfile_ShouldAllowSameEmailIgnoringCase() {

		Pharmacy pharmacy = new Pharmacy();
		pharmacy.setId(1L);
		pharmacy.setPharmacyName("Old Pharmacy");
		pharmacy.setEmail("healthcare@example.com");
		pharmacy.setActive(true);

		User admin = new User();
		admin.setRole("ADMIN");
		admin.setPharmacy(pharmacy);

		PharmacyProfileRequest request = new PharmacyProfileRequest();
		request.setPharmacyName("HealthCare Pharmacy");
		request.setEmail("HEALTHCARE@EXAMPLE.COM");

		when(currentUserService.getCurrentUser()).thenReturn(admin);

		when(pharmacyRepository.existsByEmailIgnoreCase("healthcare@example.com")).thenReturn(true);

		when(pharmacyRepository.save(any(Pharmacy.class))).thenAnswer(invocation -> invocation.getArgument(0));

		PharmacyProfileResponse response = pharmacyService.updatePharmacyProfile(request);

		assertEquals("HealthCare Pharmacy", response.getPharmacyName());
		assertEquals("healthcare@example.com", response.getEmail());

		verify(pharmacyRepository).existsByEmailIgnoreCase("healthcare@example.com");
		verify(pharmacyRepository).save(pharmacy);
	}

	@Test
	void updatePharmacyProfile_ShouldSetPhoneAndAddressToNullWhenBlank() {

		Pharmacy pharmacy = new Pharmacy();
		pharmacy.setId(1L);
		pharmacy.setPharmacyName("Old Pharmacy");
		pharmacy.setEmail("healthcare@example.com");
		pharmacy.setPhone("9876543210");
		pharmacy.setAddress("Old Address");
		pharmacy.setActive(true);

		User admin = new User();
		admin.setRole("ADMIN");
		admin.setPharmacy(pharmacy);

		PharmacyProfileRequest request = new PharmacyProfileRequest();
		request.setPharmacyName("HealthCare Pharmacy");
		request.setEmail("healthcare@example.com");
		request.setPhone("   ");
		request.setAddress("   ");

		when(currentUserService.getCurrentUser()).thenReturn(admin);

		when(pharmacyRepository.existsByEmailIgnoreCase("healthcare@example.com")).thenReturn(true);

		when(pharmacyRepository.save(any(Pharmacy.class))).thenAnswer(invocation -> invocation.getArgument(0));

		PharmacyProfileResponse response = pharmacyService.updatePharmacyProfile(request);

		assertEquals("HealthCare Pharmacy", response.getPharmacyName());
		assertNull(response.getPhone());
		assertNull(response.getAddress());

		verify(pharmacyRepository).save(pharmacy);
	}

	
	
}
