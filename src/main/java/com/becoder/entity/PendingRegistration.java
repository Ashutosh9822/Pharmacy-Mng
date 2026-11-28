package com.becoder.entity;

import java.time.LocalDateTime;

import jakarta.persistence.*;

@Entity
@Table(
	    name = "pending_registrations",
	    uniqueConstraints = {
	        @UniqueConstraint(
	            name = "uk_pending_registration_email",
	            columnNames = "email"
	        ),
	        @UniqueConstraint(
	            name = "uk_pending_registration_pharmacy_email",
	            columnNames = "pharmacy_email"
	        )
	    }
)
public class PendingRegistration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Pharmacy details
    @Column(name = "pharmacy_name", nullable = false, length = 150)
    private String pharmacyName;

    @Column(name = "pharmacy_email", nullable = false, length = 150)
    private String pharmacyEmail;

    @Column(name = "pharmacy_phone", length = 20)
    private String pharmacyPhone;

    @Column(name = "pharmacy_address", length = 255)
    private String pharmacyAddress;

    // Owner details
    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(nullable = false, length = 150)
    private String email;

    // Store BCrypt-encoded password, never the raw password
    @Column(nullable = false)
    private String password;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public PendingRegistration() {
    }

    @PrePersist
    public void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public String getPharmacyName() {
        return pharmacyName;
    }

    public void setPharmacyName(String pharmacyName) {
        this.pharmacyName = pharmacyName;
    }

    public String getPharmacyEmail() {
        return pharmacyEmail;
    }

    public void setPharmacyEmail(String pharmacyEmail) {
        this.pharmacyEmail = pharmacyEmail;
    }

    public String getPharmacyPhone() {
        return pharmacyPhone;
    }

    public void setPharmacyPhone(String pharmacyPhone) {
        this.pharmacyPhone = pharmacyPhone;
    }

    public String getPharmacyAddress() {
        return pharmacyAddress;
    }

    public void setPharmacyAddress(String pharmacyAddress) {
        this.pharmacyAddress = pharmacyAddress;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
