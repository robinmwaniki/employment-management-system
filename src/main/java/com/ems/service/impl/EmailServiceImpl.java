package com.ems.service.impl;

import com.ems.service.interfaces.EmailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class EmailServiceImpl implements EmailService {

    private final JavaMailSender mailSender;
    private final String mailUsername;

    public EmailServiceImpl(
            JavaMailSender mailSender,
            @Value("${spring.mail.username:}") String mailUsername) {
        this.mailSender = mailSender;
        this.mailUsername = mailUsername;
    }

    /**
     * Sends a plain-text notification. Email is deliberately best-effort:
     * missing SMTP configuration or a provider outage must not undo the
     * business operation that triggered the notification.
     */
    @Override
    public void sendEmail(String to, String subject, String body) {
        if (mailUsername == null || mailUsername.isBlank()) {
            log.warn("Mail is not configured; skipping email '{}'", subject);
            return;
        }

        if (to == null || to.isBlank()) {
            log.warn("No recipient address; skipping email '{}'", subject);
            return;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailUsername);
        message.setTo(to.trim());
        message.setSubject(subject);
        message.setText(body);

        try {
            mailSender.send(message);
        } catch (MailException ex) {
            // Do not log provider exception text: it can contain recipient or
            // transport details. A failed notification must not break HR actions.
            log.error("Could not send email '{}'; SMTP delivery failed", subject);
        }
    }
}
