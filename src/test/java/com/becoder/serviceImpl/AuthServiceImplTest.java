package com.becoder.serviceImpl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.becoder.dto.*;
import com.becoder.entity.*;
import com.becoder.repository.*;
import com.becoder.service.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

	@Mock
	private UserRepository userRepository;

	@Mock
	private PharmacyRepository pharmacyRepository;

	@Mock
	private PendingRegistrationRepository pendingRegistrationRepository;

	@Mock
	private PasswordEncoder passwordEncoder;

	@Mock
	private AuthenticationManager authenticationManager;

	@Mock
	private JwtService jwtService;

	@Mock
	private OtpService otpService;

	@InjectMocks
	private AuthServiceImpl authService;

	@Test
	void login_ShouldAuthenticateUserAndReturnAuthResponse() {

		LoginRequest request = new LoginRequest();
		request.setEmail("  OWNER@EXAMPLE.COM  ");
		request.setPassword("Password@123");

		User user = new User();
		user.setId(1L);
		user.setFullName("Pharmacy Owner");
		user.setEmail("owner@example.com");
		user.setPassword("encodedPassword");
		user.setRole("ADMIN");
		user.setActive(true);

		UserDetails userDetails = org.springframework.security.core.userdetails.User.withUsername("owner@example.com")
				.password("encodedPassword").roles("ADMIN").build();

		Authentication authentication = new UsernamePasswordAuthenticationToken(userDetails, null,
				userDetails.getAuthorities());

		when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
				.thenReturn(authentication);

		when(userRepository.findByEmailIgnoreCase("owner@example.com")).thenReturn(Optional.of(user));

		when(jwtService.generateToken(userDetails)).thenReturn("mock-jwt-token");

		AuthResponse response = authService.login(request);

		assertNotNull(response);
		assertEquals("Login successful", response.getMessage());
		assertEquals("mock-jwt-token", response.getToken());
		assertEquals(1L, response.getUserId());
		assertEquals("Pharmacy Owner", response.getFullName());
		assertEquals("owner@example.com", response.getEmail());
		assertEquals("ADMIN", response.getRole());

		verify(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken.class));

		verify(userRepository).findByEmailIgnoreCase("owner@example.com");

		verify(jwtService).generateToken(userDetails);
	}

	@Test
	void login_ShouldRejectInvalidCredentials() {

		LoginRequest request = new LoginRequest();
		request.setEmail("owner@example.com");
		request.setPassword("WrongPassword");

		when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
				.thenThrow(new org.springframework.security.authentication.BadCredentialsException("Bad credentials"));

		assertThrows(org.springframework.security.authentication.BadCredentialsException.class,
				() -> authService.login(request));

		verify(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken.class));

		verify(userRepository, never()).findByEmailIgnoreCase(anyString());

		verify(jwtService, never()).generateToken(any(UserDetails.class));
	}

	@Test
	void register_ShouldRejectExistingOwnerEmail() {

		RegisterRequest request = new RegisterRequest();
		request.setEmail("owner@example.com");
		request.setPharmacyEmail("pharmacy@example.com");
		request.setPharmacyName("ABC Pharmacy");
		request.setFullName("Pharmacy Owner");
		request.setPassword("Password@123");

		when(userRepository.existsByEmailIgnoreCase("owner@example.com")).thenReturn(true);

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> authService.register(request));

		assertEquals("An account with this email already exists", exception.getMessage());

		verify(userRepository).existsByEmailIgnoreCase("owner@example.com");

		verify(pharmacyRepository, never()).existsByEmailIgnoreCase(anyString());

		verify(pendingRegistrationRepository, never()).save(any(PendingRegistration.class));

		verify(otpService, never()).generateAndSendOtp(anyString(), any(OtpPurpose.class));
	}

	@Test
	void register_ShouldRejectExistingPharmacyEmail() {

		RegisterRequest request = new RegisterRequest();
		request.setEmail("newowner@example.com");
		request.setPharmacyEmail("existingpharmacy@example.com");
		request.setPharmacyName("ABC Pharmacy");
		request.setFullName("New Owner");
		request.setPassword("Password@123");

		when(userRepository.existsByEmailIgnoreCase("newowner@example.com")).thenReturn(false);

		when(pharmacyRepository.existsByEmailIgnoreCase("existingpharmacy@example.com")).thenReturn(true);

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> authService.register(request));

		assertEquals("A pharmacy with this email already exists", exception.getMessage());

		verify(userRepository).existsByEmailIgnoreCase("newowner@example.com");

		verify(pharmacyRepository).existsByEmailIgnoreCase("existingpharmacy@example.com");

		verify(pendingRegistrationRepository, never()).save(any(PendingRegistration.class));

		verify(otpService, never()).generateAndSendOtp(anyString(), any(OtpPurpose.class));
	}

	@Test
	void register_ShouldSavePendingRegistrationAndSendOtpSuccessfully() {

		RegisterRequest request = new RegisterRequest();
		request.setEmail(" OWNER@EXAMPLE.COM ");
		request.setPharmacyEmail(" PHARMACY@EXAMPLE.COM ");
		request.setPharmacyName(" ABC Pharmacy ");
		request.setFullName(" Pharmacy Owner ");
		request.setPassword("Password@123");
		request.setPharmacyPhone(" 9876543210 ");
		request.setPharmacyAddress(" Bhubaneswar ");

		when(userRepository.existsByEmailIgnoreCase("owner@example.com")).thenReturn(false);

		when(pharmacyRepository.existsByEmailIgnoreCase("pharmacy@example.com")).thenReturn(false);

		when(pendingRegistrationRepository.existsByPharmacyEmailIgnoreCaseAndEmailNotIgnoreCase("pharmacy@example.com",
				"owner@example.com")).thenReturn(false);

		when(pendingRegistrationRepository.findByEmailIgnoreCase("owner@example.com")).thenReturn(Optional.empty());

		when(passwordEncoder.encode("Password@123")).thenReturn("encodedPassword");

		when(pendingRegistrationRepository.save(any(PendingRegistration.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		RegistrationResponse response = authService.register(request);

		assertNotNull(response);

		assertEquals("Registration OTP sent successfully. Please verify your email.", response.getMessage());

		assertEquals("owner@example.com", response.getEmail());

		verify(pendingRegistrationRepository).deleteByExpiresAtBefore(any(java.time.LocalDateTime.class));

		verify(passwordEncoder).encode("Password@123");

		verify(pendingRegistrationRepository).save(argThat(pending -> "ABC Pharmacy".equals(pending.getPharmacyName())
				&& "pharmacy@example.com".equals(pending.getPharmacyEmail())
				&& "Pharmacy Owner".equals(pending.getFullName()) && "owner@example.com".equals(pending.getEmail())
				&& "encodedPassword".equals(pending.getPassword()) && "9876543210".equals(pending.getPharmacyPhone())
				&& "Bhubaneswar".equals(pending.getPharmacyAddress()) && pending.getExpiresAt() != null
				&& pending.getExpiresAt().isAfter(java.time.LocalDateTime.now())));

		verify(otpService).generateAndSendOtp("owner@example.com", OtpPurpose.REGISTRATION);
	}

	@Test
	void register_ShouldRejectSameOwnerAndPharmacyEmail() {

		RegisterRequest request = new RegisterRequest();
		request.setEmail("owner@example.com");
		request.setPharmacyEmail(" OWNER@EXAMPLE.COM ");
		request.setPharmacyName("ABC Pharmacy");
		request.setFullName("Pharmacy Owner");
		request.setPassword("Password@123");

		when(userRepository.existsByEmailIgnoreCase("owner@example.com")).thenReturn(false);

		when(pharmacyRepository.existsByEmailIgnoreCase("owner@example.com")).thenReturn(false);

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> authService.register(request));

		assertEquals("Owner email and pharmacy email must be different", exception.getMessage());

		verify(pendingRegistrationRepository, never()).save(any(PendingRegistration.class));

		verify(otpService, never()).generateAndSendOtp(anyString(), any(OtpPurpose.class));
	}

	@Test
	void verifyRegistration_ShouldCreatePharmacyAndAdminAccountSuccessfully() {

		VerifyRegistrationOtpRequest request = new VerifyRegistrationOtpRequest();
		request.setEmail(" OWNER@EXAMPLE.COM ");
		request.setOtp("123456");

		PendingRegistration pending = new PendingRegistration();
		pending.setPharmacyName("ABC Pharmacy");
		pending.setPharmacyEmail("pharmacy@example.com");
		pending.setPharmacyPhone("9876543210");
		pending.setPharmacyAddress("Bhubaneswar");
		pending.setFullName("Pharmacy Owner");
		pending.setEmail("owner@example.com");
		pending.setPassword("encodedPassword");
		pending.setExpiresAt(java.time.LocalDateTime.now().plusMinutes(10));

		when(pendingRegistrationRepository.findByEmailIgnoreCase("owner@example.com")).thenReturn(Optional.of(pending));

		when(userRepository.existsByEmailIgnoreCase("owner@example.com")).thenReturn(false);

		when(pharmacyRepository.existsByEmailIgnoreCase("pharmacy@example.com")).thenReturn(false);

		when(pharmacyRepository.save(any(Pharmacy.class))).thenAnswer(invocation -> {
			Pharmacy pharmacy = invocation.getArgument(0);
			pharmacy.setId(10L);
			return pharmacy;
		});

		when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
			User user = invocation.getArgument(0);
			user.setId(1L);
			return user;
		});

		when(jwtService.generateToken(any(UserDetails.class))).thenReturn("registration-jwt-token");

		AuthResponse response = authService.verifyRegistration(request);

		assertNotNull(response);

		assertEquals("Email verified and registration successful", response.getMessage());

		assertEquals("registration-jwt-token", response.getToken());
		assertEquals(1L, response.getUserId());
		assertEquals("Pharmacy Owner", response.getFullName());
		assertEquals("owner@example.com", response.getEmail());
		assertEquals("ADMIN", response.getRole());

		verify(otpService).verifyOtp("owner@example.com", "123456", OtpPurpose.REGISTRATION);

		verify(pharmacyRepository).save(argThat(pharmacy -> "ABC Pharmacy".equals(pharmacy.getPharmacyName())
				&& "pharmacy@example.com".equals(pharmacy.getEmail()) && "9876543210".equals(pharmacy.getPhone())
				&& "Bhubaneswar".equals(pharmacy.getAddress()) && pharmacy.isActive()));

		verify(userRepository).save(argThat(user -> "Pharmacy Owner".equals(user.getFullName())
				&& "owner@example.com".equals(user.getEmail()) && "encodedPassword".equals(user.getPassword())
				&& "ADMIN".equals(user.getRole()) && user.isActive() && user.isEmailVerified()
				&& user.getPharmacy() != null && Long.valueOf(10L).equals(user.getPharmacy().getId())));

		verify(pendingRegistrationRepository).delete(pending);

		verify(jwtService).generateToken(any(UserDetails.class));
	}

	@Test
	void verifyRegistration_ShouldRejectExpiredRegistration() {

		VerifyRegistrationOtpRequest request = new VerifyRegistrationOtpRequest();
		request.setEmail("owner@example.com");
		request.setOtp("123456");

		PendingRegistration pending = new PendingRegistration();
		pending.setEmail("owner@example.com");
		pending.setExpiresAt(java.time.LocalDateTime.now().minusMinutes(5));

		when(pendingRegistrationRepository.findByEmailIgnoreCase("owner@example.com")).thenReturn(Optional.of(pending));

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> authService.verifyRegistration(request));

		assertEquals("Registration session expired. Please register again.", exception.getMessage());

		verify(pendingRegistrationRepository).delete(pending);

		verify(otpService, never()).verifyOtp(anyString(), anyString(), any(OtpPurpose.class));

		verify(pharmacyRepository, never()).save(any(Pharmacy.class));

		verify(userRepository, never()).save(any(User.class));

		verify(jwtService, never()).generateToken(any(UserDetails.class));
	}

	@Test
	void resetPassword_ShouldEncodeAndSaveNewPasswordSuccessfully() {

		ResetPasswordRequest request = new ResetPasswordRequest();
		request.setEmail(" OWNER@EXAMPLE.COM ");
		request.setOtp("123456");
		request.setNewPassword("NewPassword@123");

		User user = new User();
		user.setId(1L);
		user.setEmail("owner@example.com");
		user.setPassword("oldEncodedPassword");
		user.setRole("ADMIN");
		user.setActive(true);

		when(userRepository.findByEmailIgnoreCase("owner@example.com")).thenReturn(Optional.of(user));

		when(passwordEncoder.encode("NewPassword@123")).thenReturn("newEncodedPassword");

		when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

		RegistrationResponse response = authService.resetPassword(request);

		assertNotNull(response);

		assertEquals("Password reset successfully.", response.getMessage());
		assertEquals("owner@example.com", response.getEmail());
		assertEquals("newEncodedPassword", user.getPassword());

		verify(otpService).verifyOtp("owner@example.com", "123456", OtpPurpose.PASSWORD_RESET);

		verify(passwordEncoder).encode("NewPassword@123");
		verify(userRepository).save(user);
	}

	@Test
	void resetPassword_ShouldRejectUnknownEmail() {

		ResetPasswordRequest request = new ResetPasswordRequest();
		request.setEmail("unknown@example.com");
		request.setOtp("123456");
		request.setNewPassword("NewPassword@123");

		when(userRepository.findByEmailIgnoreCase("unknown@example.com")).thenReturn(Optional.empty());

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> authService.resetPassword(request));

		assertEquals("Invalid email or OTP", exception.getMessage());

		verify(otpService, never()).verifyOtp(anyString(), anyString(), any(OtpPurpose.class));

		verify(passwordEncoder, never()).encode(anyString());

		verify(userRepository, never()).save(any(User.class));
	}

	@Test
	void forgotPassword_ShouldSendOtpForActiveUser() {

		ForgotPasswordRequest request = new ForgotPasswordRequest();
		request.setEmail(" OWNER@EXAMPLE.COM ");

		User user = new User();
		user.setId(1L);
		user.setEmail("owner@example.com");
		user.setActive(true);

		when(userRepository.findByEmailIgnoreCase("owner@example.com")).thenReturn(Optional.of(user));

		RegistrationResponse response = authService.forgotPassword(request);

		assertNotNull(response);

		assertEquals("If an account exists for this email, a password reset OTP has been sent.", response.getMessage());

		assertEquals("owner@example.com", response.getEmail());

		verify(otpService).generateAndSendOtp("owner@example.com", OtpPurpose.PASSWORD_RESET);
	}

	@Test
	void forgotPassword_ShouldNotSendOtpForUnknownUser() {

		ForgotPasswordRequest request = new ForgotPasswordRequest();
		request.setEmail("unknown@example.com");

		when(userRepository.findByEmailIgnoreCase("unknown@example.com")).thenReturn(Optional.empty());

		RegistrationResponse response = authService.forgotPassword(request);

		assertNotNull(response);

		assertEquals("If an account exists for this email, a password reset OTP has been sent.", response.getMessage());

		assertEquals("unknown@example.com", response.getEmail());

		verify(otpService, never()).generateAndSendOtp(anyString(), any(OtpPurpose.class));
	}

	@Test
	void sendLoginOtp_ShouldSendOtpForActiveVerifiedUser() {

		LoginOtpRequest request = new LoginOtpRequest();
		request.setEmail(" OWNER@EXAMPLE.COM ");

		User user = new User();
		user.setId(1L);
		user.setEmail("owner@example.com");
		user.setActive(true);
		user.setEmailVerified(true);

		when(userRepository.findByEmailIgnoreCase("owner@example.com")).thenReturn(Optional.of(user));

		RegistrationResponse response = authService.sendLoginOtp(request);

		assertNotNull(response);

		assertEquals("If an active verified account exists for this email, a login OTP has been sent.",
				response.getMessage());

		assertEquals("owner@example.com", response.getEmail());

		verify(otpService).generateAndSendOtp("owner@example.com", OtpPurpose.LOGIN);
	}

	@Test
	void sendLoginOtp_ShouldNotSendOtpForInactiveUser() {

		LoginOtpRequest request = new LoginOtpRequest();
		request.setEmail("owner@example.com");

		User user = new User();
		user.setEmail("owner@example.com");
		user.setActive(false);
		user.setEmailVerified(true);

		when(userRepository.findByEmailIgnoreCase("owner@example.com")).thenReturn(Optional.of(user));

		RegistrationResponse response = authService.sendLoginOtp(request);

		assertNotNull(response);

		assertEquals("If an active verified account exists for this email, a login OTP has been sent.",
				response.getMessage());

		verify(otpService, never()).generateAndSendOtp(anyString(), any(OtpPurpose.class));
	}

	@Test
	void verifyLoginOtp_ShouldAuthenticateActiveVerifiedUserSuccessfully() {

		VerifyLoginOtpRequest request = new VerifyLoginOtpRequest();
		request.setEmail(" OWNER@EXAMPLE.COM ");
		request.setOtp("123456");

		User user = new User();
		user.setId(1L);
		user.setFullName("Pharmacy Owner");
		user.setEmail("owner@example.com");
		user.setPassword("encoded-password");
		user.setRole("ADMIN");
		user.setActive(true);
		user.setEmailVerified(true);

		when(userRepository.findByEmailIgnoreCase("owner@example.com")).thenReturn(Optional.of(user));

		when(jwtService.generateToken(any(UserDetails.class))).thenReturn("login-otp-jwt-token");

		AuthResponse response = authService.verifyLoginOtp(request);

		assertNotNull(response);

		assertEquals("Login successful", response.getMessage());

		verify(otpService).verifyOtp("owner@example.com", "123456", OtpPurpose.LOGIN);

		verify(jwtService).generateToken(any(UserDetails.class));
	}

	@Test
	void verifyLoginOtp_ShouldRejectInactiveUser() {

		VerifyLoginOtpRequest request = new VerifyLoginOtpRequest();
		request.setEmail("owner@example.com");
		request.setOtp("123456");

		User user = new User();
		user.setEmail("owner@example.com");
		user.setActive(false);
		user.setEmailVerified(true);

		when(userRepository.findByEmailIgnoreCase("owner@example.com")).thenReturn(Optional.of(user));

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> authService.verifyLoginOtp(request));

		assertEquals("Invalid email or OTP.", exception.getMessage());

		verify(otpService, never()).verifyOtp(anyString(), anyString(), any(OtpPurpose.class));

		verify(jwtService, never()).generateToken(any(UserDetails.class));
	}

	@Test
	void resendRegistrationOtp_ShouldSendNewOtpSuccessfully() {

		String email = "owner@example.com";

		PendingRegistration pending = new PendingRegistration();
		pending.setEmail(email);
		pending.setExpiresAt(LocalDateTime.now().plusMinutes(10));

		when(pendingRegistrationRepository.findByEmailIgnoreCase(email)).thenReturn(Optional.of(pending));

		RegistrationResponse response = authService.resendRegistrationOtp(" OWNER@EXAMPLE.COM ");

		assertNotNull(response);

		assertEquals("A new registration OTP has been sent successfully.", response.getMessage());

		assertEquals(email, response.getEmail());

		verify(otpService).generateAndSendOtp(email, OtpPurpose.REGISTRATION);
	}

	
	
}
