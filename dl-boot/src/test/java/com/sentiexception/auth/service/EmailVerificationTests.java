package com.sentiexception.auth.service;

import com.sentiexception.auth.config.EmailCodeProperties;
import com.sentiexception.auth.domain.dto.ForgotPasswordDTO;
import com.sentiexception.auth.domain.dto.ResetPasswordDTO;
import com.sentiexception.auth.domain.enums.EmailCodeScene;
import com.sentiexception.auth.domain.model.EmailCodeTarget;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.infrastructure.email.HtmlEmailSender;
import com.sentiexception.system.service.AccountQueryService;
import jakarta.mail.internet.MimeMessage;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EmailVerificationTests {
    private final EmailCodeProperties settings = new EmailCodeProperties(UUID.randomUUID().toString(), 300, 60, 5, 10, 30);
    private final EmailCodeTarget target = new EmailCodeTarget(EmailCodeScene.REGISTER, 1, 2, 0, " Alice@Example.org ");

    @Test
    void rejectsInvalidRecipientsAndMissingSecret() {
        for (String email : new String[]{"abc", "a@b.com,b@c.com", "User <a@example.org>", "a@b.com\r\nBcc:x@y.com"}) {
            assertThrows(BizException.class, () -> new EmailCodeTarget(EmailCodeScene.REGISTER, 1, 2, 0, email));
        }
        var disabled = new EmailCodeProperties("", 300, 60, 5, 10, 30);
        var service = new EmailVerificationService(mock(), mock(), disabled);
        assertEquals(BizCode.EMAIL_CODE_UNAVAILABLE,
                assertThrows(BizException.class, () -> service.send(target, "127.0.0.1")).getBizCode());
    }

    @Test
    void disabledRecoveryDoesNotLookUpAccounts() {
        var disabled = new EmailCodeProperties("", 300, 60, 5, 10, 30);
        var service = new EmailVerificationService(mock(), mock(), disabled);
        var accounts = mock(AccountQueryService.class);
        var recovery = new PasswordRecoveryService(accounts, mock(), service, mock(), Runnable::run);
        var request = new ForgotPasswordDTO(1L, "student", target.email());
        var reset = new ResetPasswordDTO(1L, "student", target.email(), "123456", "New-Password-123");
        assertEquals(BizCode.EMAIL_CODE_UNAVAILABLE, assertThrows(BizException.class,
                () -> recovery.requestCode(request, "127.0.0.1")).getBizCode());
        assertEquals(BizCode.EMAIL_CODE_UNAVAILABLE, assertThrows(BizException.class,
                () -> recovery.reset(reset, "127.0.0.1")).getBizCode());
        verifyNoInteractions(accounts);
    }

    @Test
    void createsUtf8HtmlForAllScenesWithoutSendingMail() throws Exception {
        JavaMailSender smtp = mock();
        ObjectProvider<JavaMailSender> provider = mock();
        when(provider.getIfAvailable()).thenReturn(smtp);
        var mailer = new EmailCodeMailer(new HtmlEmailSender(provider, "test@example.org", "smtp.example.org", true, false));
        for (var scene : EmailCodeScene.values()) {
            MimeMessage message = new JavaMailSenderImpl().createMimeMessage();
            when(smtp.createMimeMessage()).thenReturn(message);
            mailer.send(new EmailCodeTarget(scene, 1, 2, 0, target.email()), "012345", 300);
            verify(smtp).send(message);
            message.saveChanges();
            assertTrue(message.isMimeType("text/html"));
            assertEquals("alice@example.org", message.getAllRecipients()[0].toString());
            assertTrue(message.getSubject().contains(scene.getLabel()));
            String html = message.getContent().toString();
            assertTrue(html.contains("012345") && html.contains("5 分钟") && html.contains(scene.getLabel()));
            assertFalse(html.contains("{{"));
        }
    }

    @Test
    void cancelsOnlyOwnReservationOnFailureAndBlocksThrottledMail() {
        EmailCodeStore store = mock();
        EmailCodeMailer mailer = mock();
        var service = new EmailVerificationService(store, mailer, settings);
        when(store.reserve(eq(target), anyString(), matches("[0-9]{6}"), anyString())).thenReturn(true, false);
        doThrow(new MailSendException("test")).when(mailer).send(eq(target), anyString(), eq(300));
        assertEquals(BizCode.EMAIL_CODE_UNAVAILABLE,
                assertThrows(BizException.class, () -> service.send(target, "127.0.0.1")).getBizCode());
        var id = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(store).reserve(eq(target), anyString(), anyString(), id.capture());
        verify(store).cancel(target, id.getValue());
        assertEquals(BizCode.EMAIL_CODE_LIMITED,
                assertThrows(BizException.class, () -> service.send(target, "127.0.0.1")).getBizCode());
        verify(mailer, times(1)).send(eq(target), anyString(), eq(300));
    }
}
