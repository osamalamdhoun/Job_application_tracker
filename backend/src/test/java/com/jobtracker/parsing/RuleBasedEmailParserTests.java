package com.jobtracker.parsing;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class RuleBasedEmailParserTests {
    private final EmailParser parser=new RuleBasedEmailParser();
    @Test void classifiesRealisticFixtures() throws Exception {
        try (var in=getClass().getResourceAsStream("/fixtures/emails.tsv")) {
            assertThat(in).isNotNull();
            String text=new String(in.readAllBytes(),StandardCharsets.UTF_8);
            for(String line:text.lines().filter(l -> !l.isBlank()).toList()) {
                String[] fields=line.split("\t",4);
                var result=parser.parse(new EmailParser.Email(fields[1],fields[2],fields[3].replace("\\n","\n")));
                assertThat(result.detectedType()).as(fields[1]+": "+fields[3]).isEqualTo(fields[0]);
                var expectedStatus=switch(fields[0]) { case "INTERVIEW" -> com.jobtracker.domain.ApplicationStatus.INTERVIEW; case "OFFER" -> com.jobtracker.domain.ApplicationStatus.OFFER; case "REJECTION" -> com.jobtracker.domain.ApplicationStatus.REJECTED; case "APPLICATION_CONFIRMATION" -> com.jobtracker.domain.ApplicationStatus.APPLIED; default -> null; };
                assertThat(result.suggestedStatus()).as(fields[1]).isEqualTo(expectedStatus);
            }
            assertThat(text.lines().count()).isGreaterThanOrEqualTo(10);
        }
    }
    @Test void extractsInterviewDetailsAndRequiresExplicitTimezone() {
        var s=parser.parse(new EmailParser.Email("Interview invitation","Acme <jobs@acme.com>","Company: Acme\nPosition: Engineer\nMeet 2027-05-12T16:30:00+02:00 at https://meet.example.com/room."));
        assertThat(s.company()).isEqualTo("Acme"); assertThat(s.title()).isEqualTo("Engineer");
        assertThat(s.interviewAt()).isEqualTo(Instant.parse("2027-05-12T14:30:00Z"));
        assertThat(s.interviewLink()).isEqualTo("https://meet.example.com/room");
        assertThat(parser.parse(new EmailParser.Email("Interview", "x", "May 12, 2027 at 2:30 PM")).interviewAt()).isNull();
        assertThat(parser.parse(new EmailParser.Email("Interview", "x", "May 12, 2027 at 2:30 PM UTC")).interviewAt()).isEqualTo(Instant.parse("2027-05-12T14:30:00Z"));
    }
}
