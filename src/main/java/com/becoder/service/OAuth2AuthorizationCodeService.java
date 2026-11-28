package com.becoder.service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.becoder.entity.OAuth2AuthorizationCode;
import com.becoder.entity.User;
import com.becoder.repository.OAuth2AuthorizationCodeRepository;

@Service
public class OAuth2AuthorizationCodeService {

	private static final Duration CODE_VALIDITY = Duration.ofSeconds(60);

	private final OAuth2AuthorizationCodeRepository codeRepository;

	private final SecureRandom secureRandom = new SecureRandom();

	public OAuth2AuthorizationCodeService(OAuth2AuthorizationCodeRepository codeRepository) {
		this.codeRepository = codeRepository;
	}

	/**
	 * Generates a secure, temporary authorization code. Only its SHA-256 hash is
	 * stored in the database.
	 */
	@Transactional
	public String generateAuthorizationCode(User user) {

		if (user == null || user.getId() == null) {
			throw new IllegalArgumentException("Valid user is required.");
		}

		byte[] randomBytes = new byte[32];
		secureRandom.nextBytes(randomBytes);

		String rawCode = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

		LocalDateTime now = LocalDateTime.now();

		OAuth2AuthorizationCode authorizationCode = new OAuth2AuthorizationCode();

		authorizationCode.setUser(user);
		authorizationCode.setCodeHash(hashCode(rawCode));
		authorizationCode.setExpiresAt(now.plus(CODE_VALIDITY));

		codeRepository.save(authorizationCode);

		return rawCode;
	}

	/**
	 * Validates and consumes an authorization code. A code can only be consumed
	 * once.
	 */
	@Transactional
	public Optional<User> consumeAuthorizationCode(String rawCode) {

		if (!StringUtils.hasText(rawCode)) {
			return Optional.empty();
		}

		String codeHash = hashCode(rawCode);

		LocalDateTime now = LocalDateTime.now();

		int updatedRows = codeRepository.consumeCode(codeHash, now);

		// Zero means invalid, expired, or already consumed.
		if (updatedRows != 1) {
			return Optional.empty();
		}

		Optional<OAuth2AuthorizationCode> optionalCode = codeRepository.findByCodeHash(codeHash);

		if (optionalCode.isEmpty()) {
			return Optional.empty();
		}

		User user = optionalCode.get().getUser();

		// Recheck account status during code exchange.
		if (!user.isActive() || !user.isEmailVerified()) {
			return Optional.empty();
		}

		return Optional.of(user);
	}

	/**
	 * Removes expired or already consumed authorization codes.
	 */
	@Transactional
	public int cleanupAuthorizationCodes() {
		return codeRepository.deleteExpiredOrConsumedCodes(LocalDateTime.now());
	}

	/**
	 * Produces a SHA-256 hexadecimal hash.
	 */
	private String hashCode(String rawCode) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");

			byte[] hash = digest.digest(rawCode.getBytes(java.nio.charset.StandardCharsets.UTF_8));

			return HexFormat.of().formatHex(hash);

		} catch (NoSuchAlgorithmException exception) {

			throw new IllegalStateException("SHA-256 algorithm is not available.", exception);
		}
	}
	
}
