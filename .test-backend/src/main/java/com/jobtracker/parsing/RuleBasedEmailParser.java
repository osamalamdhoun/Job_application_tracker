package com.jobtracker.parsing;
import com.jobtracker.domain.ApplicationStatus;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.regex.*;
import org.springframework.stereotype.Component;

@Component
public class RuleBasedEmailParser implements EmailParser {
    interface Rule { boolean matches(String text); String type(); ApplicationStatus status(); }
    private record KeywordRule(String type, ApplicationStatus status, Pattern pattern) implements Rule {
        public boolean matches(String text) { return pattern.matcher(text).find(); }
    }
    private final List<Rule> rules = List.of(
        rule("REJECTION", ApplicationStatus.REJECTED, "\\b(unfortunately|regret to inform|not (?:be )?moving forward|other candidates|unsuccessful)\\b"),
        rule("OFFER", ApplicationStatus.OFFER, "\\b(offer of employment|offer you (?:the|a) (?:position|role)|pleased to offer|job offer)\\b"),
        rule("INTERVIEW", ApplicationStatus.INTERVIEW, "\\b(interview|video call|phone screen|screening call)\\b"),
        rule("APPLICATION_CONFIRMATION", ApplicationStatus.APPLIED, "\\b(application (?:has been |was )?received|received your application|thank you for applying|thanks for applying)\\b")
    );
    private static Rule rule(String type, ApplicationStatus status, String regex) { return new KeywordRule(type,status,Pattern.compile(regex,Pattern.CASE_INSENSITIVE)); }
    private static String group(String text, String regex) { Matcher m=Pattern.compile(regex,Pattern.CASE_INSENSITIVE | Pattern.MULTILINE).matcher(text); return m.find()?m.group(1).trim():null; }
    public Suggestion parse(Email email) {
        String text = Objects.toString(email.subject(), "") + "\n" + Objects.toString(email.body(), "");
        Rule match=rules.stream().filter(r -> r.matches(text)).findFirst().orElse(null);
        String company=group(text,"^\\s*company\\s*:\\s*([^\\r\\n]+)");
        String title=group(text,"^\\s*(?:position|role|job title)\\s*:\\s*([^\\r\\n]+)");
        if(company==null) company=group(Objects.toString(email.from(), ""), "^\\s*([^<>@]+?)\\s*<[^>]+>");
        if(title==null) title=group(text,"(?:interview|application|offer) for (?:the )?([^\\r\\n,.]+?)(?: position| role| at |\\r?$)");
        String link=group(text,"(https?://[^\\s<>\\\"]+)");
        if(link!=null) link=link.replaceAll("[.,;)]$", "");
        Instant interviewAt=null;
        String iso=group(text,"\\b(\\d{4}-\\d{2}-\\d{2}[T ]\\d{2}:\\d{2}(?::\\d{2})?(?:Z|[+-]\\d{2}:\\d{2}))\\b");
        if(iso!=null) try { interviewAt=OffsetDateTime.parse(iso.replace(' ','T')).toInstant(); } catch(DateTimeParseException ignored) { }
        if(interviewAt==null) {
            String date=group(text,"\\b((?:January|February|March|April|May|June|July|August|September|October|November|December) \\d{1,2},? \\d{4} (?:at )?\\d{1,2}:\\d{2} ?(?:AM|PM) (?:UTC|GMT))\\b");
            if(date!=null) try {
                String normalized=date.replaceAll(",", "").replaceAll("(?i) at ", " ").replaceAll("(?i) ?(AM|PM)", " $1").replaceAll("(?i) GMT$", " UTC");
                var fmt=new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("MMMM d yyyy h:mm a z").toFormatter(Locale.ENGLISH);
                interviewAt=ZonedDateTime.parse(normalized,fmt).toInstant();
            } catch(DateTimeParseException ignored) { }
        }
        return new Suggestion(match==null?"UNKNOWN":match.type(),company,title,match==null?null:match.status(),interviewAt,link,match==null?0.0:(interviewAt!=null && match.status()==ApplicationStatus.INTERVIEW?0.9:0.7),null);
    }
}
