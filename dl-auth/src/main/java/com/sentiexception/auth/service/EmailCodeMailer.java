package com.sentiexception.auth.service;

import com.sentiexception.auth.domain.model.EmailCodeTarget;
import com.sentiexception.infrastructure.email.HtmlEmailSender;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class EmailCodeMailer {
    private final HtmlEmailSender sender;
    private final String template;

    public EmailCodeMailer(HtmlEmailSender sender) throws IOException {
        this.sender = sender;
        template = new ClassPathResource("mail/email-code.html").getContentAsString(StandardCharsets.UTF_8);
    }

    void send(EmailCodeTarget target, String code, int seconds) {
        var label = target.scene().getLabel();
        var lifetime = seconds % 60 == 0 ? seconds / 60 + " 分钟" : seconds + " 秒";
        sender.send(target.email(), "【Deep Learning】" + label + "验证码",
                template.replace("{{action}}", label).replace("{{code}}", code).replace("{{ttl}}", lifetime));
    }
}
