package com.becoder.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.becoder.dto.AuthResponse;
import com.becoder.dto.ForgotPasswordRequest;
import com.becoder.dto.LoginOtpRequest;
import com.becoder.dto.LoginRequest;
import com.becoder.dto.RegisterRequest;
import com.becoder.dto.RegistrationResponse;
import com.becoder.dto.ResetPasswordRequest;
import com.becoder.dto.VerifyLoginOtpRequest;
import com.becoder.dto.VerifyRegistrationOtpRequest;
import com.becoder.service.AuthService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

	@Autowired
	private AuthService authService;

	// Step 1: Submit registration details and send OTP
	@PostMapping("/register")
	public ResponseEntity<RegistrationResponse> register(@Valid @RequestBody RegisterRequest request) {
		RegistrationResponse response = authService.register(request);
		return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
	}

	// Step 2: Verify OTP and create pharmacy + ADMIN account
	@PostMapping("/verify-registration")
	public ResponseEntity<AuthResponse> verifyRegistration(@Valid @RequestBody VerifyRegistrationOtpRequest request) {
		AuthResponse response = authService.verifyRegistration(request);
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	// Resends registration OTP
	@PostMapping("/resend-registration-otp")
	public ResponseEntity<RegistrationResponse> resendRegistrationOtp(@RequestParam String email) {
		RegistrationResponse response = authService.resendRegistrationOtp(email);
		return ResponseEntity.ok(response);
	}

	// Existing password login remains unchanged
	@PostMapping("/login")
	public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
		AuthResponse response = authService.login(request);
		return ResponseEntity.ok(response);
	}
	
	// Step 1: Request password reset OTP
	@PostMapping("/forgot-password")
	public ResponseEntity<RegistrationResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
	    RegistrationResponse response = authService.forgotPassword(request);
	    return ResponseEntity.ok(response);
	}

	// Step 2: Verify OTP and reset password
	@PostMapping("/reset-password")
	public ResponseEntity<RegistrationResponse> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
	    RegistrationResponse response = authService.resetPassword(request);
	    return ResponseEntity.ok(response);
	}
	
	@PostMapping("/send-login-otp")
	public ResponseEntity<RegistrationResponse> sendLoginOtp(@Valid @RequestBody LoginOtpRequest request) {
	    RegistrationResponse response = authService.sendLoginOtp(request);
	    return ResponseEntity.accepted().body(response);
	}

	@PostMapping("/verify-login-otp")
	public ResponseEntity<AuthResponse> verifyLoginOtp(@Valid @RequestBody VerifyLoginOtpRequest request) {
	    AuthResponse response = authService.verifyLoginOtp(request);
	    return ResponseEntity.ok(response);
	}
	
}
