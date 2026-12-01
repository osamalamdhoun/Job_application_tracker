package com.jobtracker.parsing;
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

@RestController @RequestMapping("/api/parsing")
public class ParsingController {
    public record EmailRequest(@NotBlank String subject, @NotBlank String from, @NotBlank String body) {}
    public record ApplyRequest(@NotNull UUID applicationId, @NotNull ApplicationStatus suggestedStatus, Instant interviewAt, String interviewLink) {}
    private final EmailParser parser; private final CurrentUser current; private final JobApplicationRepository applications; private final ReminderRepository reminders; private final Clock clock;
    public ParsingController(EmailParser parser, CurrentUser current, JobApplicationRepository applications, ReminderRepository reminders, Clock clock) { this.parser=parser; this.current=current; this.applications=applications; this.reminders=reminders; this.clock=clock; }
    @PostMapping("/email") @Transactional(readOnly=true)
    public EmailParser.Suggestion parse(@Valid @RequestBody EmailRequest request) {
        var s=parser.parse(new EmailParser.Email(request.subject(),request.from(),request.body()));
        UUID matched=null;
        if(s.company()!=null && s.title()!=null) {
            var matches=applications.findByUserId(current.id()).stream().filter(a -> a.getCompany().getName().equalsIgnoreCase(s.company()) && a.getTitle().equalsIgnoreCase(s.title())).toList();
            if(matches.size()==1) matched=matches.get(0).getId();
        }
        return new EmailParser.Suggestion(s.detectedType(),s.company(),s.title(),s.suggestedStatus(),s.interviewAt(),s.interviewLink(),s.confidence(),matched);
    }
    @PostMapping("/apply") @Transactional
    public Map<String,Object> apply(@Valid @RequestBody ApplyRequest request) {
        JobApplication app=applications.findByIdAndUserId(request.applicationId(),current.id()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if(request.suggestedStatus()==ApplicationStatus.INTERVIEW && request.interviewAt()==null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"An interview time with an explicit offset is required");
        ApplicationStatus old=app.getStatus(); app.setStatus(request.suggestedStatus()); app.setUpdatedAt(clock.instant());
        if(old!=app.getStatus() && (app.getStatus()==ApplicationStatus.OFFER || app.getStatus()==ApplicationStatus.REJECTED)) reminders.findByApplicationIdAndTypeAndStatus(app.getId(),ReminderType.FOLLOW_UP,ReminderStatus.PENDING).forEach(r -> r.setStatus(ReminderStatus.CANCELLED));
        if(old!=app.getStatus() && app.getStatus()==ApplicationStatus.APPLIED) {
            app.setAppliedAt(clock.instant()); Reminder r=new Reminder(); r.setApplication(app); r.setUser(app.getUser()); r.setType(ReminderType.FOLLOW_UP); r.setStatus(ReminderStatus.PENDING); r.setDueAt(clock.instant().plus(Duration.ofDays(app.getUser().getFollowUpDays()))); r.setMessage("Follow up on " + app.getTitle()); reminders.save(r);
        }
        if(app.getStatus()==ApplicationStatus.INTERVIEW) {
            Reminder r=reminders.findByApplicationIdAndTypeAndStatus(app.getId(),ReminderType.INTERVIEW,ReminderStatus.PENDING).stream().filter(existing -> existing.getDueAt().equals(request.interviewAt())).findFirst().orElse(null);
            if(r==null) { r=new Reminder(); r.setApplication(app); r.setUser(app.getUser()); r.setType(ReminderType.INTERVIEW); r.setStatus(ReminderStatus.PENDING); r.setDueAt(request.interviewAt()); r.setMessage("Interview: " + app.getTitle() + (request.interviewLink()==null?"":"\n"+request.interviewLink())); reminders.save(r); }
            return Map.of("applicationId",app.getId(),"status",app.getStatus(),"reminderId",r.getId());
        }
        return Map.of("applicationId",app.getId(),"status",app.getStatus());
    }
}
