package com.becoder.service;

public interface EmailService {

	void sendOtpEmail(String recipientEmail, String otp, String purpose);
	
}
