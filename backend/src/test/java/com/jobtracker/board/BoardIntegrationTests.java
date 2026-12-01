package com.jobtracker.board;
import com.jobtracker.auth.CurrentUser;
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

@Testcontainers(disabledWithoutDocker=true) @ActiveProfiles("test")
@SpringBootTest(properties={"app.reminders.cron=-","app.reminders.digest-cron=-"})
class BoardIntegrationTests {
 @Container static final PostgreSQLContainer postgres=new PostgreSQLContainer("postgres:18");
 @DynamicPropertySource static void database(DynamicPropertyRegistry r) { r.add("spring.datasource.url",postgres::getJdbcUrl); r.add("spring.datasource.username",postgres::getUsername); r.add("spring.datasource.password",postgres::getPassword); }
 @Autowired UserRepository users; @Autowired CompanyRepository companies; @Autowired JobApplicationRepository apps; @Autowired ReminderRepository reminders; @Autowired StatusHistoryRepository histories; @Autowired JdbcTemplate jdbc; @Autowired TransactionTemplate tx;
 @Test void movePersistsOrderingAndRejectsStaleVersion() {
  UUID[] ids=tx.execute(s->{ User u=new User(); u.setEmail("board@example.com"); u.setPasswordHash("hash"); u.setDisplayName("Board"); users.save(u); Company c=new Company(); c.setUser(u); c.setName("Acme"); companies.save(c); JobApplication a=new JobApplication(); a.setUser(u); a.setCompany(c); a.setTitle("Engineer"); a.setStatus(ApplicationStatus.APPLIED); a.setPosition(0); apps.saveAndFlush(a); return new UUID[]{u.getId(),a.getId()}; });
  CurrentUser current=mock(CurrentUser.class); when(current.id()).thenReturn(ids[0]); BoardController controller=new BoardController(current,companies,users,apps,reminders,histories,jdbc,Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"),ZoneOffset.UTC));
  tx.executeWithoutResult(s->controller.move(ids[1],new BoardController.MoveRequest(ApplicationStatus.INTERVIEW,0,0L)));
  var moved=tx.execute(s->controller.list()); assertThat(moved).singleElement().satisfies(a->{ assertThat(a.status()).isEqualTo(ApplicationStatus.INTERVIEW); assertThat(a.position()).isZero(); assertThat(a.version()).isGreaterThan(0); });
  assertThatThrownBy(()->tx.executeWithoutResult(s->controller.move(ids[1],new BoardController.MoveRequest(ApplicationStatus.OFFER,0,0L)))).isInstanceOf(ResponseStatusException.class);
  assertThat(jdbc.queryForObject("select status from job_applications where id=?",String.class,ids[1])).isEqualTo("INTERVIEW");
 }
}
