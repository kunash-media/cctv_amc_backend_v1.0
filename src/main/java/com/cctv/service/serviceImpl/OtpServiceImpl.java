package com.cctv.service.serviceImpl;

import com.cctv.entity.AdminEntity;
import com.cctv.entity.OtpEntity;
import com.cctv.entity.StaffEntity;
import com.cctv.enum_status.OtpPurpose;
import com.cctv.exceptions.ResourceNotFoundException;
import com.cctv.exceptions.TooManyRequestsException;
import com.cctv.repository.AdminRepository;
import com.cctv.repository.OtpRepository;
import com.cctv.repository.StaffRepository;
import com.cctv.service.EmailService;
import com.cctv.service.OtpService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class OtpServiceImpl implements OtpService {

    private static final Logger logger = LoggerFactory.getLogger(OtpServiceImpl.class);

    private final StaffRepository staffRepository;
    private final AdminRepository adminRepository;
    private final OtpRepository otpRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    public OtpServiceImpl(StaffRepository staffRepository,
                          AdminRepository adminRepository,
                          OtpRepository otpRepository,
                          PasswordEncoder passwordEncoder,
                          EmailService emailService) {
        this.staffRepository = staffRepository;
        this.adminRepository = adminRepository;
        this.otpRepository = otpRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    @Scheduled(fixedRate = 300000) // Every 5 minutes
    @Transactional
    public void cleanupExpiredOtps() {
        otpRepository.deleteExpiredOtps(LocalDateTime.now());
        logger.debug("Expired OTPs cleaned up");
    }

    @Override
    @Transactional
    public void sendOtpEmail(String email) {
        logger.info("Sending OTP to email: {}", email);

        // Validate email - check in staff first, then admin
        StaffEntity staffEntity = null;
        AdminEntity adminEntity = null;

        Optional<StaffEntity> staff = staffRepository.findByEmail(email);
        if (staff.isPresent()) {
            staffEntity = staff.get();
            logger.debug("Staff found with email: {}", email);
        } else {
            adminEntity = adminRepository.findByAdminEmail(email)
                    .orElseThrow(() -> new ResourceNotFoundException("No account found with email: " + email));
            logger.debug("Admin found with email: {}", email);
        }

        // Rate limit check
        otpRepository.findLatestByEmail(email).ifPresent(existing -> {
            if (existing.getCreatedAt().isAfter(LocalDateTime.now().minusSeconds(60))) {
                throw new TooManyRequestsException("Please wait 60 seconds before requesting another OTP.");
            }
        });

        // Generate and save OTP
        String rawOtp = persistOtp(email, staffEntity, adminEntity);

        // Send email
        emailService.sendOtpEmail(email, "Your OTP for Password Reset",
                "Your OTP is: " + rawOtp + ". Valid for 5 minutes.");
    }

    @Override
    @Transactional
    public void sendOtpMobile(String mobile) {
        logger.info("Sending OTP to mobile: {}", mobile);

        // Validate mobile - check in staff first, then admin
        StaffEntity staffEntity = null;
        AdminEntity adminEntity = null;

        Optional<StaffEntity> staff = staffRepository.findByMobile(mobile);
        if (staff.isPresent()) {
            staffEntity = staff.get();
            logger.debug("Staff found with mobile: {}", mobile);
        } else {
            adminEntity = adminRepository.findByAdminMobileNumber(mobile)
                    .orElseThrow(() -> new ResourceNotFoundException("No account found with mobile: " + mobile));
            logger.debug("Admin found with mobile: {}", mobile);
        }

        // Rate limit check
        otpRepository.findLatestByMobile(mobile).ifPresent(existing -> {
            if (existing.getCreatedAt().isAfter(LocalDateTime.now().minusSeconds(60))) {
                throw new TooManyRequestsException("Please wait 60 seconds before requesting another OTP.");
            }
        });

        // Generate and save OTP
        String rawOtp = persistOtpByMobile(mobile, staffEntity, adminEntity);

        // TODO: Send SMS via SMS gateway
        logger.info("OTP for mobile {}: {}", mobile, rawOtp);
        // In production, integrate with SMS service here
    }

    @Transactional
    public String persistOtp(String email, StaffEntity staff, AdminEntity admin) {
        otpRepository.deleteByEmail(email);
        String otp = String.format("%06d", new SecureRandom().nextInt(1000000));

        OtpEntity otpEntity = new OtpEntity(
                staff,
                admin,
                passwordEncoder.encode(otp),
                null,
                LocalDateTime.now().plusMinutes(5),
                email,
                OtpPurpose.PASSWORD_RESET
        );
        otpRepository.save(otpEntity);
        return otp;
    }

    @Transactional
    public String persistOtpByMobile(String mobile, StaffEntity staff, AdminEntity admin) {
        otpRepository.deleteByMobile(mobile);
        String otp = String.format("%06d", new SecureRandom().nextInt(1000000));

        OtpEntity otpEntity = new OtpEntity(
                staff,
                admin,
                passwordEncoder.encode(otp),
                mobile,
                LocalDateTime.now().plusMinutes(5),
                null,
                OtpPurpose.PASSWORD_RESET
        );
        otpRepository.save(otpEntity);
        return otp;
    }

    @Override
    @Transactional
    public boolean verifyOtp(String email, String rawOtp) {
        List<OtpEntity> validOtps = otpRepository.findValidEmailOtps(email, LocalDateTime.now());
        if (validOtps.isEmpty()) {
            logger.warn("No valid OTP found for email: {}", email);
            return false;
        }
        return otpMatches(validOtps, rawOtp);
    }

    @Override
    @Transactional
    public boolean verifyOtpByMobile(String mobile, String rawOtp) {
        List<OtpEntity> validOtps = otpRepository.findValidMobileOtps(mobile, LocalDateTime.now());
        if (validOtps.isEmpty()) {
            logger.warn("No valid OTP found for mobile: {}", mobile);
            return false;
        }
        return otpMatches(validOtps, rawOtp);
    }

    @Override
    @Transactional
    public boolean resetPassword(String email, String rawOtp, String newPassword) {
        List<OtpEntity> validOtps = otpRepository.findValidEmailOtps(email, LocalDateTime.now());
        if (validOtps.isEmpty() || !otpMatches(validOtps, rawOtp)) {
            logger.warn("Invalid OTP or no OTP found for email reset: {}", email);
            return false;
        }

        // Delete OTPs
        otpRepository.deleteAll(validOtps);

        // Update password
        String encoded = passwordEncoder.encode(newPassword);

        Optional<StaffEntity> staff = staffRepository.findByEmail(email);
        if (staff.isPresent()) {
            StaffEntity staffEntity = staff.get();
            staffEntity.setPassword(encoded);
            staffRepository.save(staffEntity);
            logger.info("Password reset successful for staff: {}", email);
            return true;
        } else {
            AdminEntity admin = adminRepository.findByAdminEmail(email)
                    .orElseThrow(() -> new ResourceNotFoundException("No account found with email: " + email));
            admin.setAdminPassword(encoded);
            adminRepository.save(admin);
            logger.info("Password reset successful for admin: {}", email);
            return true;
        }
    }

    @Override
    @Transactional
    public boolean resetPasswordByMobile(String mobile, String rawOtp, String newPassword) {
        List<OtpEntity> validOtps = otpRepository.findValidMobileOtps(mobile, LocalDateTime.now());
        if (validOtps.isEmpty() || !otpMatches(validOtps, rawOtp)) {
            logger.warn("Invalid OTP or no OTP found for mobile reset: {}", mobile);
            return false;
        }

        // Delete OTPs
        otpRepository.deleteAll(validOtps);

        // Update password
        String encoded = passwordEncoder.encode(newPassword);

        Optional<StaffEntity> staff = staffRepository.findByMobile(mobile);
        if (staff.isPresent()) {
            StaffEntity staffEntity = staff.get();
            staffEntity.setPassword(encoded);
            staffRepository.save(staffEntity);
            logger.info("Password reset successful for staff with mobile: {}", mobile);
            return true;
        } else {
            AdminEntity admin = adminRepository.findByAdminMobileNumber(mobile)
                    .orElseThrow(() -> new ResourceNotFoundException("No account found with mobile: " + mobile));
            admin.setAdminPassword(encoded);
            adminRepository.save(admin);
            logger.info("Password reset successful for admin with mobile: {}", mobile);
            return true;
        }
    }

    private boolean otpMatches(List<OtpEntity> otps, String rawOtp) {
        return otps.stream()
                .anyMatch(otp -> passwordEncoder.matches(rawOtp, otp.getOtpCode()));
    }
}