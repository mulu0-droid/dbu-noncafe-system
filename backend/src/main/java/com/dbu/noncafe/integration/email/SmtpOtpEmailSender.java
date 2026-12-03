package com.dbu.noncafe.integration.email;

import com.dbu.noncafe.common.EmailDeliveryException;
import com.dbu.noncafe.config.AppProperties;
import java.time.Duration;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** Email delivery via SMTP: Mailpit in demos (nothing leaves your machine), the university SMTP server in production. */
@Component
public class SmtpOtpEmailSender implements OtpEmailSender {
    private final JavaMailSender mailSender;
    private final String from;

    public SmtpOtpEmailSender(JavaMailSender mailSender, AppProperties props) {
        this.mailSender = mailSender;
        this.from = props.email().from();
    }

    @Override
    public void sendOtp(String toEmail, String code, Duration validFor) {
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setFrom(from);
        msg.setTo(toEmail);
        msg.setSubject("DBU Non-Cafe Registration: your verification code");
        String requested = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC'")
                .withZone(java.time.ZoneOffset.UTC).format(java.time.Instant.now());
        msg.setText("Your verification code is " + code + ".\n\n"
                + "Requested at " + requested + ". It is valid for " + validFor.toMinutes() + " minutes and can be used once.\n"
                + "If you asked for more than one code, ONLY THE NEWEST code works. Older emails no longer work.\n\n"
                + "If you did not request this code, ignore this message and do not share the code with anyone.");
        try {
            mailSender.send(msg);
        } catch (MailException e) {
            throw new EmailDeliveryException("SMTP delivery failed", e);
        }
    }
}
