package com.jobtracker.reminders;
import java.util.UUID;
public interface NotificationSender { void send(UUID id, String recipient, String subject, String message); }
