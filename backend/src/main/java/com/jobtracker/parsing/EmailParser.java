package com.jobtracker.parsing;
import com.jobtracker.domain.ApplicationStatus;
import java.time.Instant;
import java.util.UUID;
public interface EmailParser {
    record Email(String subject, String from, String body) {}
    record Suggestion(String detectedType, String company, String title, ApplicationStatus suggestedStatus, Instant interviewAt, String interviewLink, double confidence, UUID matchedApplicationId) {}
    Suggestion parse(Email email);
}
