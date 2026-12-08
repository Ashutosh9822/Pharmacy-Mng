package com.becoder.serviceImpl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.becoder.entity.AuthOtp;
import com.becoder.entity.OtpPurpose;
import com.becoder.exception.InvalidOtpException;
import com.becoder.exception.OtpExpiredException;
import com.becoder.exception.OtpRateLimitException;
import com.becoder.repository.AuthOtpRepository;
import com.becoder.service.EmailService;

@ExtendWith(MockitoExtension.class)
class OtpServiceImplTest {

	@Mock
	private AuthOtpRepository authOtpRepository;

	@Mock
	private PasswordEncoder passwordEncoder;

	@Mock
	private EmailService emailService;

	@InjectMocks
	private OtpServiceImpl otpService;

	@Test
	void generateAndSendOtp_ShouldGenerateSaveAndSendOtpSuccessfully() {

		String email = "owner@example.com";
		OtpPurpose purpose = OtpPurpose.REGISTRATION;

		when(authOtpRepository.findByEmailAndPurposeAndConsumedFalse(email, purpose))
				.thenReturn(Collections.emptyList());

		when(passwordEncoder.encode(anyString())).thenReturn("encoded-otp");

		otpService.generateAndSendOtp(email, purpose);

		verify(authOtpRepository).saveAll(Collections.emptyList());

		verify(passwordEncoder).encode(argThat((String otp) -> otp != null && otp.matches("\\d{6}")));

		verify(authOtpRepository)
				.save(argThat(authOtp -> authOtp.getEmail().equals(email) && authOtp.getPurpose() == purpose
						&& authOtp.getOtpHash().equals("encoded-otp") && authOtp.getAttempts() == 0
						&& !authOtp.isConsumed() && authOtp.getExpiresAt().isAfter(LocalDateTime.now())));

		verify(emailService).sendOtpEmail(eq(email), argThat(otp -> otp != null && otp.matches("\\d{6}")),
				eq("registration"));
	}

	@Test
	void generateAndSendOtp_ShouldRejectRequestWithinResendCooldown() {

		String email = "owner@example.com";
		OtpPurpose purpose = OtpPurpose.REGISTRATION;

		AuthOtp previousOtp = new AuthOtp();
		previousOtp.setEmail(email);
		previousOtp.setPurpose(purpose);

		// Set createdAt through the entity lifecycle callback
		previousOtp.onCreate();

		when(authOtpRepository.findByEmailAndPurposeAndConsumedFalse(email, purpose)).thenReturn(List.of(previousOtp));

		OtpRateLimitException exception = assertThrows(OtpRateLimitException.class,
				() -> otpService.generateAndSendOtp(email, purpose));

		assertEquals("Please wait 60 seconds before requesting another OTP", exception.getMessage());

		verify(authOtpRepository, never()).save(any(AuthOtp.class));

		verify(emailService, never()).sendOtpEmail(anyString(), anyString(), anyString());
	}

	@Test
	void generateAndSendOtp_ShouldInvalidatePreviousOtps() {

		String email = "owner@example.com";
		OtpPurpose purpose = OtpPurpose.REGISTRATION;

		AuthOtp previousOtp = new AuthOtp();
		previousOtp.setEmail(email);
		previousOtp.setPurpose(purpose);
		previousOtp.onCreate();

		ReflectionTestUtils.setField(previousOtp, "createdAt", LocalDateTime.now().minusSeconds(90));

		when(authOtpRepository.findByEmailAndPurposeAndConsumedFalse(email, purpose)).thenReturn(List.of(previousOtp));

		when(passwordEncoder.encode(anyString())).thenReturn("new-encoded-otp");

		otpService.generateAndSendOtp(email, purpose);

		// Previous OTP must be consumed.
		assertTrue(previousOtp.isConsumed());

		// Verify that the previous OTP was saved.
		verify(authOtpRepository).saveAll(any());

		// Verify that the new OTP was saved.
		verify(authOtpRepository).save(any(AuthOtp.class));

		// Verify that the new OTP was emailed.
		verify(emailService).sendOtpEmail(eq(email), argThat((String otp) -> otp != null && otp.matches("\\d{6}")),
				eq("registration"));
	}

	@Test
	void verifyOtp_ShouldAcceptValidOtpAndConsumeIt() {

		String email = "owner@example.com";
		String otp = "123456";
		OtpPurpose purpose = OtpPurpose.REGISTRATION;

		AuthOtp authOtp = new AuthOtp();
		authOtp.setEmail(email);
		authOtp.setPurpose(purpose);
		authOtp.setOtpHash("encoded-otp");
		authOtp.setExpiresAt(LocalDateTime.now().plusMinutes(5));
		authOtp.setAttempts(0);
		authOtp.setConsumed(false);
		authOtp.onCreate();

		when(authOtpRepository.findTopByEmailAndPurposeAndConsumedFalseOrderByCreatedAtDesc(email, purpose))
				.thenReturn(java.util.Optional.of(authOtp));

		when(passwordEncoder.matches(otp, "encoded-otp")).thenReturn(true);

		assertDoesNotThrow(() -> otpService.verifyOtp(email, otp, purpose));

		assertTrue(authOtp.isConsumed());

		verify(passwordEncoder).matches(otp, "encoded-otp");

		verify(authOtpRepository).save(authOtp);
	}

	@Test
	void verifyOtp_ShouldRejectIncorrectOtpAndIncrementAttempts() {

		String email = "owner@example.com";
		String otp = "123456";
		OtpPurpose purpose = OtpPurpose.REGISTRATION;

		AuthOtp authOtp = new AuthOtp();
		authOtp.setEmail(email);
		authOtp.setPurpose(purpose);
		authOtp.setOtpHash("encoded-otp");
		authOtp.setExpiresAt(LocalDateTime.now().plusMinutes(5));
		authOtp.setAttempts(0);
		authOtp.setConsumed(false);
		authOtp.onCreate();

		when(authOtpRepository.findTopByEmailAndPurposeAndConsumedFalseOrderByCreatedAtDesc(email, purpose))
				.thenReturn(java.util.Optional.of(authOtp));

		when(passwordEncoder.matches(otp, "encoded-otp")).thenReturn(false);

		InvalidOtpException exception = assertThrows(InvalidOtpException.class,
				() -> otpService.verifyOtp(email, otp, purpose));

		assertEquals("Invalid OTP", exception.getMessage());

		assertEquals(1, authOtp.getAttempts());

		assertFalse(authOtp.isConsumed());

		verify(authOtpRepository).save(authOtp);
	}

	@Test
	void verifyOtp_ShouldRejectExpiredOtpAndConsumeIt() {

		String email = "owner@example.com";
		String otp = "123456";
		OtpPurpose purpose = OtpPurpose.REGISTRATION;

		AuthOtp authOtp = new AuthOtp();
		authOtp.setEmail(email);
		authOtp.setPurpose(purpose);
		authOtp.setOtpHash("encoded-otp");
		authOtp.setExpiresAt(LocalDateTime.now().minusMinutes(1));
		authOtp.setAttempts(0);
		authOtp.setConsumed(false);
		authOtp.onCreate();

		when(authOtpRepository.findTopByEmailAndPurposeAndConsumedFalseOrderByCreatedAtDesc(email, purpose))
				.thenReturn(java.util.Optional.of(authOtp));

		OtpExpiredException exception = assertThrows(OtpExpiredException.class,
				() -> otpService.verifyOtp(email, otp, purpose));

		assertEquals("OTP has expired. Please request a new OTP", exception.getMessage());

		assertTrue(authOtp.isConsumed());

		verify(authOtpRepository).save(authOtp);

		verify(passwordEncoder, never()).matches(anyString(), anyString());
	}

	@Test
	void verifyOtp_ShouldRejectOtpAfterMaximumAttempts() {

		String email = "owner@example.com";
		OtpPurpose purpose = OtpPurpose.REGISTRATION;

		AuthOtp authOtp = new AuthOtp();
		authOtp.setEmail(email);
		authOtp.setPurpose(purpose);
		authOtp.setOtpHash("encoded-otp");
		authOtp.setExpiresAt(LocalDateTime.now().plusMinutes(5));
		authOtp.setAttempts(5);
		authOtp.setConsumed(false);
		authOtp.onCreate();

		when(authOtpRepository.findTopByEmailAndPurposeAndConsumedFalseOrderByCreatedAtDesc(email, purpose))
				.thenReturn(java.util.Optional.of(authOtp));

		InvalidOtpException exception = assertThrows(InvalidOtpException.class,
				() -> otpService.verifyOtp(email, "123456", purpose));

		assertEquals("Maximum OTP verification attempts exceeded", exception.getMessage());

		assertTrue(authOtp.isConsumed());

		verify(authOtpRepository).save(authOtp);

		verify(passwordEncoder, never()).matches(anyString(), anyString());
	}

	@Test
	void verifyOtp_ShouldConsumeOtpAfterFifthIncorrectAttempt() {

		String email = "owner@example.com";
		String otp = "123456";
		OtpPurpose purpose = OtpPurpose.REGISTRATION;

		AuthOtp authOtp = new AuthOtp();
		authOtp.setEmail(email);
		authOtp.setPurpose(purpose);
		authOtp.setOtpHash("encoded-otp");
		authOtp.setExpiresAt(LocalDateTime.now().plusMinutes(5));
		authOtp.setAttempts(4);
		authOtp.setConsumed(false);
		authOtp.onCreate();

		when(authOtpRepository.findTopByEmailAndPurposeAndConsumedFalseOrderByCreatedAtDesc(email, purpose))
				.thenReturn(java.util.Optional.of(authOtp));

		when(passwordEncoder.matches(otp, "encoded-otp")).thenReturn(false);

		InvalidOtpException exception = assertThrows(InvalidOtpException.class,
				() -> otpService.verifyOtp(email, otp, purpose));

		assertEquals("Invalid OTP", exception.getMessage());

		assertEquals(5, authOtp.getAttempts());

		assertTrue(authOtp.isConsumed());

		verify(authOtpRepository).save(authOtp);
	}

	
	
}
