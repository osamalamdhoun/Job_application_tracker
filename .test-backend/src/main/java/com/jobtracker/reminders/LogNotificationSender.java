package com.jobtracker.reminders;
import java.util.UUID;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
@Component @ConditionalOnProperty(name="app.notifications.sender", havingValue="log", matchIfMissing=true)
public class LogNotificationSender implements NotificationSender {
 public void send(UUID id,String recipient,String subject,String message) { LoggerFactory.getLogger(getClass()).info("Notification {} to {}: {} - {}",id,recipient,subject,message); }
}
