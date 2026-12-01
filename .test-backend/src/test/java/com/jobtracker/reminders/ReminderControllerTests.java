package com.jobtracker.reminders;

import com.jobtracker.auth.CurrentUser;
import com.jobtracker.domain.*;
import com.jobtracker.repository.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReminderControllerTests {
    private final CurrentUser current = mock(CurrentUser.class);
    private final UserRepository users = mock(UserRepository.class);
    private final CompanyRepository companies = mock(CompanyRepository.class);
    private final JobApplicationRepository applications = mock(JobApplicationRepository.class);
    private final ReminderRepository reminders = mock(ReminderRepository.class);
    private final Instant now = Instant.parse("2026-01-01T10:00:00Z");
    private final Clock clock = Clock.fixed(now, ZoneOffset.UTC);
    private final ReminderController controller = new ReminderController(current, users, companies, applications, reminders, clock);
    private final UUID userId = UUID.randomUUID(), companyId = UUID.randomUUID(), appId = UUID.randomUUID();
    private final User user = new User();
    private final Company company = new Company();

    @BeforeEach void setup() {
        user.setId(userId); company.setId(companyId); company.setUser(user);
        when(current.id()).thenReturn(userId);
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(companies.findById(companyId)).thenReturn(Optional.of(company));
    }
    @Test void appliedApplicationCreatesFollowUpUsingUserSettingAndClock() {
        user.setFollowUpDays(3);
        controller.createApplication(new ReminderController.ApplicationRequest(companyId, "Engineer", ApplicationStatus.APPLIED, 0));
        var saved = ArgumentCaptor.forClass(Reminder.class);
        verify(reminders).save(saved.capture());
        assertThat(saved.getValue().getDueAt()).isEqualTo(now.plus(Duration.ofDays(3)));
        assertThat(saved.getValue().getStatus()).isEqualTo(ReminderStatus.PENDING);
        assertThat(saved.getValue().getType()).isEqualTo(ReminderType.FOLLOW_UP);
        assertThat(saved.getValue().getUser()).isSameAs(user);
    }
    @Test void movingToOfferCancelsPendingFollowUp() {
        JobApplication app = new JobApplication(); app.setId(appId); app.setUser(user); app.setCompany(company); app.setStatus(ApplicationStatus.APPLIED);
        Reminder followUp = new Reminder(); followUp.setStatus(ReminderStatus.PENDING);
        when(applications.findByIdAndUserId(appId, userId)).thenReturn(Optional.of(app));
        when(reminders.findByApplicationIdAndTypeAndStatus(appId, ReminderType.FOLLOW_UP, ReminderStatus.PENDING)).thenReturn(List.of(followUp));
        controller.updateApplication(appId, new ReminderController.ApplicationRequest(companyId, "Engineer", ApplicationStatus.OFFER, 0));
        assertThat(followUp.getStatus()).isEqualTo(ReminderStatus.CANCELLED);
    }
    @Test void sentReminderCanBeCompletedButNotEdited() {
        UUID id=UUID.randomUUID(); JobApplication app=new JobApplication(); app.setId(appId);
        Reminder sent=new Reminder(); sent.setId(id); sent.setApplication(app); sent.setDueAt(now); sent.setMessage("Follow up"); sent.setType(ReminderType.FOLLOW_UP); sent.setStatus(ReminderStatus.SENT);
        when(reminders.findByIdAndApplicationIdAndUserId(id,appId,userId)).thenReturn(Optional.of(sent));
        assertThatThrownBy(() -> controller.update(appId,id,new ReminderController.ReminderRequest(now,"Changed",ReminderType.FOLLOW_UP,ReminderStatus.DONE))).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        assertThat(sent.getStatus()).isEqualTo(ReminderStatus.SENT);
        controller.update(appId,id,new ReminderController.ReminderRequest(now,"Follow up",ReminderType.FOLLOW_UP,ReminderStatus.DONE));
        assertThat(sent.getStatus()).isEqualTo(ReminderStatus.DONE);
    }
    @Test void rejectsAnotherUsersCompany() {
        User other = new User(); other.setId(UUID.randomUUID()); company.setUser(other);
        assertThatThrownBy(() -> controller.createApplication(new ReminderController.ApplicationRequest(companyId, "Engineer", ApplicationStatus.APPLIED, 0)))
            .isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        verifyNoInteractions(applications, reminders);
    }
}
