package com.becoder.service;

import com.becoder.entity.OtpPurpose;

public interface OtpService {

	void generateAndSendOtp(String email, OtpPurpose purpose);

    void verifyOtp(String email, String otp, OtpPurpose purpose);
	
}
