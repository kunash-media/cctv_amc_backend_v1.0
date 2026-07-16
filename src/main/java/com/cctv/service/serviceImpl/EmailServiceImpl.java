package com.cctv.service.serviceImpl;

import com.cctv.service.EmailService;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class EmailServiceImpl implements EmailService {

    private static final Logger logger = LoggerFactory.getLogger(EmailServiceImpl.class);

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String fromEmail;

    public EmailServiceImpl(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @Override
    public void sendOtpEmail(String toEmail, String subject, String message) {
        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true);

            helper.setFrom(fromEmail);
            helper.setTo(toEmail);
            helper.setSubject(subject);

            // Extract OTP from message
            String otp = message.replace("Your OTP is: ", "").replace(". Valid for 5 minutes.", "");

            // Build email with logo
            String htmlContent = buildOtpEmailTemplate(otp);
            helper.setText(htmlContent, true);

            // Add logo as inline attachment
            addLogoIfExists(helper);

            mailSender.send(mimeMessage);
            logger.info("OTP email sent successfully to: {}", toEmail);
        } catch (MessagingException e) {
            logger.error("Failed to send OTP email to {}: {}", toEmail, e.getMessage());
            throw new RuntimeException("Failed to send email: " + e.getMessage());
        }
    }

    /**
     * Add logo as inline attachment if it exists
     */
    private void addLogoIfExists(MimeMessageHelper helper) {
        try {
            // Try to load logo from resources/static/Images/logo.png
            ClassPathResource logoResource = new ClassPathResource("static/Images/logo.png");

            if (logoResource.exists() && logoResource.isReadable()) {
                helper.addInline("companyLogo", logoResource);
                logger.info("Akansha Enterprises logo added successfully to email");
            } else {
                logger.warn("Logo file not found at: static/Images/logo.png - Email will be sent without logo");
                // Try alternative path
                try {
                    ClassPathResource altLogo = new ClassPathResource("static/images/logo.png");
                    if (altLogo.exists() && altLogo.isReadable()) {
                        helper.addInline("companyLogo", altLogo);
                        logger.info("Akansha Enterprises logo found at alternate path");
                    }
                } catch (Exception e2) {
                    logger.warn("Alternate logo path also not found");
                }
            }
        } catch (Exception e) {
            logger.warn("Could not add logo to email: {} - Email will be sent without logo", e.getMessage());
        }
    }

    private String buildOtpEmailTemplate(String otp) {
        return """
                <!DOCTYPE html>
                <html>
                <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <title>OTP Verification - Akansha Enterprises</title>
                <style>
                    body {
                        margin: 0;
                        padding: 0;
                        font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif;
                        background-color: #f8f5f0;
                    }
                    .container {
                        max-width: 580px;
                        margin: 30px auto;
                        background-color: #ffffff;
                        border-radius: 16px;
                        overflow: hidden;
                        box-shadow: 0 8px 30px rgba(0,0,0,0.12);
                    }
                    .header {
                        text-align: center;
                        padding: 35px 30px 25px 30px;
                        background: linear-gradient(135deg, #1a1a2e 0%, #16213e 50%, #0f3460 100%);
                    }
                    .logo-container {
                        margin-bottom: 15px;
                    }
                    .logo {
                        max-width: 160px;
                        height: auto;
                        display: block;
                        margin: 0 auto;
                    }
                    .company-name {
                        font-size: 28px;
                        font-weight: 700;
                        color: #e8c84c;
                        letter-spacing: 2px;
                        margin-top: 8px;
                    }
                    .company-tagline {
                        font-size: 13px;
                        color: #b8b8c8;
                        letter-spacing: 4px;
                        margin-top: 4px;
                    }
                    .title {
                        font-size: 22px;
                        font-weight: 600;
                        color: #ffffff;
                        margin: 15px 0 5px 0;
                    }
                    .title-underline {
                        width: 60px;
                        height: 3px;
                        background: #e8c84c;
                        margin: 10px auto 0 auto;
                        border-radius: 2px;
                    }
                    .content {
                        padding: 30px 35px 20px 35px;
                    }
                    .greeting {
                        color: #333333;
                        font-size: 16px;
                        line-height: 1.7;
                        margin-bottom: 20px;
                    }
                    .greeting strong {
                        color: #1a1a2e;
                    }
                    .otp-box {
                        text-align: center;
                        margin: 25px 0 30px 0;
                        background: #f8f5f0;
                        border-radius: 12px;
                        padding: 25px 20px;
                        border: 2px dashed #e8c84c;
                    }
                    .otp-label {
                        font-size: 13px;
                        color: #888;
                        text-transform: uppercase;
                        letter-spacing: 2px;
                        margin-bottom: 8px;
                    }
                    .otp-code {
                        font-size: 38px;
                        font-weight: 700;
                        color: #1a1a2e;
                        letter-spacing: 12px;
                        font-family: 'Courier New', monospace;
                        background: #ffffff;
                        padding: 15px 20px;
                        border-radius: 8px;
                        display: inline-block;
                        border: 1px solid #e0d5c0;
                        min-width: 200px;
                    }
                    .info-section {
                        margin: 25px 0;
                        padding: 20px;
                        background: #f8f5f0;
                        border-radius: 10px;
                        border-left: 4px solid #e8c84c;
                    }
                    .info-section p {
                        margin: 6px 0;
                        font-size: 14px;
                        color: #444;
                        line-height: 1.6;
                    }
                    .info-section strong {
                        color: #1a1a2e;
                    }
                    .warning {
                        color: #c0392b;
                        font-size: 13px;
                        margin-top: 8px;
                    }
                    .footer {
                        padding: 20px 30px;
                        text-align: center;
                        background: #1a1a2e;
                        color: #b8b8c8;
                        font-size: 12px;
                    }
                    .footer-divider {
                        width: 40px;
                        height: 2px;
                        background: #e8c84c;
                        margin: 0 auto 12px auto;
                    }
                    .footer p {
                        margin: 4px 0;
                    }
                    .footer .brand {
                        color: #e8c84c;
                        font-weight: 600;
                        letter-spacing: 1px;
                    }
                    @media (max-width: 600px) {
                        .container { margin: 10px; border-radius: 10px; }
                        .content { padding: 20px; }
                        .otp-code { font-size: 28px; letter-spacing: 8px; padding: 12px 16px; }
                        .company-name { font-size: 22px; }
                    }
                </style>
                </head>
                <body>
                <div class="container">
                    <!-- HEADER -->
                    <div class="header">
                        <div class="logo-container">
                            <img src="cid:companyLogo" alt="Akansha Enterprises" class="logo" onerror="this.style.display='none';document.getElementById('fallbackName').style.display='block';">
                            <div id="fallbackName" style="display:none;">
                                <div class="company-name">AKANSHA ENTERPRISES</div>
                            </div>
                        </div>
                        <div class="company-name">AKANSHA ENTERPRISES</div>
                        <div class="company-tagline">TRUST • QUALITY • EXCELLENCE</div>
                        <div class="title">OTP Verification</div>
                        <div class="title-underline"></div>
                    </div>
                    
                    <!-- CONTENT -->
                    <div class="content">
                        <div class="greeting">
                            <strong>Hello,</strong>
                            <p style="margin-top:8px;">You have requested a One-Time Password (OTP) for verification. Please use the code below to complete your action.</p>
                        </div>
                        
                        <div class="otp-box">
                            <div class="otp-label">Your OTP Code</div>
                            <div class="otp-code">"" + otp + "</div>
                        </div>
                        
                        <div class="info-section">
                            <p><strong>📌 Important Information</strong></p>
                            <p>• This OTP is valid for <strong>5 minutes</strong> only</p>
                            <p>• Please do not share this code with anyone</p>
                            <p>• If you didn't request this OTP, please ignore this email</p>
                            <p class="warning">⚠️ For security reasons, never share your OTP with anyone.</p>
                        </div>
                    </div>
                    
                    <!-- FOOTER -->
                    <div class="footer">
                        <div class="footer-divider"></div>
                        <p><span class="brand">Akansha Enterprises</span></p>
                        <p>Security • Integrity • Trust</p>
                        <p style="margin-top:8px; font-size:11px; color:#888;">
                            This is an automated email, please do not reply.
                        </p>
                        <p style="font-size:10px; color:#666; margin-top:6px;">
                            © 2026 Akansha Enterprises. All rights reserved.
                        </p>
                    </div>
                </div>
                </body>
                </html>
                """;
    }
}