package com.becoder.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import com.becoder.entity.PendingRegistration;

public interface PendingRegistrationRepository extends JpaRepository<PendingRegistration, Long> {

	Optional<PendingRegistration> findByEmailIgnoreCase(String email);

	boolean existsByEmailIgnoreCase(String email);

	boolean existsByPharmacyEmailIgnoreCaseAndEmailNotIgnoreCase(String pharmacyEmail, String email);

	void deleteByEmailIgnoreCase(String email);

	@Transactional
	void deleteByExpiresAtBefore(LocalDateTime now);
}