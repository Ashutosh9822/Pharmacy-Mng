package com.becoder.serviceImpl;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.becoder.entity.AuthOtp;
import com.becoder.entity.OtpPurpose;
import com.becoder.exception.InvalidOtpException;
import com.becoder.exception.OtpExpiredException;
import com.becoder.exception.OtpRateLimitException;
import com.becoder.repository.AuthOtpRepository;
import com.becoder.service.EmailService;
import com.becoder.service.OtpService;

@Service
public class OtpServiceImpl implements OtpService {

    private static final int OTP_VALIDITY_MINUTES = 5;
    private static final int RESEND_COOLDOWN_SECONDS = 60;
    private static final int MAX_ATTEMPTS = 5;

    private final SecureRandom secureRandom = new SecureRandom();

    @Autowired
    private AuthOtpRepository authOtpRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private EmailService emailService;

    @Override
    @Transactional
    public void generateAndSendOtp(String email, OtpPurpose purpose) {

        LocalDateTime now = LocalDateTime.now();

        List<AuthOtp> previousOtps =
                authOtpRepository.findByEmailAndPurposeAndConsumedFalse(
                        email, purpose);

        // Enforce resend cooldown
        if (!previousOtps.isEmpty()) {

            AuthOtp latestOtp = previousOtps.stream()
                    .max((a, b) -> a.getCreatedAt().compareTo(b.getCreatedAt()))
                    .orElseThrow();

            if (latestOtp.getCreatedAt()
                    .plusSeconds(RESEND_COOLDOWN_SECONDS)
                    .isAfter(now)) {

                throw new OtpRateLimitException(
                        "Please wait 60 seconds before requesting another OTP");
            }
        }

        // Invalidate previous OTPs
        previousOtps.forEach(otp -> otp.setConsumed(true));
        authOtpRepository.saveAll(previousOtps);

        // Generate six-digit OTP
        String otp = String.format("%06d",
                secureRandom.nextInt(1_000_000));

        AuthOtp authOtp = new AuthOtp();
        authOtp.setEmail(email);
        authOtp.setPurpose(purpose);
        authOtp.setOtpHash(passwordEncoder.encode(otp));
        authOtp.setExpiresAt(now.plusMinutes(OTP_VALIDITY_MINUTES));
        authOtp.setAttempts(0);
        authOtp.setConsumed(false);

        authOtpRepository.save(authOtp);

        // Send OTP email
        emailService.sendOtpEmail(
                email,
                otp,
                purpose.name().replace("_", " ").toLowerCase());
    }

    @Override
    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            noRollbackFor = {
                    InvalidOtpException.class,
                    OtpExpiredException.class
            })
    public void verifyOtp(String email, String otp, OtpPurpose purpose) {

        AuthOtp authOtp = authOtpRepository
                .findTopByEmailAndPurposeAndConsumedFalseOrderByCreatedAtDesc(
                        email, purpose)
                .orElseThrow(() -> new InvalidOtpException(
                        "Invalid or expired OTP"));

        // Check maximum attempts
        if (authOtp.getAttempts() >= MAX_ATTEMPTS) {

            authOtp.setConsumed(true);
            authOtpRepository.save(authOtp);

            throw new InvalidOtpException(
                    "Maximum OTP verification attempts exceeded");
        }

        // Check expiration
        if (!authOtp.getExpiresAt().isAfter(LocalDateTime.now())) {

            authOtp.setConsumed(true);
            authOtpRepository.save(authOtp);

            throw new OtpExpiredException(
                    "OTP has expired. Please request a new OTP");
        }

        // Verify OTP
        if (!passwordEncoder.matches(otp, authOtp.getOtpHash())) {

            authOtp.setAttempts(authOtp.getAttempts() + 1);

            if (authOtp.getAttempts() >= MAX_ATTEMPTS) {
                authOtp.setConsumed(true);
            }

            authOtpRepository.save(authOtp);

            throw new InvalidOtpException("Invalid OTP");
        }

        // Consume OTP after successful verification
        authOtp.setConsumed(true);
        authOtpRepository.save(authOtp);
    }
}
