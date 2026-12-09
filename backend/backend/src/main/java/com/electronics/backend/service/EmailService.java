package com.electronics.backend.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.InternetAddress;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;

@Service
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${app.mail.from}")
    private String fromEmail;

    @Value("${app.mail.from-name}")
    private String fromName;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendVerificationEmail(
            String recipientEmail,
            String recipientName,
            String rawToken
    ) {

        String emailContent = buildVerificationEmailContent(
                recipientName,
                rawToken
        );

        sendHtmlEmail(
                recipientEmail,
                "Verify Your Electronics Platform Account",
                emailContent
        );
    }

    public void sendHtmlEmail(
            String recipientEmail,
            String subject,
            String htmlContent
    ) {

        try {

            MimeMessage message = mailSender.createMimeMessage();

            MimeMessageHelper helper = new MimeMessageHelper(
                    message,
                    false,
                    StandardCharsets.UTF_8.name()
            );

            helper.setFrom(
                    new InternetAddress(fromEmail, fromName, "UTF-8")
            );

            helper.setTo(recipientEmail);
            helper.setSubject(subject);
            helper.setText(htmlContent, true);

            mailSender.send(message);

        } catch (UnsupportedEncodingException exception) {

            throw new IllegalStateException(
                    "Invalid sender name encoding",
                    exception
            );

        } catch (MessagingException exception) {

            throw new IllegalStateException(
                    "Failed to create email message",
                    exception
            );

        } catch (MailException exception) {

            throw new IllegalStateException(
                    "Email provider failed to send email",
                    exception
            );
        }
    }

    public String buildEmailVerificationOtpContent(
            String recipientName,
            String otp
    ) {

        String safeName = HtmlUtils.htmlEscape(
                recipientName == null ? "" : recipientName
        );

        String safeOtp = HtmlUtils.htmlEscape(
                otp == null ? "" : otp
        );

        return """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <title>Email Verification</title>
                </head>
                <body style="margin:0;padding:24px;background:#f4f6f8;font-family:Arial,sans-serif;">
                    <div style="max-width:520px;margin:auto;background:#ffffff;
                                padding:32px;border-radius:12px;">

                        <h2 style="color:#172033;">
                            Verify your email address
                        </h2>

                        <p>Hello %s,</p>

                        <p>
                            Use this verification code to activate your account:
                        </p>

                        <div style="margin:28px 0;padding:18px;text-align:center;
                                    background:#f1f5f9;border-radius:8px;">

                            <span style="font-size:32px;font-weight:bold;
                                         letter-spacing:10px;color:#172033;">
                                %s
                            </span>

                        </div>

                        <p>
                            This code expires in <strong>5 minutes</strong>.
                        </p>

                        <p>
                            If you did not create this account,
                            you can ignore this email.
                        </p>

                        <p style="margin-top:32px;color:#64748b;font-size:12px;">
                            Never share this verification code with anyone.
                        </p>

                    </div>
                </body>
                </html>
                """.formatted(safeName, safeOtp);
    }

    /**
     * Legacy verification-link builder retained for compatibility.
     * New registrations use OTP verification instead.
     */
    public String buildVerificationEmailContent(
            String recipientName,
            String rawToken
    ) {

        String safeName = HtmlUtils.htmlEscape(
                recipientName == null ? "" : recipientName
        );

        String verificationLink =
                frontendUrl + "/verify-email?token=" + rawToken;

        return """
                <!DOCTYPE html>
                <html>
                <body>
                    <h2>Welcome to Electronics Platform!</h2>

                    <p>Hello %s,</p>

                    <p>
                        Thank you for creating an account.
                        Please verify your email address.
                    </p>

                    <p>
                        <a href="%s">Verify Email Address</a>
                    </p>

                    <p>This verification link expires after 24 hours.</p>

                    <p>
                        If you did not create this account,
                        you can ignore this email.
                    </p>
                </body>
                </html>
                """.formatted(safeName, verificationLink);
    }

    public String buildPasswordResetEmailContent(
            String recipientName,
            String rawToken
    ) {

        String safeName = HtmlUtils.htmlEscape(
                recipientName == null ? "" : recipientName
        );

        String resetUrl = frontendUrl
                + "/reset-password?token="
                + rawToken;

        return """
                <h2>Password Reset Request</h2>
                <p>Hello %s,</p>
                <p>We received a request to reset your password.</p>
                <p>
                    <a href="%s">Reset Your Password</a>
                </p>
                <p>This link expires in 15 minutes.</p>
                <p>If you did not request this, please ignore this email.</p>
                """.formatted(safeName, resetUrl);
    }
}