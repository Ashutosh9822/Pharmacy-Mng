
package com.becoder.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.becoder.entity.AuthOtp;
import com.becoder.entity.OtpPurpose;

public interface AuthOtpRepository extends JpaRepository<AuthOtp, Long> {

	List<AuthOtp> findByEmailAndPurposeAndConsumedFalse(String email, OtpPurpose purpose);

	@Query(value = """
			SELECT *
			FROM auth_otps
			WHERE email = :email
			  AND purpose = :#{#purpose.name()}
			  AND consumed = false
			ORDER BY created_at DESC
			LIMIT 1
			FOR UPDATE
			""", nativeQuery = true)
	Optional<AuthOtp> findTopByEmailAndPurposeAndConsumedFalseOrderByCreatedAtDesc(@Param("email") String email,
			@Param("purpose") OtpPurpose purpose);

	void deleteByEmailAndPurpose(String email, OtpPurpose purpose);
}
