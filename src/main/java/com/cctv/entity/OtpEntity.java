package com.cctv.entity;


import com.cctv.enum_status.OtpPurpose;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "otp_table")
public class OtpEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "staff_id")
    private StaffEntity staff;

    @ManyToOne
    @JoinColumn(name = "admin_id")
    private AdminEntity admin;

    @Column(name = "otp_code", nullable = false)
    private String otpCode;

    @Column(name = "mobile_number")
    private String mobile;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "is_used", nullable = false)
    private boolean isUsed = false;

    @Column(name = "email")
    private String email;

    @Column(name = "purpose")
    @Enumerated(EnumType.STRING)
    private OtpPurpose purpose;

    public OtpEntity() {}

    public OtpEntity(StaffEntity staff, AdminEntity admin, String otpCode, String mobile,
                     LocalDateTime expiresAt, String email, OtpPurpose purpose) {
        this.staff = staff;
        this.admin = admin;
        this.otpCode = otpCode;
        this.mobile = mobile;
        this.expiresAt = expiresAt;
        this.email = email;
        this.purpose = purpose;
        this.createdAt = LocalDateTime.now();
        this.isUsed = false;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public StaffEntity getStaff() { return staff; }
    public void setStaff(StaffEntity staff) { this.staff = staff; }

    public AdminEntity getAdmin() { return admin; }
    public void setAdmin(AdminEntity admin) { this.admin = admin; }

    public String getOtpCode() { return otpCode; }
    public void setOtpCode(String otpCode) { this.otpCode = otpCode; }

    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }

    public boolean isUsed() { return isUsed; }
    public void setUsed(boolean used) { isUsed = used; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public OtpPurpose getPurpose() { return purpose; }
    public void setPurpose(OtpPurpose purpose) { this.purpose = purpose; }
}