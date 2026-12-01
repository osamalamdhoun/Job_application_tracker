package com.jobtracker;

import com.jobtracker.domain.*;
import com.jobtracker.repository.*;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@ActiveProfiles("test")
@SpringBootTest
@Transactional
class RepositoryIntegrationTests {
    @Container static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired UserRepository users;
    @Autowired CompanyRepository companies;
    @Autowired JobApplicationRepository applications;
    @Autowired ReminderRepository reminders;
    @Autowired JdbcTemplate jdbc;

    @Test
    void migrationsApplyAndHibernateValidates() {
        assertThat(jdbc.queryForObject("select count(*) from flyway_schema_history where success and version = '2'", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from information_schema.tables where table_schema = 'public' and table_name in ('users', 'refresh_tokens', 'companies', 'job_applications', 'status_history', 'contacts', 'reminders')", Integer.class)).isEqualTo(7);
    }

    @Test
    void repositoriesScopeAndOrderResults() {
        User owner = new User();
        owner.setEmail("owner@example.com");
        owner.setPasswordHash("hash");
        owner.setDisplayName("Owner");
        users.saveAndFlush(owner);

        User other = new User();
        other.setEmail("other@example.com");
        other.setPasswordHash("hash");
        other.setDisplayName("Other");
        users.saveAndFlush(other);

        Company company = new Company();
        company.setUser(owner);
        company.setName("Example Co");
        companies.saveAndFlush(company);
        assertThat(companies.findByUserIdAndNameIgnoreCase(owner.getId(), "EXAMPLE CO")).isPresent();
        assertThat(companies.findByUserIdAndNameIgnoreCase(other.getId(), "EXAMPLE CO")).isEmpty();

        JobApplication second = application(owner, company, 2);
        JobApplication first = application(owner, company, 1);
        applications.saveAllAndFlush(List.of(second, first));
        assertThat(applications.findByUserIdAndStatusOrderByPositionAsc(owner.getId(), ApplicationStatus.APPLIED))
            .extracting(JobApplication::getPosition).containsExactly(1, 2);
        assertThat(applications.findByUserIdAndStatusOrderByPositionAsc(other.getId(), ApplicationStatus.APPLIED)).isEmpty();

        Instant now = Instant.now();
        Reminder due = reminder(owner, first, now.minusSeconds(60), ReminderStatus.PENDING);
        Reminder future = reminder(owner, first, now.plusSeconds(60), ReminderStatus.PENDING);
        Reminder done = reminder(owner, first, now.minusSeconds(120), ReminderStatus.DONE);
        reminders.saveAllAndFlush(List.of(due, future, done));
        assertThat(reminders.findByStatusAndDueAtLessThanEqualOrderByDueAtAsc(ReminderStatus.PENDING, now))
            .extracting(Reminder::getId).containsExactly(due.getId());
    }

    private JobApplication application(User user, Company company, int position) {
        JobApplication application = new JobApplication();
        application.setUser(user);
        application.setCompany(company);
        application.setTitle("Engineer");
        application.setStatus(ApplicationStatus.APPLIED);
        application.setPosition(position);
        return application;
    }

    private Reminder reminder(User user, JobApplication application, Instant dueAt, ReminderStatus status) {
        Reminder reminder = new Reminder();
        reminder.setUser(user);
        reminder.setApplication(application);
        reminder.setDueAt(dueAt);
        reminder.setMessage("Follow up");
        reminder.setType(ReminderType.FOLLOW_UP);
        reminder.setStatus(status);
        return reminder;
    }
}
