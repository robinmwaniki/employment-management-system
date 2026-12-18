package com.ems.notification.unit;

import com.ems.service.impl.EmailServiceImpl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class EmailServiceImplTest {

    @Mock
    private JavaMailSender mailSender;

    @Test
    void sendsMessageUsingConfiguredGmailAddressAsSender() {
        EmailServiceImpl service = new EmailServiceImpl(mailSender, "ems@example.com");

        service.sendEmail("employee@example.com", "Leave approved", "Your leave was approved.");

        ArgumentCaptor<SimpleMailMessage> messageCaptor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(messageCaptor.capture());

        SimpleMailMessage message = messageCaptor.getValue();
        assertEquals("ems@example.com", message.getFrom());
        assertEquals("employee@example.com", message.getTo()[0]);
        assertEquals("Leave approved", message.getSubject());
        assertEquals("Your leave was approved.", message.getText());
    }

    @Test
    void skipsSendingWhenSmtpUsernameIsNotConfigured() {
        EmailServiceImpl service = new EmailServiceImpl(mailSender, " ");

        service.sendEmail("employee@example.com", "Notice", "Body");

        verifyNoInteractions(mailSender);
    }

    @Test
    void skipsSendingWhenRecipientIsMissing() {
        EmailServiceImpl service = new EmailServiceImpl(mailSender, "ems@example.com");

        service.sendEmail(" ", "Notice", "Body");

        verifyNoInteractions(mailSender);
    }

    @Test
    void smtpFailureDoesNotEscapeIntoBusinessOperation() {
        EmailServiceImpl service = new EmailServiceImpl(mailSender, "ems@example.com");
        doThrow(new MailSendException("SMTP unavailable"))
                .when(mailSender).send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));

        service.sendEmail("employee@example.com", "Notice", "Body");

        verify(mailSender).send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));
    }
}
