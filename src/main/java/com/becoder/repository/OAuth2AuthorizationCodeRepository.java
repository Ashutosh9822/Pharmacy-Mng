package com.becoder.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.becoder.entity.OAuth2AuthorizationCode;

@Repository
public interface OAuth2AuthorizationCodeRepository extends JpaRepository<OAuth2AuthorizationCode, Long> {

	Optional<OAuth2AuthorizationCode> findByCodeHash(String codeHash);

	@Modifying
	@Query("""
			UPDATE OAuth2AuthorizationCode c
			SET c.consumedAt = :now
			WHERE c.codeHash = :codeHash
			  AND c.consumedAt IS NULL
			  AND c.expiresAt > :now
			""")
	int consumeCode(@Param("codeHash") String codeHash, @Param("now") LocalDateTime now);

	@Modifying
	@Query("""
			DELETE FROM OAuth2AuthorizationCode c
			WHERE c.expiresAt < :now
			   OR c.consumedAt IS NOT NULL
			""")
	int deleteExpiredOrConsumedCodes(@Param("now") LocalDateTime now);
}
