package com.cctv.repository;


import com.cctv.entity.OtpEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface OtpRepository extends JpaRepository<OtpEntity, Long> {

    @Modifying
    @Query("DELETE FROM OtpEntity o WHERE o.expiresAt < :currentTime")
    void deleteExpiredOtps(@Param("currentTime") LocalDateTime currentTime);

    @Query("SELECT o FROM OtpEntity o WHERE o.email = :email AND o.expiresAt > :now AND o.isUsed = false ORDER BY o.createdAt DESC")
    List<OtpEntity> findValidEmailOtps(@Param("email") String email, @Param("now") LocalDateTime now);

    @Query("SELECT o FROM OtpEntity o WHERE o.mobile = :mobile AND o.expiresAt > :now AND o.isUsed = false ORDER BY o.createdAt DESC")
    List<OtpEntity> findValidMobileOtps(@Param("mobile") String mobile, @Param("now") LocalDateTime now);

    @Modifying
    @Query("DELETE FROM OtpEntity o WHERE o.email = :email")
    void deleteByEmail(@Param("email") String email);

    @Modifying
    @Query("DELETE FROM OtpEntity o WHERE o.mobile = :mobile")
    void deleteByMobile(@Param("mobile") String mobile);

    @Modifying
    @Query("DELETE FROM OtpEntity o WHERE o.staff.id = :staffId")
    void deleteByStaffId(@Param("staffId") Long staffId);

    @Modifying
    @Query("DELETE FROM OtpEntity o WHERE o.admin.id = :adminId")
    void deleteByAdminId(@Param("adminId") Long adminId);

    @Query("SELECT o FROM OtpEntity o WHERE o.email = :email ORDER BY o.createdAt DESC LIMIT 1")
    Optional<OtpEntity> findLatestByEmail(@Param("email") String email);

    @Query("SELECT o FROM OtpEntity o WHERE o.mobile = :mobile ORDER BY o.createdAt DESC LIMIT 1")
    Optional<OtpEntity> findLatestByMobile(@Param("mobile") String mobile);
}