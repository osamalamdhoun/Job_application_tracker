package com.jobtracker.calendar;
import com.jobtracker.auth.CurrentUser;
import com.jobtracker.domain.*;
import com.jobtracker.repository.ReminderRepository;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Clock;
import java.util.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api")
public class CalendarController {
    private final CurrentUser current; private final ReminderRepository reminders; private final JdbcTemplate jdbc; private final ICalendarWriter writer; private final Clock clock;
    private final SecureRandom random=new SecureRandom();
    public CalendarController(CurrentUser current, ReminderRepository reminders, JdbcTemplate jdbc, ICalendarWriter writer, Clock clock) { this.current=current; this.reminders=reminders; this.jdbc=jdbc; this.writer=writer; this.clock=clock; }
    private String hash(String token) { try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))); } catch(NoSuchAlgorithmException e) { throw new IllegalStateException(e); } }
    @PostMapping("/calendar/token") @Transactional
    public Map<String,String> rotate() {
        byte[] bytes=new byte[32]; random.nextBytes(bytes); String token=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        jdbc.update("insert into calendar_feed_tokens(user_id,token_hash) values (?,?) on conflict(user_id) do update set token_hash=excluded.token_hash",current.id(),hash(token));
        return Map.of("token",token);
    }
    @DeleteMapping("/calendar/token") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional
    public void revoke() { jdbc.update("delete from calendar_feed_tokens where user_id=?",current.id()); }
    @GetMapping(value="/calendar/feed.ics",produces="text/calendar") @Transactional(readOnly=true)
    public ResponseEntity<String> feed(@RequestParam String token) {
        if(token.length()>256) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        List<UUID> owners=jdbc.query("select user_id from calendar_feed_tokens where token_hash=?",(rs,n)->rs.getObject(1,UUID.class),hash(token));
        if(owners.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        var events=reminders.findByUserId(owners.get(0)).stream().filter(r -> r.getStatus()!=ReminderStatus.CANCELLED && r.getStatus()!=ReminderStatus.DONE).sorted(Comparator.comparing(Reminder::getDueAt)).toList();
        return response(writer.write(events,clock.instant()),false);
    }
    @GetMapping(value="/applications/{id}/reminders/{rid}.ics",produces="text/calendar") @Transactional(readOnly=true)
    public ResponseEntity<String> single(@PathVariable UUID id,@PathVariable UUID rid) {
        Reminder reminder=reminders.findByIdAndApplicationIdAndUserId(rid,id,current.id()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return response(writer.write(List.of(reminder),clock.instant()),true);
    }
    private ResponseEntity<String> response(String body,boolean download) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("text/calendar;charset=UTF-8")).header(HttpHeaders.CACHE_CONTROL,"private, no-store").header(HttpHeaders.CONTENT_DISPOSITION,(download?"attachment":"inline")+"; filename=calendar.ics").body(body);
    }
}
