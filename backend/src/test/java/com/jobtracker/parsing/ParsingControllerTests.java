package com.jobtracker.parsing;

import com.jobtracker.auth.CurrentUser;
import com.jobtracker.domain.*;
import com.jobtracker.repository.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ParsingControllerTests {
    private final CurrentUser current=mock(CurrentUser.class);
    private final JobApplicationRepository applications=mock(JobApplicationRepository.class);
    private final ReminderRepository reminders=mock(ReminderRepository.class);
    private final Instant now=Instant.parse("2027-01-01T00:00:00Z"), interview=Instant.parse("2027-05-12T14:30:00Z");
    private final UUID userId=UUID.randomUUID(), applicationId=UUID.randomUUID(), reminderId=UUID.randomUUID();
    private final ParsingController controller=new ParsingController(new RuleBasedEmailParser(),current,applications,reminders,Clock.fixed(now,ZoneOffset.UTC));
    private final User user=new User(); private final Company company=new Company(); private final JobApplication application=new JobApplication();

    @BeforeEach void setup() {
        when(current.id()).thenReturn(userId); user.setId(userId); user.setFollowUpDays(7);
        company.setName("Acme"); company.setUser(user);
        application.setId(applicationId); application.setUser(user); application.setCompany(company); application.setTitle("Engineer"); application.setStatus(ApplicationStatus.APPLIED);
    }
    private ParsingController.EmailRequest email() {
        return new ParsingController.EmailRequest("Interview invitation","Acme <jobs@acme.com>","Company: Acme\nPosition: Engineer\nMeet at 2027-05-12T14:30:00Z via https://meet.example.com/room");
    }
    @Test void parseReturnsUniqueOwnedMatchWithoutChangingApplication() {
        when(applications.findByUserId(userId)).thenReturn(List.of(application));
        EmailParser.Suggestion result=controller.parse(email());
        assertThat(result.matchedApplicationId()).isEqualTo(applicationId);
        assertThat(result.suggestedStatus()).isEqualTo(ApplicationStatus.INTERVIEW);
        assertThat(result.interviewAt()).isEqualTo(interview);
        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
        verifyNoInteractions(reminders);
    }
    @Test void parseDoesNotSelectAmbiguousApplication() {
        JobApplication another=new JobApplication(); another.setId(UUID.randomUUID()); another.setCompany(company); another.setTitle("Engineer");
        when(applications.findByUserId(userId)).thenReturn(List.of(application,another));
        assertThat(controller.parse(email()).matchedApplicationId()).isNull();
    }
    @Test void confirmationCreatesInterviewReminder() {
        when(applications.findByIdAndUserId(applicationId,userId)).thenReturn(Optional.of(application));
        when(reminders.save(any(Reminder.class))).thenAnswer(invocation -> { Reminder r=invocation.getArgument(0); r.setId(reminderId); return r; });
        Map<String,Object> result=controller.apply(new ParsingController.ApplyRequest(applicationId,ApplicationStatus.INTERVIEW,interview,"https://meet.example.com/room"));
        ArgumentCaptor<Reminder> saved=ArgumentCaptor.forClass(Reminder.class); verify(reminders).save(saved.capture());
        assertThat(saved.getValue().getApplication()).isSameAs(application);
        assertThat(saved.getValue().getUser()).isSameAs(user);
        assertThat(saved.getValue().getType()).isEqualTo(ReminderType.INTERVIEW);
        assertThat(saved.getValue().getStatus()).isEqualTo(ReminderStatus.PENDING);
        assertThat(saved.getValue().getDueAt()).isEqualTo(interview);
        assertThat(saved.getValue().getMessage()).contains("https://meet.example.com/room");
        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.INTERVIEW);
        assertThat(application.getUpdatedAt()).isEqualTo(now);
        assertThat(result.get("reminderId")).isEqualTo(reminderId);
    }
    @Test void repeatedConfirmationReusesPendingReminder() {
        Reminder existing=new Reminder(); existing.setId(reminderId); existing.setDueAt(interview);
        when(applications.findByIdAndUserId(applicationId,userId)).thenReturn(Optional.of(application));
        when(reminders.findByApplicationIdAndTypeAndStatus(applicationId,ReminderType.INTERVIEW,ReminderStatus.PENDING)).thenReturn(List.of(existing));
        Map<String,Object> result=controller.apply(new ParsingController.ApplyRequest(applicationId,ApplicationStatus.INTERVIEW,interview,null));
        assertThat(result.get("reminderId")).isEqualTo(reminderId); verify(reminders,never()).save(any());
    }
    @Test void confirmationRequiresTimeAndOwnedApplication() {
        when(applications.findByIdAndUserId(applicationId,userId)).thenReturn(Optional.of(application));
        assertThatThrownBy(() -> controller.apply(new ParsingController.ApplyRequest(applicationId,ApplicationStatus.INTERVIEW,null,null)))
            .isInstanceOfSatisfying(ResponseStatusException.class,e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
        UUID other=UUID.randomUUID();
        assertThatThrownBy(() -> controller.apply(new ParsingController.ApplyRequest(other,ApplicationStatus.INTERVIEW,interview,null)))
            .isInstanceOfSatisfying(ResponseStatusException.class,e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(reminders,never()).save(any());
    }
    @Test void rejectionCancelsPendingFollowUps() {
        Reminder followUp=new Reminder(); followUp.setStatus(ReminderStatus.PENDING);
        when(applications.findByIdAndUserId(applicationId,userId)).thenReturn(Optional.of(application));
        when(reminders.findByApplicationIdAndTypeAndStatus(applicationId,ReminderType.FOLLOW_UP,ReminderStatus.PENDING)).thenReturn(List.of(followUp));
        controller.apply(new ParsingController.ApplyRequest(applicationId,ApplicationStatus.REJECTED,null,null));
        assertThat(followUp.getStatus()).isEqualTo(ReminderStatus.CANCELLED);
    }
}
