package com.cctv.service;


public interface OtpService {

    void sendOtpEmail(String email);

    void sendOtpMobile(String mobile);

    boolean verifyOtp(String email, String rawOtp);

    boolean verifyOtpByMobile(String mobile, String rawOtp);

    boolean resetPassword(String email, String rawOtp, String newPassword);

    boolean resetPasswordByMobile(String mobile, String rawOtp, String newPassword);
}