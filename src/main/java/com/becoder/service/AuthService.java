package com.becoder.service;

import com.becoder.dto.AuthResponse;
import com.becoder.dto.ForgotPasswordRequest;
import com.becoder.dto.LoginOtpRequest;
import com.becoder.dto.LoginRequest;
import com.becoder.dto.RegisterRequest;
import com.becoder.dto.RegistrationResponse;
import com.becoder.dto.ResetPasswordRequest;
import com.becoder.dto.VerifyLoginOtpRequest;
import com.becoder.dto.VerifyRegistrationOtpRequest;

public interface AuthService {

	RegistrationResponse register(RegisterRequest request);

	AuthResponse verifyRegistration(VerifyRegistrationOtpRequest request);

	RegistrationResponse resendRegistrationOtp(String email);

	AuthResponse login(LoginRequest request);
	
	RegistrationResponse forgotPassword(ForgotPasswordRequest request);

	RegistrationResponse resetPassword(ResetPasswordRequest request);
	
	RegistrationResponse sendLoginOtp(LoginOtpRequest request);

	AuthResponse verifyLoginOtp(VerifyLoginOtpRequest request);
}
