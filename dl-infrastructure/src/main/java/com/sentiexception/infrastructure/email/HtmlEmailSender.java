package com.sentiexception.infrastructure.email;

import jakarta.mail.MessagingException;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

@Component
public class HtmlEmailSender {
    private final ObjectProvider<JavaMailSender> senders;
    private final String from;
    private final boolean configured;

    public HtmlEmailSender(ObjectProvider<JavaMailSender> senders, @Value("${dl.mail.from:}") String from,
                           @Value("${spring.mail.host:}") String host,
                           @Value("${spring.mail.properties.mail.smtp.ssl.enable:true}") boolean ssl,
                           @Value("${spring.mail.properties.mail.smtp.starttls.required:false}") boolean startTls) {
        this.senders = senders;
        this.from = from;
        this.configured = !host.isBlank() && !from.isBlank() && (ssl != startTls);
    }

    public void send(String recipient, String subject, String html) {
        var sender = senders.getIfAvailable();
        if (sender == null || !configured) {
            throw new MailPreparationException("未配置发信服务");
        }
        try {
            var message = sender.createMimeMessage();
            var helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
            helper.setValidateAddresses(true);
            helper.setFrom(from);
            helper.setTo(recipient);
            helper.setSubject(subject);
            helper.setText(html, true);
            sender.send(message);
        } catch (MessagingException ex) {
            throw new MailPreparationException(ex);
        }
    }
}
