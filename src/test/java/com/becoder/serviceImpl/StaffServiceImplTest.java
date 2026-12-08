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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.becoder.dto.StaffRequest;
import com.becoder.dto.StaffResponse;
import com.becoder.dto.StaffUpdateRequest;
import com.becoder.entity.Pharmacy;
import com.becoder.entity.User;
import com.becoder.repository.UserRepository;
import com.becoder.service.CurrentUserService;

@ExtendWith(MockitoExtension.class)
class StaffServiceImplTest {

	@Mock
	private UserRepository userRepository;

	@Mock
	private PasswordEncoder passwordEncoder;

	@Mock
	private CurrentUserService currentUserService;

	@InjectMocks
	private StaffServiceImpl staffService;

	@Test
	void createStaff_ShouldCreateStaffSuccessfully() {

		Pharmacy pharmacy = new Pharmacy();
		pharmacy.setId(1L);

		User admin = new User();
		admin.setId(100L);
		admin.setRole("ADMIN");
		admin.setPharmacy(pharmacy);

		StaffRequest request = new StaffRequest();
		request.setFullName("  Rahul Sharma  ");
		request.setEmail("  RAHUL@EXAMPLE.COM  ");
		request.setPassword("password123");
		request.setPhoneNumber("9876543210");
		request.setAddress("Bhubaneswar");

		when(currentUserService.getCurrentUser()).thenReturn(admin);
		when(userRepository.existsByEmailIgnoreCase("rahul@example.com")).thenReturn(false);
		when(passwordEncoder.encode("password123")).thenReturn("encodedPassword");

		when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
			User staff = invocation.getArgument(0);
			staff.setId(10L);
			return staff;
		});

		StaffResponse response = staffService.createStaff(request);

		assertNotNull(response);
		assertEquals(10L, response.getId());
		assertEquals("Rahul Sharma", response.getFullName());
		assertEquals("rahul@example.com", response.getEmail());
		assertEquals("USER", response.getRole());
		assertTrue(response.isActive());
		assertEquals(1L, response.getPharmacyId());
		assertEquals("9876543210", response.getPhoneNumber());
		assertEquals("Bhubaneswar", response.getAddress());

		verify(passwordEncoder).encode("password123");
		verify(userRepository).save(any(User.class));
	}

	@Test
	void createStaff_ShouldThrowExceptionWhenCurrentUserIsNotAdmin() {

		User currentUser = new User();
		currentUser.setRole("USER");

		StaffRequest request = new StaffRequest();
		request.setFullName("Rahul Sharma");
		request.setEmail("rahul@example.com");
		request.setPassword("password123");

		when(currentUserService.getCurrentUser()).thenReturn(currentUser);

		AccessDeniedException exception = assertThrows(AccessDeniedException.class,
				() -> staffService.createStaff(request));

		assertEquals("Only pharmacy administrators can add staff", exception.getMessage());

		verify(userRepository, never()).save(any(User.class));
		verify(passwordEncoder, never()).encode(anyString());
	}

	@Test
	void createStaff_ShouldThrowExceptionWhenEmailAlreadyExists() {

		Pharmacy pharmacy = new Pharmacy();
		pharmacy.setId(1L);

		User admin = new User();
		admin.setRole("ADMIN");
		admin.setPharmacy(pharmacy);

		StaffRequest request = new StaffRequest();
		request.setFullName("Rahul Sharma");
		request.setEmail("RAHUL@EXAMPLE.COM");
		request.setPassword("password123");

		when(currentUserService.getCurrentUser()).thenReturn(admin);

		when(userRepository.existsByEmailIgnoreCase("rahul@example.com")).thenReturn(true);

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> staffService.createStaff(request));

		assertEquals("An account with this email already exists", exception.getMessage());

		verify(userRepository, never()).save(any(User.class));
		verify(passwordEncoder, never()).encode(anyString());
	}

	@Test
	void getStaffMembers_ShouldReturnOnlyUserRoleMembers() {

		Pharmacy pharmacy = new Pharmacy();
		pharmacy.setId(1L);

		User admin = new User();
		admin.setRole("ADMIN");
		admin.setPharmacy(pharmacy);

		User staff1 = new User();
		staff1.setId(10L);
		staff1.setFullName("Rahul Sharma");
		staff1.setEmail("rahul@example.com");
		staff1.setRole("USER");
		staff1.setActive(true);
		staff1.setPharmacy(pharmacy);
		staff1.setPhoneNumber("9876543210");
		staff1.setAddress("Bhubaneswar");

		User staff2 = new User();
		staff2.setId(11L);
		staff2.setFullName("Amit Kumar");
		staff2.setEmail("amit@example.com");
		staff2.setRole("USER");
		staff2.setActive(true);
		staff2.setPharmacy(pharmacy);

		User anotherAdmin = new User();
		anotherAdmin.setId(12L);
		anotherAdmin.setFullName("Admin User");
		anotherAdmin.setEmail("admin@example.com");
		anotherAdmin.setRole("ADMIN");
		anotherAdmin.setActive(true);
		anotherAdmin.setPharmacy(pharmacy);

		when(currentUserService.getCurrentUser()).thenReturn(admin);

		when(userRepository.findByPharmacyId(1L)).thenReturn(java.util.List.of(staff1, anotherAdmin, staff2));

		java.util.List<StaffResponse> responses = staffService.getStaffMembers();

		assertNotNull(responses);
		assertEquals(2, responses.size());

		assertEquals("Rahul Sharma", responses.get(0).getFullName());
		assertEquals("USER", responses.get(0).getRole());
		assertEquals("Amit Kumar", responses.get(1).getFullName());

		assertTrue(responses.stream().allMatch(response -> "USER".equals(response.getRole())));

		verify(userRepository).findByPharmacyId(1L);
	}

	@Test
	void getStaffMembers_ShouldThrowExceptionWhenCurrentUserIsNotAdmin() {

		User currentUser = new User();
		currentUser.setRole("USER");

		when(currentUserService.getCurrentUser()).thenReturn(currentUser);

		AccessDeniedException exception = assertThrows(AccessDeniedException.class,
				() -> staffService.getStaffMembers());

		assertEquals("Only pharmacy administrators can view staff members", exception.getMessage());

		verify(userRepository, never()).findByPharmacyId(anyLong());
	}

	@Test
	void updateStaff_ShouldUpdateStaffSuccessfully() {

		Long staffId = 10L;
		Long pharmacyId = 1L;

		Pharmacy pharmacy = new Pharmacy();
		pharmacy.setId(pharmacyId);

		User admin = new User();
		admin.setRole("ADMIN");
		admin.setPharmacy(pharmacy);

		User staff = new User();
		staff.setId(staffId);
		staff.setFullName("Rahul Sharma");
		staff.setEmail("rahul@example.com");
		staff.setRole("USER");
		staff.setActive(true);
		staff.setPharmacy(pharmacy);

		StaffUpdateRequest request = new StaffUpdateRequest();
		request.setFullName("  Rahul Kumar  ");
		request.setEmail("  RAHUL.KUMAR@EXAMPLE.COM  ");
		request.setPhoneNumber("9123456780");
		request.setAddress("Bhubaneswar");

		when(currentUserService.getCurrentUser()).thenReturn(admin);

		when(userRepository.findByIdAndPharmacyId(staffId, pharmacyId)).thenReturn(Optional.of(staff));

		when(userRepository.findByEmailIgnoreCase("rahul.kumar@example.com")).thenReturn(Optional.empty());

		when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

		StaffResponse response = staffService.updateStaff(staffId, request);

		assertNotNull(response);
		assertEquals(staffId, response.getId());
		assertEquals("Rahul Kumar", response.getFullName());
		assertEquals("rahul.kumar@example.com", response.getEmail());
		assertEquals("9123456780", response.getPhoneNumber());
		assertEquals("Bhubaneswar", response.getAddress());
		assertEquals("USER", response.getRole());
		assertTrue(response.isActive());

		verify(userRepository).save(staff);
	}

	@Test
	void updateStaff_ShouldThrowExceptionWhenStaffNotFound() {

		Long staffId = 99L;
		Long pharmacyId = 1L;

		Pharmacy pharmacy = new Pharmacy();
		pharmacy.setId(pharmacyId);

		User admin = new User();
		admin.setRole("ADMIN");
		admin.setPharmacy(pharmacy);

		StaffUpdateRequest request = new StaffUpdateRequest();
		request.setFullName("Rahul Kumar");
		request.setEmail("rahul@example.com");

		when(currentUserService.getCurrentUser()).thenReturn(admin);

		when(userRepository.findByIdAndPharmacyId(staffId, pharmacyId)).thenReturn(Optional.empty());

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> staffService.updateStaff(staffId, request));

		assertEquals("Staff member not found", exception.getMessage());

		verify(userRepository, never()).save(any(User.class));
		verify(userRepository, never()).findByEmailIgnoreCase(anyString());
	}

	@Test
	void updateStaff_ShouldThrowExceptionWhenTargetIsAdmin() {

		Long staffId = 10L;
		Long pharmacyId = 1L;

		Pharmacy pharmacy = new Pharmacy();
		pharmacy.setId(pharmacyId);

		User currentAdmin = new User();
		currentAdmin.setRole("ADMIN");
		currentAdmin.setPharmacy(pharmacy);

		User targetAdmin = new User();
		targetAdmin.setId(staffId);
		targetAdmin.setRole("ADMIN");
		targetAdmin.setActive(true);
		targetAdmin.setPharmacy(pharmacy);

		StaffUpdateRequest request = new StaffUpdateRequest();
		request.setFullName("Another Admin");
		request.setEmail("another@example.com");

		when(currentUserService.getCurrentUser()).thenReturn(currentAdmin);

		when(userRepository.findByIdAndPharmacyId(staffId, pharmacyId)).thenReturn(Optional.of(targetAdmin));

		AccessDeniedException exception = assertThrows(AccessDeniedException.class,
				() -> staffService.updateStaff(staffId, request));

		assertEquals("You cannot update an administrator account", exception.getMessage());

		verify(userRepository, never()).save(any(User.class));
		verify(userRepository, never()).findByEmailIgnoreCase(anyString());
	}

	@Test
	void updateStaff_ShouldThrowExceptionWhenStaffIsInactive() {

		Long staffId = 10L;
		Long pharmacyId = 1L;

		Pharmacy pharmacy = new Pharmacy();
		pharmacy.setId(pharmacyId);

		User admin = new User();
		admin.setRole("ADMIN");
		admin.setPharmacy(pharmacy);

		User staff = new User();
		staff.setId(staffId);
		staff.setRole("USER");
		staff.setActive(false);
		staff.setPharmacy(pharmacy);

		StaffUpdateRequest request = new StaffUpdateRequest();
		request.setFullName("Rahul Kumar");
		request.setEmail("rahul@example.com");

		when(currentUserService.getCurrentUser()).thenReturn(admin);

		when(userRepository.findByIdAndPharmacyId(staffId, pharmacyId)).thenReturn(Optional.of(staff));

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> staffService.updateStaff(staffId, request));

		assertEquals("Inactive staff members cannot be updated", exception.getMessage());

		verify(userRepository, never()).save(any(User.class));
		verify(userRepository, never()).findByEmailIgnoreCase(anyString());
	}

	@Test
	void updateStaff_ShouldThrowExceptionWhenEmailBelongsToAnotherUser() {

		Long staffId = 10L;
		Long pharmacyId = 1L;

		Pharmacy pharmacy = new Pharmacy();
		pharmacy.setId(pharmacyId);

		User admin = new User();
		admin.setRole("ADMIN");
		admin.setPharmacy(pharmacy);

		User staff = new User();
		staff.setId(staffId);
		staff.setRole("USER");
		staff.setActive(true);
		staff.setPharmacy(pharmacy);

		User existingUser = new User();
		existingUser.setId(20L);
		existingUser.setEmail("existing@example.com");

		StaffUpdateRequest request = new StaffUpdateRequest();
		request.setFullName("Rahul Kumar");
		request.setEmail("EXISTING@EXAMPLE.COM");

		when(currentUserService.getCurrentUser()).thenReturn(admin);

		when(userRepository.findByIdAndPharmacyId(staffId, pharmacyId)).thenReturn(Optional.of(staff));

		when(userRepository.findByEmailIgnoreCase("existing@example.com")).thenReturn(Optional.of(existingUser));

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> staffService.updateStaff(staffId, request));

		assertEquals("An account with this email already exists", exception.getMessage());

		verify(userRepository, never()).save(any(User.class));
	}

	@Test
	void deleteStaff_ShouldDeactivateStaffSuccessfully() {

		Long staffId = 10L;
		Long pharmacyId = 1L;

		Pharmacy pharmacy = new Pharmacy();
		pharmacy.setId(pharmacyId);

		User admin = new User();
		admin.setRole("ADMIN");
		admin.setPharmacy(pharmacy);

		User staff = new User();
		staff.setId(staffId);
		staff.setFullName("Rahul Sharma");
		staff.setRole("USER");
		staff.setActive(true);
		staff.setPharmacy(pharmacy);

		when(currentUserService.getCurrentUser()).thenReturn(admin);

		when(userRepository.findByIdAndPharmacyId(staffId, pharmacyId)).thenReturn(Optional.of(staff));

		when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

		assertDoesNotThrow(() -> staffService.deleteStaff(staffId));

		assertFalse(staff.isActive());

		verify(userRepository).findByIdAndPharmacyId(staffId, pharmacyId);

		verify(userRepository).save(staff);
	}

	@Test
	void deleteStaff_ShouldThrowExceptionWhenCurrentUserIsNotAdmin() {

		User currentUser = new User();
		currentUser.setRole("USER");

		when(currentUserService.getCurrentUser()).thenReturn(currentUser);

		AccessDeniedException exception = assertThrows(AccessDeniedException.class,
				() -> staffService.deleteStaff(10L));

		assertEquals("Only pharmacy administrators can delete staff members", exception.getMessage());

		verify(userRepository, never()).findByIdAndPharmacyId(anyLong(), anyLong());

		verify(userRepository, never()).save(any(User.class));
	}

	@Test
	void deleteStaff_ShouldThrowExceptionWhenTargetIsAdmin() {

		Long staffId = 10L;
		Long pharmacyId = 1L;

		Pharmacy pharmacy = new Pharmacy();
		pharmacy.setId(pharmacyId);

		User currentAdmin = new User();
		currentAdmin.setRole("ADMIN");
		currentAdmin.setPharmacy(pharmacy);

		User targetAdmin = new User();
		targetAdmin.setId(staffId);
		targetAdmin.setRole("ADMIN");
		targetAdmin.setActive(true);
		targetAdmin.setPharmacy(pharmacy);

		when(currentUserService.getCurrentUser()).thenReturn(currentAdmin);

		when(userRepository.findByIdAndPharmacyId(staffId, pharmacyId)).thenReturn(Optional.of(targetAdmin));

		AccessDeniedException exception = assertThrows(AccessDeniedException.class,
				() -> staffService.deleteStaff(staffId));

		assertEquals("You cannot deactivate an administrator account", exception.getMessage());

		verify(userRepository, never()).save(any(User.class));
	}

	@Test
	void deleteStaff_ShouldThrowExceptionWhenStaffIsAlreadyInactive() {

		Long staffId = 10L;
		Long pharmacyId = 1L;

		Pharmacy pharmacy = new Pharmacy();
		pharmacy.setId(pharmacyId);

		User admin = new User();
		admin.setRole("ADMIN");
		admin.setPharmacy(pharmacy);

		User staff = new User();
		staff.setId(staffId);
		staff.setRole("USER");
		staff.setActive(false);
		staff.setPharmacy(pharmacy);

		when(currentUserService.getCurrentUser()).thenReturn(admin);

		when(userRepository.findByIdAndPharmacyId(staffId, pharmacyId)).thenReturn(Optional.of(staff));

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> staffService.deleteStaff(staffId));

		assertEquals("Staff member is already inactive", exception.getMessage());

		verify(userRepository, never()).save(any(User.class));
	}

	
	
}
