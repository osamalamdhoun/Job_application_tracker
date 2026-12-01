package com.jobtracker.parsing;
import com.jobtracker.auth.CurrentUser;
import com.jobtracker.calendar.*;
import com.jobtracker.domain.*;
import com.jobtracker.repository.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@Testcontainers(disabledWithoutDocker=true)
@ActiveProfiles("test")
@SpringBootTest(properties={"app.reminders.cron=-","app.reminders.digest-cron=-"})
class ParsingCalendarIntegrationTests {
    @Container static final PostgreSQLContainer postgres=new PostgreSQLContainer("postgres:18");
    @DynamicPropertySource static void database(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url",postgres::getJdbcUrl); r.add("spring.datasource.username",postgres::getUsername); r.add("spring.datasource.password",postgres::getPassword);
    }
    @Autowired UserRepository users; @Autowired CompanyRepository companies; @Autowired JobApplicationRepository applications;
    @Autowired ReminderRepository reminders; @Autowired JdbcTemplate jdbc; @Autowired TransactionTemplate tx;
    @Test void interviewCanBeConfirmedAndAppearsInFeedUntilTokenRevocation() {
        Clock clock=Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"),ZoneOffset.UTC);
        UUID[] ids=tx.execute(s -> {
            User u=new User(); u.setEmail("calendar@example.com"); u.setDisplayName("User"); u.setPasswordHash("hash"); users.save(u);
            Company c=new Company(); c.setName("Acme"); c.setUser(u); companies.save(c);
            JobApplication a=new JobApplication(); a.setUser(u); a.setCompany(c); a.setTitle("Engineer"); a.setStatus(ApplicationStatus.APPLIED); applications.saveAndFlush(a);
            return new UUID[]{u.getId(),a.getId()};
        });
        CurrentUser current=mock(CurrentUser.class); when(current.id()).thenReturn(ids[0]);
        ParsingController parsing=new ParsingController(new RuleBasedEmailParser(),current,applications,reminders,clock);
        CalendarController calendar=new CalendarController(current,reminders,jdbc,new ICalendarWriter(),clock);
        var suggestion=tx.execute(s -> parsing.parse(new ParsingController.EmailRequest("Interview invitation","Acme <jobs@acme.com>","Company: Acme\nPosition: Engineer\nMeet on 2027-05-12T14:30:00Z at https://meet.example.com/room")));
        assertThat(suggestion.matchedApplicationId()).isEqualTo(ids[1]);
        assertThat(suggestion.interviewAt()).isEqualTo(Instant.parse("2027-05-12T14:30:00Z"));
        UUID reminderId=(UUID)tx.execute(s -> parsing.apply(new ParsingController.ApplyRequest(ids[1],suggestion.suggestedStatus(),suggestion.interviewAt(),suggestion.interviewLink())).get("reminderId"));
        String token=tx.execute(s -> calendar.rotate().get("token"));
        String feed=tx.execute(s -> calendar.feed(token).getBody());
        assertThat(feed).contains("BEGIN:VEVENT", "DTSTART:20270512T143000Z", "https://meet.example.com/room");
        assertThat(jdbc.queryForObject("select status from job_applications where id=?",String.class,ids[1])).isEqualTo("INTERVIEW");
        String storedHash=jdbc.queryForObject("select token_hash from calendar_feed_tokens where user_id=?",String.class,ids[0]);
        assertThat(storedHash).isNotEqualTo(token).hasSize(64);
        String single=tx.execute(s -> calendar.single(ids[1],reminderId).getBody());
        assertThat(single).contains("DTSTART:20270512T143000Z",reminderId.toString());
        UUID unrelated=UUID.randomUUID();
        when(current.id()).thenReturn(unrelated);
        assertThatThrownBy(() -> tx.execute(s -> calendar.single(ids[1],reminderId))).isInstanceOf(ResponseStatusException.class);
        when(current.id()).thenReturn(ids[0]);
        String replacement=tx.execute(s -> calendar.rotate().get("token"));
        assertThat(replacement).isNotEqualTo(token);
        assertThatThrownBy(() -> tx.execute(s -> calendar.feed(token))).isInstanceOf(ResponseStatusException.class);
        String replacementFeed=tx.execute(s -> calendar.feed(replacement).getBody());
        assertThat(replacementFeed).contains("BEGIN:VEVENT");
        tx.executeWithoutResult(s -> calendar.revoke());
        assertThatThrownBy(() -> tx.execute(s -> calendar.feed(replacement))).isInstanceOf(ResponseStatusException.class);
    }
}
