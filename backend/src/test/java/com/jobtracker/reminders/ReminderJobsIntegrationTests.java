package com.jobtracker.reminders;

import com.jobtracker.auth.CurrentUser;
import com.jobtracker.domain.*;
import com.jobtracker.repository.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("test")
@SpringBootTest(properties = {"app.reminders.cron=-", "app.reminders.digest-cron=-"})
class ReminderJobsIntegrationTests {
    @Container static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18");
    @DynamicPropertySource static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;
    @Autowired UserRepository users;
    @Autowired CompanyRepository companies;
    @Autowired JobApplicationRepository applications;
    @Autowired ReminderRepository reminders;
    private final Instant start = Instant.parse("2026-01-01T10:00:00Z");
    private UUID userId, companyId;

    @BeforeEach void setup() {
        jdbc.execute("TRUNCATE digest_deliveries, reminders, contacts, status_history, job_applications, companies, refresh_tokens, users CASCADE");
        tx.executeWithoutResult(s -> {
            User u = new User(); u.setEmail("owner@example.com"); u.setDisplayName("Owner"); u.setPasswordHash("hash"); users.saveAndFlush(u); userId = u.getId();
            Company c = new Company(); c.setUser(u); c.setName("Example"); companies.saveAndFlush(c); companyId = c.getId();
        });
    }
    private UUID createApplication() {
        CurrentUser current = mock(CurrentUser.class); when(current.id()).thenReturn(userId);
        ReminderController controller = new ReminderController(current, users, companies, applications, reminders, Clock.fixed(start, ZoneOffset.UTC));
        return tx.execute(s -> controller.createApplication(new ReminderController.ApplicationRequest(companyId, "Engineer", ApplicationStatus.APPLIED, 0)).id());
    }
    private ReminderJobs job(Instant time, NotificationSender sender) {
        return new ReminderJobs(jdbc, tx, sender, Clock.fixed(time, ZoneOffset.UTC));
    }
    @Test void createdApplicationFiresAtDueTimeAndDoubleRunSendsOnce() {
        UUID appId = createApplication(); NotificationSender sender = mock(NotificationSender.class);
        Instant due = start.plus(Duration.ofDays(7));
        assertThat(jdbc.queryForObject("select due_at from reminders where application_id=?", java.sql.Timestamp.class, appId).toInstant()).isEqualTo(due);
        job(due.minusSeconds(1), sender).sendDue();
        verifyNoInteractions(sender);
        ReminderJobs atDue = job(due, sender); atDue.sendDue(); atDue.sendDue();
        verify(sender, times(1)).send(any(UUID.class), eq("owner@example.com"), eq("Application reminder"), anyString());
        assertThat(jdbc.queryForObject("select status from reminders where application_id=?", String.class, appId)).isEqualTo("SENT");
        assertThat(jdbc.queryForObject("select sent_at from reminders where application_id=?", java.sql.Timestamp.class, appId).toInstant()).isEqualTo(due);
    }
    @Test void failedDispatchRemainsPendingAndCanBeRetried() {
        UUID appId = createApplication(); NotificationSender sender = mock(NotificationSender.class);
        doThrow(new IllegalStateException("temporary failure")).doNothing().when(sender).send(any(), anyString(), anyString(), anyString());
        ReminderJobs job = job(start.plus(Duration.ofDays(7)), sender); job.sendDue();
        assertThat(jdbc.queryForObject("select status from reminders where application_id=?", String.class, appId)).isEqualTo("PENDING");
        job.sendDue();
        assertThat(jdbc.queryForObject("select status from reminders where application_id=?", String.class, appId)).isEqualTo("SENT");
        verify(sender, times(2)).send(any(), anyString(), anyString(), anyString());
    }
    @Test void twoInstancesDoNotDispatchTheSameLockedReminder() throws Exception {
        createApplication(); CountDownLatch sending = new CountDownLatch(1), release = new CountDownLatch(1); AtomicInteger sends = new AtomicInteger();
        NotificationSender sender = (id, recipient, subject, message) -> {
            sends.incrementAndGet(); sending.countDown();
            try { if (!release.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Timed out waiting for second job"); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
        };
        Instant due = start.plus(Duration.ofDays(7));
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<?> first = executor.submit(() -> job(due, sender).sendDue());
            assertThat(sending.await(10, TimeUnit.SECONDS)).isTrue();
            Future<?> second = executor.submit(() -> job(due, sender).sendDue());
            second.get(10, TimeUnit.SECONDS);
            release.countDown(); first.get(10, TimeUnit.SECONDS);
            assertThat(sends.get()).isEqualTo(1);
        } finally { release.countDown(); executor.shutdownNow(); }
    }
    @Test void dailyDigestIncludesStaleApplicationsOncePerDay() {
        createApplication(); NotificationSender sender = mock(NotificationSender.class);
        ReminderJobs job = job(start.plus(Duration.ofDays(14)), sender);
        job.sendDigest(); job.sendDigest();
        verify(sender, times(1)).send(any(), eq("owner@example.com"), eq("Inactive applications digest"), eq("Engineer"));
    }
}
