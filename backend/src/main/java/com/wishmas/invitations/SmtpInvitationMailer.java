package com.wishmas.invitations;

import com.wishmas.config.AuthProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

/** SMTP delivery through the existing Spring Mail configuration (Mailpit in development). */
@Component
class SmtpInvitationMailer implements InvitationMailer {

    private final JavaMailSender mailSender;
    private final AuthProperties properties;

    SmtpInvitationMailer(JavaMailSender mailSender, AuthProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    @Override
    public void send(InvitationMessage message) {
        InvitationEmailTemplate.Rendered mail = InvitationEmailTemplate.render(message);
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, true, "UTF-8");
            helper.setFrom(properties.mailFrom());
            helper.setTo(message.toEmail());
            helper.setSubject(mail.subject());
            helper.setText(mail.text(), mail.html());
            mailSender.send(mime);
        } catch (MessagingException ex) {
            throw new MailPreparationException(ex);
        }
    }
}
