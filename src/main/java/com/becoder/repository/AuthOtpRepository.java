package com.becoder.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import com.becoder.entity.AuthOtp;
import com.becoder.entity.OtpPurpose;

import jakarta.persistence.LockModeType;

public interface AuthOtpRepository extends JpaRepository<AuthOtp, Long> {

	List<AuthOtp> findByEmailAndPurposeAndConsumedFalse(String email, OtpPurpose purpose);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<AuthOtp> findTopByEmailAndPurposeAndConsumedFalseOrderByCreatedAtDesc(String email, OtpPurpose purpose);

	void deleteByEmailAndPurpose(String email, OtpPurpose purpose);
}
