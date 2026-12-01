package com.jobtracker.reminders;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
@Component @ConditionalOnProperty(name="app.notifications.sender",havingValue="email")
public class EmailNotificationSender implements NotificationSender {
 private final JavaMailSender mail; private final String from;
 public EmailNotificationSender(JavaMailSender mail,@Value("${app.notifications.from}") String from) { this.mail=mail; this.from=from; }
 public void send(UUID id,String recipient,String subject,String body) { SimpleMailMessage m=new SimpleMailMessage(); m.setFrom(from); m.setTo(recipient); m.setSubject(subject); m.setText(body); mail.send(m); }
}
