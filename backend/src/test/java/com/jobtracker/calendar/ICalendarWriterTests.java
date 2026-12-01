package com.jobtracker.calendar;
import com.jobtracker.domain.Reminder;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class ICalendarWriterTests {
    @Test void writesEscapedFoldedUtcCalendar() {
        Reminder r=new Reminder(); r.setId(UUID.fromString("b8eead41-e016-4c25-9223-4fdaf3208fab"));
        r.setDueAt(Instant.parse("2027-05-12T14:30:00Z")); r.setMessage("Interview, engineer; team\\lead\n" + "é".repeat(100));
        String ics=new ICalendarWriter().write(List.of(r),Instant.parse("2027-01-01T00:00:00Z"));
        assertThat(ics).startsWith("BEGIN:VCALENDAR\r\nVERSION:2.0\r\n").endsWith("END:VCALENDAR\r\n");
        assertThat(ics).contains("UID:b8eead41-e016-4c25-9223-4fdaf3208fab@jobtracker\r\n", "DTSTART:20270512T143000Z\r\n", "DTEND:20270512T153000Z\r\n", "SUMMARY:Interview\\, engineer\\; team\\\\lead\r\n");
        assertThat(ics.replace("\r\n", "")).doesNotContain("\n", "\r");
        for(String line:ics.split("\r\n")) assertThat(line.getBytes(StandardCharsets.UTF_8).length).isLessThanOrEqualTo(75);
        assertThat(ics).contains("\r\n ");
    }
}
