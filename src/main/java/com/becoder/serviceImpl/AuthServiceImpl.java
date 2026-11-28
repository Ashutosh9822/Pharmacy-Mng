package com.becoder.serviceImpl;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.becoder.dto.AuthResponse;
import com.becoder.dto.ForgotPasswordRequest;
import com.becoder.dto.LoginOtpRequest;
import com.becoder.dto.LoginRequest;
import com.becoder.dto.RegisterRequest;
import com.becoder.dto.RegistrationResponse;
import com.becoder.dto.ResetPasswordRequest;
import com.becoder.dto.VerifyLoginOtpRequest;
import com.becoder.dto.VerifyRegistrationOtpRequest;
import com.becoder.entity.OtpPurpose;
import com.becoder.entity.PendingRegistration;
import com.becoder.entity.Pharmacy;
import com.becoder.entity.User;
import com.becoder.repository.PendingRegistrationRepository;
import com.becoder.repository.PharmacyRepository;
import com.becoder.repository.UserRepository;
import com.becoder.service.AuthService;
import com.becoder.service.JwtService;
import com.becoder.service.OtpService;

@Service
public class AuthServiceImpl implements AuthService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PharmacyRepository pharmacyRepository;

    @Autowired
    private PendingRegistrationRepository pendingRegistrationRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private OtpService otpService;

    // STEP 1: Initiate registration and send OTP
    @Override
    @Transactional
    public RegistrationResponse register(RegisterRequest request) {

        String email = request.getEmail().trim().toLowerCase();
        String pharmacyEmail = request.getPharmacyEmail().trim().toLowerCase();

        // Remove expired pending registrations
        pendingRegistrationRepository.deleteByExpiresAtBefore(LocalDateTime.now());
        
        // Check existing owner account
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException(
                    "An account with this email already exists");
        }

        // Check existing pharmacy
        if (pharmacyRepository.existsByEmailIgnoreCase(pharmacyEmail)) {
            throw new IllegalArgumentException(
                    "A pharmacy with this email already exists");
        }

        // Prevent same email being used for both accounts
        if (email.equals(pharmacyEmail)) {
            throw new IllegalArgumentException(
                    "Owner email and pharmacy email must be different");
        }

        // Check whether this registration is already pending
        PendingRegistration pending = pendingRegistrationRepository
                .findByEmailIgnoreCase(email)
                .orElse(new PendingRegistration());

        // Check pharmacy email against other pending registrations
        if (pendingRegistrationRepository.existsByPharmacyEmailIgnoreCaseAndEmailNotIgnoreCase(pharmacyEmail, email)) {
            throw new IllegalArgumentException("A registration with this pharmacy email is already pending");
        }

        pending.setPharmacyName(request.getPharmacyName().trim());
        pending.setPharmacyEmail(pharmacyEmail);

        pending.setPharmacyPhone(
                request.getPharmacyPhone() == null
                        ? null : request.getPharmacyPhone().trim());

        pending.setPharmacyAddress(
                request.getPharmacyAddress() == null
                        ? null : request.getPharmacyAddress().trim());

        pending.setFullName(request.getFullName().trim());
        pending.setEmail(email);

        // Store only encoded password
        pending.setPassword(passwordEncoder.encode(request.getPassword()));

        // Pending registration expires after 15 minutes
        pending.setExpiresAt(LocalDateTime.now().plusMinutes(15));

        pendingRegistrationRepository.save(pending);

        // Send registration OTP
        otpService.generateAndSendOtp(email, OtpPurpose.REGISTRATION);

        return new RegistrationResponse(
                "Registration OTP sent successfully. Please verify your email.",
                email);
    }

    // STEP 2: Verify registration OTP and create accounts
    @Override
    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public AuthResponse verifyRegistration(VerifyRegistrationOtpRequest request) {

        String email = request.getEmail().trim().toLowerCase();

        PendingRegistration pending = pendingRegistrationRepository
                .findByEmailIgnoreCase(email)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No pending registration found for this email"));

        if (pending.getExpiresAt().isBefore(LocalDateTime.now())) {
            pendingRegistrationRepository.delete(pending);

            throw new IllegalArgumentException(
                    "Registration session expired. Please register again.");
        }

        // Verify OTP
        otpService.verifyOtp(
                email,
                request.getOtp(),
                OtpPurpose.REGISTRATION);

        // Recheck unique constraints before account creation
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException(
                    "An account with this email already exists");
        }

        if (pharmacyRepository.existsByEmailIgnoreCase(
                pending.getPharmacyEmail())) {

            throw new IllegalArgumentException(
                    "A pharmacy with this email already exists");
        }

        // Create Pharmacy
        Pharmacy pharmacy = new Pharmacy();

        pharmacy.setPharmacyName(pending.getPharmacyName());
        pharmacy.setEmail(pending.getPharmacyEmail());
        pharmacy.setPhone(pending.getPharmacyPhone());
        pharmacy.setAddress(pending.getPharmacyAddress());
        pharmacy.setActive(true);

        Pharmacy savedPharmacy = pharmacyRepository.save(pharmacy);

        // Create ADMIN owner account
        User user = new User();

        user.setFullName(pending.getFullName());
        user.setEmail(email);
        user.setPassword(pending.getPassword());
        user.setRole("ADMIN");
        user.setActive(true);
        user.setEmailVerified(true);
        user.setPharmacy(savedPharmacy);

        User savedUser = userRepository.save(user);

        // Delete pending registration
        pendingRegistrationRepository.delete(pending);

        // Generate JWT only after successful verification
        UserDetails userDetails =
                org.springframework.security.core.userdetails.User
                        .withUsername(savedUser.getEmail())
                        .password(savedUser.getPassword())
                        .roles(savedUser.getRole())
                        .build();

        String token = jwtService.generateToken(userDetails);

        return new AuthResponse(
                "Email verified and registration successful",
                token,
                savedUser.getId(),
                savedUser.getFullName(),
                savedUser.getEmail(),
                savedUser.getRole());
    }

    // STEP 3: Resend registration OTP
    @Override
    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public RegistrationResponse resendRegistrationOtp(String email) {

        email = email.trim().toLowerCase();

        PendingRegistration pending = pendingRegistrationRepository
                .findByEmailIgnoreCase(email)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No pending registration found for this email"));

        if (pending.getExpiresAt().isBefore(LocalDateTime.now())) {
            pendingRegistrationRepository.delete(pending);

            throw new IllegalArgumentException(
                    "Registration session expired. Please register again.");
        }

        otpService.generateAndSendOtp(email, OtpPurpose.REGISTRATION);

        return new RegistrationResponse(
                "A new registration OTP has been sent successfully.",
                email);
    }

    // EXISTING PASSWORD LOGIN
    @Override
    public AuthResponse login(LoginRequest request) {

        String email = request.getEmail().trim().toLowerCase();

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        email, request.getPassword()));

        UserDetails userDetails = (UserDetails) authentication.getPrincipal();

        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Invalid credentials"));

        String token = jwtService.generateToken(userDetails);

        return new AuthResponse(
                "Login successful",
                token,
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole());
    }

    @Override
    @Transactional
    public RegistrationResponse forgotPassword(ForgotPasswordRequest request) {

        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);

        Optional<User> userOptional = userRepository.findByEmailIgnoreCase(email);

        // Generic response to avoid revealing whether an account exists
        if (userOptional.isPresent() && userOptional.get().isActive()) {
            otpService.generateAndSendOtp(email, OtpPurpose.PASSWORD_RESET);
        }

        return new RegistrationResponse(
            "If an account exists for this email, a password reset OTP has been sent.",
            email
        );
    }

    @Override
    @Transactional
    public RegistrationResponse resetPassword(ResetPasswordRequest request) {

        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);

        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new IllegalArgumentException("Invalid email or OTP"));

        otpService.verifyOtp(email, request.getOtp(), OtpPurpose.PASSWORD_RESET);

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));

        userRepository.save(user);

        return new RegistrationResponse(
            "Password reset successfully.",
            email
        );
    }
    
    @Override
    @Transactional
    public RegistrationResponse sendLoginOtp(LoginOtpRequest request) {

        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);

        Optional<User> userOptional = userRepository.findByEmailIgnoreCase(email);

        // Use a generic response to avoid revealing whether an account exists.
        if (userOptional.isEmpty() || !userOptional.get().isActive() || !userOptional.get().isEmailVerified()) {
            return new RegistrationResponse("If an active verified account exists for this email, a login OTP has been sent.",email);
        }

        otpService.generateAndSendOtp(email, OtpPurpose.LOGIN);
        return new RegistrationResponse(
                "If an active verified account exists for this email, a login OTP has been sent.",
                email
        );
    }

    @Override
    @Transactional
    public AuthResponse verifyLoginOtp(VerifyLoginOtpRequest request) {

        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);

        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new IllegalArgumentException("Invalid email or OTP."));

        if (!user.isActive() || !user.isEmailVerified()) {
            throw new IllegalArgumentException("Invalid email or OTP.");
        }

        // Verify the OTP for LOGIN purpose.
        otpService.verifyOtp(email, request.getOtp(), OtpPurpose.LOGIN);

        // Generate JWT using the existing authentication configuration.
        org.springframework.security.core.userdetails.UserDetails userDetails =
                org.springframework.security.core.userdetails.User
                        .withUsername(user.getEmail())
                        .password(user.getPassword())
                        .roles(user.getRole())
                        .build();

        String token = jwtService.generateToken(userDetails);

        return new AuthResponse(
                "Login successful",
                token,
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole()
        );
    }
    
}
