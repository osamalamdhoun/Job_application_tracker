package com.jobtracker.board;

import com.jobtracker.auth.CurrentUser;
import com.jobtracker.domain.*;
import com.jobtracker.repository.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api")
public class BoardController {
    public record CompanyRequest(@NotBlank @Size(max=255) String name) {}
    public record CompanyView(UUID id, String name) {}
    public record ApplicationView(UUID id, UUID companyId, String company, String title, ApplicationStatus status, int position, long version, String location, String jobUrl, String notes) {}
    public record MoveRequest(@NotNull ApplicationStatus status, @Min(0) int position, @NotNull Long version) {}
    private final CurrentUser current; private final CompanyRepository companies; private final UserRepository users; private final JobApplicationRepository applications; private final ReminderRepository reminders; private final StatusHistoryRepository histories; private final JdbcTemplate jdbc; private final Clock clock;
    public BoardController(CurrentUser current, CompanyRepository companies, UserRepository users, JobApplicationRepository applications, ReminderRepository reminders, StatusHistoryRepository histories, JdbcTemplate jdbc, Clock clock) { this.current=current; this.companies=companies; this.users=users; this.applications=applications; this.reminders=reminders; this.histories=histories; this.jdbc=jdbc; this.clock=clock; }
    private ApplicationView view(JobApplication a) { return new ApplicationView(a.getId(),a.getCompany().getId(),a.getCompany().getName(),a.getTitle(),a.getStatus(),a.getPosition(),a.getVersion(),a.getLocation(),a.getJobUrl(),a.getNotes()); }
    @GetMapping("/companies") @Transactional(readOnly=true)
    public List<CompanyView> companies() { return companies.findByUserIdOrderByNameAsc(current.id()).stream().map(c -> new CompanyView(c.getId(),c.getName())).toList(); }
    @PostMapping("/companies") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public CompanyView company(@Valid @RequestBody CompanyRequest request) {
        String name=request.name().trim();
        if(name.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        Company company=companies.findByUserIdAndNameIgnoreCase(current.id(),name).orElseGet(() -> { Company c=new Company(); c.setUser(users.findById(current.id()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED))); c.setName(name); return companies.save(c); });
        return new CompanyView(company.getId(),company.getName());
    }
    @GetMapping("/applications") @Transactional(readOnly=true)
    public List<ApplicationView> list() { return applications.findByUserId(current.id()).stream().sorted(Comparator.comparing(JobApplication::getStatus).thenComparingInt(JobApplication::getPosition).thenComparing(JobApplication::getId)).map(this::view).toList(); }
    @PatchMapping("/applications/{id}/move") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional
    public void move(@PathVariable UUID id, @Valid @RequestBody MoveRequest request) {
        UUID userId=current.id();
        jdbc.queryForObject("select id from users where id=? for update",UUID.class,userId);
        JobApplication app=applications.findByIdAndUserId(id,userId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if(app.getVersion()!=request.version()) throw new ResponseStatusException(HttpStatus.CONFLICT,"Application changed. Refresh the board and try again.");
        ApplicationStatus old=app.getStatus();
        List<JobApplication> all=applications.findByUserId(userId);
        Comparator<JobApplication> order=Comparator.comparingInt(JobApplication::getPosition).thenComparing(JobApplication::getId);
        List<JobApplication> source=new ArrayList<>(all.stream().filter(a -> a.getStatus()==old && !a.getId().equals(id)).sorted(order).toList());
        List<JobApplication> target=old==request.status()?source:new ArrayList<>(all.stream().filter(a -> a.getStatus()==request.status() && !a.getId().equals(id)).sorted(order).toList());
        target.add(Math.min(request.position(),target.size()),app); app.setStatus(request.status()); app.setUpdatedAt(clock.instant());
        for(int i=0;i<source.size();i++) source.get(i).setPosition(i);
        for(int i=0;i<target.size();i++) target.get(i).setPosition(i);
        if(old!=request.status()) {
            StatusHistory history=new StatusHistory(); history.setApplication(app); history.setFromStatus(old); history.setToStatus(request.status()); history.setChangedAt(clock.instant()); histories.save(history);
            if(request.status()==ApplicationStatus.APPLIED) { app.setAppliedAt(clock.instant()); Reminder r=new Reminder(); r.setApplication(app); r.setUser(app.getUser()); r.setDueAt(clock.instant().plus(Duration.ofDays(app.getUser().getFollowUpDays()))); r.setType(ReminderType.FOLLOW_UP); r.setStatus(ReminderStatus.PENDING); r.setMessage("Follow up on " + app.getTitle()); reminders.save(r); }
            if(request.status()==ApplicationStatus.OFFER || request.status()==ApplicationStatus.REJECTED) reminders.findByApplicationIdAndTypeAndStatus(id,ReminderType.FOLLOW_UP,ReminderStatus.PENDING).forEach(r -> r.setStatus(ReminderStatus.CANCELLED));
        }
        applications.saveAllAndFlush(all);
    }
}
