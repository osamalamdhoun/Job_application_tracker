package com.jobtracker.reminders;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
@Component
public class ReminderJobs {
 private final JdbcTemplate jdbc; private final TransactionTemplate tx; private final NotificationSender sender; private final Clock clock;
 public ReminderJobs(JdbcTemplate jdbc,TransactionTemplate tx,NotificationSender sender,Clock clock) { this.jdbc=jdbc; this.tx=tx; this.sender=sender; this.clock=clock; }
 @Scheduled(cron="${app.reminders.cron:0 * * * * *}")
 public void sendDue() {
  List<UUID> ids=jdbc.query("select id from reminders where status='PENDING' and due_at <= ? order by due_at",(rs,n)->rs.getObject(1,UUID.class),java.sql.Timestamp.from(clock.instant()));
  for(UUID id:ids) try { tx.executeWithoutResult(s -> deliver(id)); } catch(RuntimeException e) { LoggerFactory.getLogger(getClass()).error("Reminder {} failed; will retry",id,e); }
 }
 private void deliver(UUID id) {
  var rows=jdbc.queryForList("select r.message,u.email from reminders r join users u on u.id=r.user_id where r.id=? and r.status='PENDING' and r.due_at <= ? for update of r skip locked",id,java.sql.Timestamp.from(clock.instant()));
  if(rows.isEmpty()) return; var row=rows.get(0);
  sender.send(id,(String)row.get("email"),"Application reminder",(String)row.get("message"));
  jdbc.update("update reminders set status='SENT', sent_at=? where id=?",java.sql.Timestamp.from(clock.instant()),id);
 }
 @Scheduled(cron="${app.reminders.digest-cron:0 0 8 * * *}",zone="UTC")
 public void sendDigest() {
  Instant cutoff=clock.instant().minus(Duration.ofDays(14)); LocalDate day=LocalDate.now(clock.withZone(ZoneOffset.UTC));
  List<UUID> ids=jdbc.query("select distinct user_id from job_applications where updated_at <= ? and status not in ('OFFER','REJECTED')",(rs,n)->rs.getObject(1,UUID.class),java.sql.Timestamp.from(cutoff));
  for(UUID id:ids) try { tx.executeWithoutResult(s -> digest(id,day,cutoff)); } catch(RuntimeException e) { LoggerFactory.getLogger(getClass()).error("Digest {} failed; will retry",id,e); }
 }
 private void digest(UUID id,LocalDate day,Instant cutoff) {
  if(jdbc.update("insert into digest_deliveries(user_id,digest_date) values (?,?) on conflict do nothing",id,java.sql.Date.valueOf(day))==0) return;
  List<String> titles=jdbc.query("select title from job_applications where user_id=? and updated_at <= ? and status not in ('OFFER','REJECTED') order by title",(rs,n)->rs.getString(1),id,java.sql.Timestamp.from(cutoff));
  if(!titles.isEmpty()) sender.send(UUID.nameUUIDFromBytes((id+":"+day).getBytes(StandardCharsets.UTF_8)),jdbc.queryForObject("select email from users where id=?",String.class,id),"Inactive applications digest",String.join("\n",titles));
 }
}
