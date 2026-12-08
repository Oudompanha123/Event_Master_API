package com.example.eventmaster.service.impl;


import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailingServiceImpl {
    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;
    private final GmailApiSender gmailApiSender;

    // How mail leaves the app: "smtp" (default, JavaMailSender) or "gmail-api" (HTTPS, for hosts that
    // block SMTP ports, such as Render's free plan).
    @Value("${app.mail.provider:smtp}")
    private String provider;

    // Sender address. Defaults to the SMTP login, which is right for Gmail; relays such as Brevo log
    // in with a generated name, so set MAIL_FROM to a sender verified with them.
    @Value("${app.mail.from:${spring.mail.username}}")
    private String fromMail;

    // Local-dev escape hatch: when SMTP is unreachable, log instead of failing the request.
    @Value("${app.mail.fail-open:false}")
    private boolean failOpen;

    private void send(MimeMessage message, String to, String logDetail) throws MessagingException {
        try {
            if ("gmail-api".equalsIgnoreCase(provider.trim())) {
                gmailApiSender.send(message);
            } else {
                mailSender.send(message);
            }
        } catch (MailException e) {
            if (!failOpen) throw e;
            log.warn("Mail to {} NOT sent ({}). app.mail.fail-open=true, continuing. {}", to, e.getMessage(), logDetail);
        }
    }

    /** OTP for verifying a new account (sign-up and its resend). */
    @Async
    public void sendMail(String email, String otp) throws MessagingException {
        sendOtpMail(email, otp, false);
    }

    /** OTP for resetting a forgotten password. */
    @Async
    public void sendPasswordResetMail(String email, String otp) throws MessagingException {
        sendOtpMail(email, otp, true);
    }

    private void sendOtpMail(String email, String otp, boolean reset) throws MessagingException {
        Context context = new Context();
        context.setVariable("content", otp);
        context.setVariable("reset", reset);
        String processedString = templateEngine.process("template", context);
        MimeMessage mimeMessage = mailSender.createMimeMessage();
        MimeMessageHelper mimeMessageHelper = new MimeMessageHelper(mimeMessage, true);
        mimeMessageHelper.setSubject(reset ? "Reset your EventMaster password" : "Registered please verify with OTP.");
        mimeMessageHelper.setText(processedString, true);
        ClassPathResource image = new ClassPathResource("images/logo.png");
        mimeMessageHelper.addInline("logo", image);
        mimeMessageHelper.setFrom(fromMail);
        mimeMessageHelper.setTo(email);
        send(mimeMessage, email, "OTP = " + otp);
    }

    @Async
    public void approveMail(String email) throws MessagingException {
        Context context = new Context();
        String processedString = templateEngine.process("approve", context);
        MimeMessage mimeMessage = mailSender.createMimeMessage();
        MimeMessageHelper mimeMessageHelper = new MimeMessageHelper(mimeMessage, true);
        mimeMessageHelper.setSubject("Approve From Admin.");
        mimeMessageHelper.setText(processedString, true);
        ClassPathResource image = new ClassPathResource("images/logo.png");
        mimeMessageHelper.addInline("logo", image);
        mimeMessageHelper.setFrom(fromMail);
        mimeMessageHelper.setTo(email);
        send(mimeMessage, email, "(approval notice)");
    }
}
