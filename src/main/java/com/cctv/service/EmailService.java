package com.cctv.service;


public interface EmailService {

    void sendOtpEmail(String toEmail, String subject, String message);
}