package com.cctv.controller;

import com.cctv.dto.request.OtpRequestDto;
import com.cctv.dto.request.OtpVerificationDto;
import com.cctv.dto.request.ResetPasswordRequest;
import com.cctv.service.OtpService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/otp")
public class OtpController {

    private static final Logger logger = LoggerFactory.getLogger(OtpController.class);

    private final OtpService otpService;

    public OtpController(OtpService otpService) {
        this.otpService = otpService;
    }

    // ===== SEND OTP VIA EMAIL =====
    @PostMapping("/send-email")
    public ResponseEntity<?> sendOtpEmail(@RequestBody OtpRequestDto request) {
        logger.info("POST /api/otp/send-email - Sending OTP to email: {}", request.getEmail());

        if (request.getEmail() == null || request.getEmail().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Email is required"));
        }

        try {
            otpService.sendOtpEmail(request.getEmail());
            return ResponseEntity.ok(Map.of("message", "OTP sent successfully to " + request.getEmail()));
        } catch (Exception e) {
            logger.error("Error sending OTP email: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    // ===== SEND OTP VIA MOBILE =====
    @PostMapping("/send-mobile")
    public ResponseEntity<?> sendOtpMobile(@RequestBody OtpRequestDto request) {
        logger.info("POST /api/otp/send-mobile - Sending OTP to mobile: {}", request.getMobile());

        if (request.getMobile() == null || request.getMobile().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Mobile number is required"));
        }

        try {
            otpService.sendOtpMobile(request.getMobile());
            return ResponseEntity.ok(Map.of("message", "OTP sent successfully to " + request.getMobile()));
        } catch (Exception e) {
            logger.error("Error sending OTP to mobile: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    // ===== VERIFY OTP VIA EMAIL =====
    @PostMapping("/verify-email")
    public ResponseEntity<?> verifyOtpEmail(@RequestBody OtpVerificationDto dto) {
        logger.info("POST /api/otp/verify-email - Verifying OTP for email: {}", dto.getEmail());

        if (dto.getEmail() == null || dto.getEmail().isBlank() || dto.getOtp() == null || dto.getOtp().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Email and OTP are required"));
        }

        boolean valid = otpService.verifyOtp(dto.getEmail(), dto.getOtp());
        if (valid) {
            return ResponseEntity.ok(Map.of("message", "OTP is valid"));
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("error", "Invalid or expired OTP"));
    }

    // ===== VERIFY OTP VIA MOBILE =====
    @PostMapping("/verify-mobile")
    public ResponseEntity<?> verifyOtpMobile(@RequestBody OtpVerificationDto dto) {
        logger.info("POST /api/otp/verify-mobile - Verifying OTP for mobile: {}", dto.getMobile());

        if (dto.getMobile() == null || dto.getMobile().isBlank() || dto.getOtp() == null || dto.getOtp().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Mobile and OTP are required"));
        }

        boolean valid = otpService.verifyOtpByMobile(dto.getMobile(), dto.getOtp());
        if (valid) {
            return ResponseEntity.ok(Map.of("message", "OTP is valid"));
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("error", "Invalid or expired OTP"));
    }

    // ===== RESET PASSWORD VIA EMAIL =====
    @PostMapping("/reset-password-email")
    public ResponseEntity<?> resetPasswordEmail(@RequestBody ResetPasswordRequest request) {
        logger.info("POST /api/otp/reset-password-email - Resetting password for email: {}", request.getEmail());

        if (request.getEmail() == null || request.getEmail().isBlank() ||
                request.getOtp() == null || request.getOtp().isBlank() ||
                request.getNewPassword() == null || request.getNewPassword().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Email, OTP and new password are required"));
        }

        if (request.getNewPassword().length() < 6) {
            return ResponseEntity.badRequest().body(Map.of("error", "Password must be at least 6 characters"));
        }

        boolean success = otpService.resetPassword(request.getEmail(), request.getOtp(), request.getNewPassword());
        if (success) {
            logger.info("Password reset successful for email: {}", request.getEmail());
            return ResponseEntity.ok(Map.of("message", "Password reset successfully"));
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("error", "Invalid or expired OTP"));
    }

    // ===== RESET PASSWORD VIA MOBILE =====
    @PostMapping("/reset-password-mobile")
    public ResponseEntity<?> resetPasswordMobile(@RequestBody ResetPasswordRequest request) {
        logger.info("POST /api/otp/reset-password-mobile - Resetting password for mobile: {}", request.getMobile());

        if (request.getMobile() == null || request.getMobile().isBlank() ||
                request.getOtp() == null || request.getOtp().isBlank() ||
                request.getNewPassword() == null || request.getNewPassword().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Mobile, OTP and new password are required"));
        }

        if (request.getNewPassword().length() < 6) {
            return ResponseEntity.badRequest().body(Map.of("error", "Password must be at least 6 characters"));
        }

        boolean success = otpService.resetPasswordByMobile(request.getMobile(), request.getOtp(), request.getNewPassword());
        if (success) {
            logger.info("Password reset successful for mobile: {}", request.getMobile());
            return ResponseEntity.ok(Map.of("message", "Password reset successfully"));
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("error", "Invalid or expired OTP"));
    }
}