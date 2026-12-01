package com.jobtracker.board;

import com.jobtracker.auth.CurrentUser;
import com.jobtracker.domain.*;
import com.jobtracker.repository.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class BoardControllerTests {
    private final CurrentUser current = mock(CurrentUser.class);
    private final JobApplicationRepository applications = mock(JobApplicationRepository.class);
    private final StatusHistoryRepository histories = mock(StatusHistoryRepository.class);
    private final UUID userId = UUID.randomUUID();
    private final Instant now = Instant.parse("2027-01-01T00:00:00Z");
    private BoardController controller;

    @BeforeEach void setUp() {
        when(current.id()).thenReturn(userId);
        controller = new BoardController(current, mock(CompanyRepository.class), mock(UserRepository.class),
            applications, mock(ReminderRepository.class), histories, mock(JdbcTemplate.class), Clock.fixed(now, ZoneOffset.UTC));
    }

    private JobApplication app(ApplicationStatus status, int position) {
        JobApplication app = new JobApplication();
        app.setId(UUID.randomUUID()); app.setStatus(status); app.setPosition(position); app.setVersion(3);
        return app;
    }

    @Test void moveBetweenColumnsNormalizesBothAndRecordsHistory() {
        JobApplication moving = app(ApplicationStatus.APPLIED, 0);
        JobApplication remaining = app(ApplicationStatus.APPLIED, 1);
        JobApplication target = app(ApplicationStatus.INTERVIEW, 0);
        when(applications.findByIdAndUserId(moving.getId(), userId)).thenReturn(Optional.of(moving));
        when(applications.findByUserId(userId)).thenReturn(List.of(moving, remaining, target));

        controller.move(moving.getId(), new BoardController.MoveRequest(ApplicationStatus.INTERVIEW, 0, 3L));

        assertThat(remaining.getPosition()).isZero();
        assertThat(moving.getStatus()).isEqualTo(ApplicationStatus.INTERVIEW);
        assertThat(moving.getPosition()).isZero();
        assertThat(target.getPosition()).isEqualTo(1);
        verify(histories).save(argThat(history -> history.getApplication() == moving
            && history.getFromStatus() == ApplicationStatus.APPLIED
            && history.getToStatus() == ApplicationStatus.INTERVIEW && history.getChangedAt().equals(now)));
        verify(applications).saveAllAndFlush(any());
    }

    @Test void staleVersionReturnsConflictWithoutChangingTheBoard() {
        JobApplication moving = app(ApplicationStatus.APPLIED, 0);
        when(applications.findByIdAndUserId(moving.getId(), userId)).thenReturn(Optional.of(moving));

        assertThatThrownBy(() -> controller.move(moving.getId(), new BoardController.MoveRequest(ApplicationStatus.INTERVIEW, 0, 2L)))
            .isInstanceOfSatisfying(ResponseStatusException.class, error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        assertThat(moving.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
        verify(applications, never()).saveAllAndFlush(any());
        verifyNoInteractions(histories);
    }
}
