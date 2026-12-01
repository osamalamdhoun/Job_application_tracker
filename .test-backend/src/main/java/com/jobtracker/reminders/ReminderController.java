package com.jobtracker.reminders;

import com.jobtracker.auth.CurrentUser;
import com.jobtracker.domain.*;
import com.jobtracker.repository.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class ReminderController {
    private final CurrentUser current; private final UserRepository users; private final CompanyRepository companies;
    private final JobApplicationRepository applications; private final ReminderRepository reminders; private final Clock clock;
    public ReminderController(CurrentUser current, UserRepository users, CompanyRepository companies, JobApplicationRepository applications, ReminderRepository reminders, Clock clock) {
        this.current=current; this.users=users; this.companies=companies; this.applications=applications; this.reminders=reminders; this.clock=clock;
    }
    record ApplicationRequest(@NotNull UUID companyId, @NotBlank String title, @NotNull ApplicationStatus status, @Min(0) int position) {}
    record ApplicationView(UUID id, UUID companyId, String title, ApplicationStatus status, int position) {}
    record ReminderRequest(@NotNull Instant dueAt, @NotBlank String message, @NotNull ReminderType type, ReminderStatus status) {}
    record ReminderView(UUID id, UUID applicationId, Instant dueAt, String message, ReminderType type, ReminderStatus status, Instant sentAt) {}
    record Settings(@Min(0) @Max(3650) int followUpDays) {}
    private ResponseStatusException missing() { return new ResponseStatusException(HttpStatus.NOT_FOUND); }
    private JobApplication application(UUID id) { return applications.findByIdAndUserId(id,current.id()).orElseThrow(this::missing); }
    private Reminder reminder(UUID appId, UUID id) { return reminders.findByIdAndApplicationIdAndUserId(id,appId,current.id()).orElseThrow(this::missing); }
    private ReminderView view(Reminder r) { return new ReminderView(r.getId(),r.getApplication().getId(),r.getDueAt(),r.getMessage(),r.getType(),r.getStatus(),r.getSentAt()); }
    private ApplicationView view(JobApplication a) { return new ApplicationView(a.getId(),a.getCompany().getId(),a.getTitle(),a.getStatus(),a.getPosition()); }
    @PutMapping("/me/reminder-settings") @Transactional
    public Settings settings(@Valid @RequestBody Settings settings) { User u=users.findById(current.id()).orElseThrow(this::missing); u.setFollowUpDays(settings.followUpDays()); return settings; }
    @GetMapping("/me/reminder-settings") @Transactional(readOnly=true)
    public Settings settings() { return new Settings(users.findById(current.id()).orElseThrow(this::missing).getFollowUpDays()); }
    @PostMapping("/applications") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public ApplicationView createApplication(@Valid @RequestBody ApplicationRequest request) {
        User u=users.findById(current.id()).orElseThrow(this::missing);
        Company c=companies.findById(request.companyId()).filter(x -> x.getUser().getId().equals(u.getId())).orElseThrow(this::missing);
        JobApplication a=new JobApplication(); a.setUser(u); a.setCompany(c); a.setCreatedAt(clock.instant()); a.setUpdatedAt(clock.instant());
        a.setTitle(request.title()); a.setPosition(request.position()); a.setStatus(request.status());
        if (a.getStatus()==ApplicationStatus.APPLIED) a.setAppliedAt(clock.instant());
        applications.save(a); if (a.getStatus()==ApplicationStatus.APPLIED) followUp(a); return view(a);
    }
    @PutMapping("/applications/{id}") @Transactional
    public ApplicationView updateApplication(@PathVariable UUID id, @Valid @RequestBody ApplicationRequest request) {
        JobApplication a=application(id); Company c=companies.findById(request.companyId()).filter(x -> x.getUser().getId().equals(current.id())).orElseThrow(this::missing);
        ApplicationStatus old=a.getStatus(); a.setCompany(c); a.setTitle(request.title()); a.setPosition(request.position()); a.setStatus(request.status()); a.setUpdatedAt(clock.instant());
        if(old!=a.getStatus()) {
            if(a.getStatus()==ApplicationStatus.APPLIED) { a.setAppliedAt(clock.instant()); followUp(a); }
            if(a.getStatus()==ApplicationStatus.OFFER || a.getStatus()==ApplicationStatus.REJECTED) reminders.findByApplicationIdAndTypeAndStatus(id,ReminderType.FOLLOW_UP,ReminderStatus.PENDING).forEach(r -> r.setStatus(ReminderStatus.CANCELLED));
        }
        return view(a);
    }
    private void followUp(JobApplication a) {
        Reminder r=new Reminder(); r.setApplication(a); r.setUser(a.getUser()); r.setType(ReminderType.FOLLOW_UP); r.setStatus(ReminderStatus.PENDING);
        r.setDueAt(clock.instant().plus(Duration.ofDays(a.getUser().getFollowUpDays()))); r.setMessage("Follow up on " + a.getTitle()); reminders.save(r);
    }
    @PostMapping("/applications/{appId}/reminders") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public ReminderView create(@PathVariable UUID appId, @Valid @RequestBody ReminderRequest request) {
        JobApplication a=application(appId); Reminder r=new Reminder(); r.setApplication(a); r.setUser(a.getUser()); r.setStatus(ReminderStatus.PENDING); apply(r,request); return view(reminders.save(r));
    }
    private void apply(Reminder r, ReminderRequest q) { r.setDueAt(q.dueAt()); r.setMessage(q.message()); r.setType(q.type()); }
    @GetMapping("/applications/{appId}/reminders") @Transactional(readOnly=true)
    public List<ReminderView> list(@PathVariable UUID appId) { application(appId); return reminders.findByApplicationIdAndUserId(appId,current.id()).stream().map(this::view).toList(); }
    @GetMapping("/applications/{appId}/reminders/{id}") @Transactional(readOnly=true)
    public ReminderView get(@PathVariable UUID appId,@PathVariable UUID id) { return view(reminder(appId,id)); }
    @PutMapping("/applications/{appId}/reminders/{id}") @Transactional
    public ReminderView update(@PathVariable UUID appId,@PathVariable UUID id,@Valid @RequestBody ReminderRequest request) {
        Reminder r=reminder(appId,id);
        if(r.getStatus()==ReminderStatus.SENT && request.status()==ReminderStatus.DONE) {
            if(!r.getDueAt().equals(request.dueAt()) || !r.getMessage().equals(request.message()) || r.getType()!=request.type()) throw new ResponseStatusException(HttpStatus.CONFLICT,"Sent reminders cannot be edited");
            r.setStatus(ReminderStatus.DONE); return view(r);
        }
        if(r.getStatus()!=ReminderStatus.PENDING) throw new ResponseStatusException(HttpStatus.CONFLICT,"Only pending reminders can be edited");
        apply(r,request); if(request.status()!=null) { if(request.status()!=ReminderStatus.DONE && request.status()!=ReminderStatus.CANCELLED && request.status()!=ReminderStatus.PENDING) throw new ResponseStatusException(HttpStatus.BAD_REQUEST); r.setStatus(request.status()); } return view(r);
    }
    @DeleteMapping("/applications/{appId}/reminders/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional
    public void delete(@PathVariable UUID appId,@PathVariable UUID id) { reminders.delete(reminder(appId,id)); }
    @GetMapping("/reminders") @Transactional(readOnly=true)
    public List<ReminderView> search(@RequestParam(required=false) ReminderStatus status,@RequestParam(required=false) Instant from,@RequestParam(required=false) Instant to) {
        return reminders.findByUserId(current.id()).stream().filter(r -> status==null || r.getStatus()==status).filter(r -> from==null || !r.getDueAt().isBefore(from)).filter(r -> to==null || !r.getDueAt().isAfter(to)).sorted(Comparator.comparing(Reminder::getDueAt)).map(this::view).toList();
    }
}
