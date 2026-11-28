package com.becoder.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.becoder.service.EmailService;

@RestController
@RequestMapping("/api/test/email")
public class EmailTestController {

    @Autowired
    private EmailService emailService;

    @PostMapping("/send")
    public ResponseEntity<String> sendTestEmail(@RequestParam String email) {
        emailService.sendOtpEmail(
            email,
            "123456",
            "SMTP configuration testing"
        );
        
        return ResponseEntity.ok("Test email sent successfully");
    }
}
