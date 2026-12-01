package com.jobtracker.calendar;
import com.jobtracker.domain.Reminder;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ICalendarWriter {
    private static final DateTimeFormatter UTC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);
    public String write(List<Reminder> reminders, Instant now) {
        StringBuilder out=new StringBuilder();
        line(out,"BEGIN:VCALENDAR"); line(out,"VERSION:2.0"); line(out,"PRODID:-//Job Tracker//Calendar//EN"); line(out,"CALSCALE:GREGORIAN"); line(out,"METHOD:PUBLISH");
        for(Reminder r:reminders) {
            line(out,"BEGIN:VEVENT"); line(out,"UID:"+r.getId()+"@jobtracker"); line(out,"DTSTAMP:"+UTC.format(now));
            line(out,"DTSTART:"+UTC.format(r.getDueAt())); line(out,"DTEND:"+UTC.format(r.getDueAt().plusSeconds(3600)));
            line(out,"SUMMARY:"+escape(r.getMessage().split("\\R",2)[0])); line(out,"DESCRIPTION:"+escape(r.getMessage())); line(out,"END:VEVENT");
        }
        line(out,"END:VCALENDAR"); return out.toString();
    }
    private static String escape(String value) { return value.replace("\\","\\\\").replace("\r\n","\n").replace("\r","\n").replace("\n","\\n").replace(";","\\;").replace(",","\\,"); }
    private static void line(StringBuilder out,String value) {
        int bytes=0;
        for(int i=0;i<value.length();) {
            int cp=value.codePointAt(i); String c=new String(Character.toChars(cp)); int size=c.getBytes(StandardCharsets.UTF_8).length;
            if(bytes+size>75) { out.append("\r\n "); bytes=1; }
            out.append(c); bytes+=size; i+=Character.charCount(cp);
        }
        out.append("\r\n");
    }
}
