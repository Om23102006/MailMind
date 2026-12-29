package com.mailmind.backend.service;

import com.mailmind.backend.dto.AiEmailAnalysisDTO;
import com.mailmind.backend.dto.ClassifiedDateDTO;
import com.mailmind.backend.dto.SuggestedTaskDTO;
import com.mailmind.backend.entity.Email;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class LocalEmailIntelligenceService {

    private static final String MODEL_NAME = "local-rule-engine-v2";

    private static final List<String> GREETING_PREFIXES = List.of(
            "hi ", "hello ", "hey ", "dear ", "good morning", "good afternoon",
            "good evening", "greetings"
    );

    private static final List<String> SIGNATURE_MARKERS = List.of(
            "thanks and regards", "thanks & regards", "warm regards", "best regards",
            "kind regards", "with regards", "regards,", "sincerely,", "yours truly",
            "yours sincerely", "thanks,", "thank you,", "cheers,", "best,", "sent from my"
    );

    private static final List<String> URGENT_KEYWORDS = List.of(
            "urgent", "asap", "immediately", "critical", "final reminder",
            "overdue", "action required", "time sensitive", "time-sensitive",
            "security alert", "strict deadline", "last chance", "important"
    );

    private static final List<String> DEADLINE_KEYWORDS = List.of(
            "deadline", "due", "submit", "submission", "by ", "before ",
            "until ", "no later than", "complete", "upload", "finalize"
    );

    private static final List<String> MEETING_KEYWORDS = List.of(
            "meeting", "conference", "discussion", "call",
            "interview", "standup", "sync", "webinar", "zoom", "teams", "google meet"
    );

    private static final List<String> APPOINTMENT_KEYWORDS = List.of(
            "appointment", "slot", "consultation"
    );

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "with", "that", "this", "from", "your", "before",
            "after", "into", "about", "please", "kindly", "will", "have", "been",
            "complete", "submit", "prepare", "send", "review", "project", "meeting",
            "mailmind", "email", "task", "date", "time"
    );

    private static final Pattern BULLET_PREFIX_PATTERN = Pattern.compile(
            "^\\s*(?:[-*•–—]+|\\d+[.)])\\s+"
    );

    private static final Pattern ACTION_VERB_PATTERN = Pattern.compile(
            "\\b(complete|submit|prepare|review|attend|send|upload|verify|schedule|follow[ -]up|register|confirm|finalize|share|update|reply|respond|check|sign)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern DIRECT_ACTION_START_PATTERN = Pattern.compile(
            "^(complete|submit|prepare|review|attend|send|upload|verify|follow[ -]up|register|confirm|finalize|share|update|reply|respond|check|sign)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern LEAD_IN_PATTERN = Pattern.compile(
            "^(please|kindly|could you please|could you|can you please|can you|would you please|would you|make sure to|make sure you|be sure to|don't forget to|do not forget to|remember to|you need to|we need to|i need you to)\\s+",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern TIME_PATTERN = Pattern.compile(
            "\\b(\\d{1,2}(?::\\d{2})?\\s?(?:am|pm)|\\d{1,2}:\\d{2})\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern WITHIN_DAYS_PATTERN = Pattern.compile(
            "\\b(?:within|in)\\s+(\\d{1,3})\\s+days?\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern NEXT_WEEKDAY_PATTERN = Pattern.compile(
            "\\bnext\\s+(monday|tuesday|wednesday|thursday|friday|saturday|sunday)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern BEFORE_WEEKDAY_PATTERN = Pattern.compile(
            "\\b(?:before|by|on|this|until)\\s+(monday|tuesday|wednesday|thursday|friday|saturday|sunday)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern DMY_MONTH_PATTERN = Pattern.compile(
            "\\b(\\d{1,2})(?:st|nd|rd|th)?\\s+(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\\s+(\\d{4})\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern MDY_MONTH_PATTERN = Pattern.compile(
            "\\b(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\\s+(\\d{1,2})(?:st|nd|rd|th)?,?\\s+(\\d{4})\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern ISO_DATE_PATTERN = Pattern.compile(
            "\\b(\\d{4}-\\d{2}-\\d{2})\\b"
    );

    private static final Pattern SLASH_DATE_PATTERN = Pattern.compile(
            "\\b(\\d{1,2}/\\d{1,2}/\\d{4})\\b"
    );

    private static final Pattern MEETING_DATE_TIME_STRIP_PATTERN = Pattern.compile(
            "\\s+(?:is\\s+)?(?:scheduled\\s+)?(?:on|at|for)\\s+.*$",
            Pattern.CASE_INSENSITIVE
    );

    private static final DateTimeFormatter MONTH_NAME_FORMATTER = new DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("d MMMM yyyy")
            .toFormatter(Locale.ENGLISH);

    private static final DateTimeFormatter SHORT_MONTH_FORMATTER = new DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("d MMM yyyy")
            .toFormatter(Locale.ENGLISH);

    private static final DateTimeFormatter DISPLAY_DATE_FORMATTER =
            DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private static final DateTimeFormatter SLASH_DMY_FORMATTER =
            DateTimeFormatter.ofPattern("d/M/yyyy", Locale.ENGLISH);

    public record DetectedDeadline(String label, LocalDate date) {
    }

    public record PriorityAssessment(String priority, String reason) {
    }

    private record TaskCandidate(String title, String sourceSentence) {
    }

    public AiEmailAnalysisDTO analyze(Email email) {
        return analyze(email, false, null);
    }

    public AiEmailAnalysisDTO analyze(Email email, boolean fallbackUsed, String fallbackReason) {
        String subject = email.getSubject() != null ? email.getSubject().strip() : "";
        String rawBody = email.getBody() != null ? email.getBody() : "";
        LocalDate referenceDate = resolveReferenceDate(email.getReceivedAt());

        List<String> cleanedLines = stripGreetingAndSignatureLines(rawBody);
        List<String> sentences = extractSentencesPreservingBullets(cleanedLines);
        String cleanedBody = String.join(" ", sentences).strip();

        // Classify dates per sentence (DEADLINE vs MEETING vs APPOINTMENT vs OTHER)
        List<ClassifiedDateDTO> classifiedDates = classifyDates(sentences, subject, referenceDate);

        // Only task deadlines belong in `deadlines` (not meeting/appointment dates!)
        List<String> deadlineLabels = classifiedDates.stream()
                .filter(cd -> "DEADLINE".equals(cd.type()))
                .map(ClassifiedDateDTO::label)
                .distinct()
                .toList();

        List<DetectedDeadline> taskDeadlines = classifiedDates.stream()
                .filter(cd -> "DEADLINE".equals(cd.type()))
                .map(cd -> new DetectedDeadline(cd.label(), cd.date()))
                .toList();

        List<TaskCandidate> taskCandidates = extractTaskCandidates(sentences);
        List<String> actionItems = taskCandidates.stream()
                .map(TaskCandidate::title)
                .toList();

        List<String> meetingDetails = extractMeetingDetails(sentences, subject, referenceDate);

        PriorityAssessment priorityAssessment = assessPriority(
                email, subject, cleanedBody, classifiedDates, meetingDetails, actionItems, referenceDate
        );

        String summary = buildSummary(subject, sentences, cleanedBody);

        // Build distinct suggested tasks with context-matched deadlines ONLY
        List<SuggestedTaskDTO> suggestedTasks = buildSuggestedTasks(
                taskCandidates, classifiedDates, priorityAssessment.priority(), referenceDate
        );

        // Keep taskDeadlines non-empty fallback context only if explicit deadline keyword exists with no date
        if (deadlineLabels.isEmpty() && taskDeadlines.isEmpty()) {
            String lower = (subject + " " + cleanedBody).toLowerCase(Locale.ENGLISH);
            if (lower.contains("deadline") || lower.contains("due date")) {
                deadlineLabels = List.of("Deadline mentioned (no specific date detected)");
            }
        }

        return new AiEmailAnalysisDTO(
                email.getId(),
                "LOCAL",
                fallbackUsed,
                fallbackReason,
                summary,
                priorityAssessment.priority(),
                priorityAssessment.reason(),
                deadlineLabels,
                actionItems,
                meetingDetails,
                suggestedTasks,
                "",
                MODEL_NAME,
                classifiedDates
        );
    }

    public String stripGreetingAndSignature(String rawBody) {
        return String.join(" ", stripGreetingAndSignatureLines(rawBody))
                .replaceAll("\\s+", " ")
                .strip();
    }

    private List<String> stripGreetingAndSignatureLines(String rawBody) {
        if (rawBody == null || rawBody.isBlank()) {
            return List.of();
        }

        String[] lines = rawBody.replace("\r\n", "\n").replace("\r", "\n").split("\n");
        List<String> kept = new ArrayList<>();
        boolean bodyStarted = false;

        for (String rawLine : lines) {
            String line = rawLine.strip();
            if (line.isEmpty()) {
                continue;
            }

            String lower = line.toLowerCase(Locale.ENGLISH);

            if (!bodyStarted && isGreetingLine(lower)) {
                bodyStarted = true;
                continue;
            }

            if (isSignatureLine(line, lower)) {
                break;
            }

            bodyStarted = true;
            kept.add(line);
        }

        if (kept.isEmpty()) {
            for (String rawLine : lines) {
                String line = rawLine.strip();
                if (!line.isEmpty()) {
                    kept.add(line);
                }
            }
        }

        return kept;
    }

    private List<String> extractSentencesPreservingBullets(List<String> lines) {
        List<String> sentences = new ArrayList<>();
        for (String line : lines) {
            String withoutBullet = BULLET_PREFIX_PATTERN.matcher(line).replaceFirst("").strip();
            if (withoutBullet.length() < 3) {
                continue;
            }
            String[] parts = withoutBullet.split("(?<=[.!?])\\s+");
            for (String part : parts) {
                String cleaned = part.strip();
                if (cleaned.length() >= 3) {
                    sentences.add(cleaned);
                }
            }
        }
        return sentences;
    }

    private boolean isGreetingLine(String lowerLine) {
        if (lowerLine.length() > 60) {
            return false;
        }
        for (String prefix : GREETING_PREFIXES) {
            if (lowerLine.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private boolean isSignatureLine(String line, String lowerLine) {
        if (line.equals("--") || line.equals("---")) {
            return true;
        }
        for (String marker : SIGNATURE_MARKERS) {
            if (lowerLine.startsWith(marker)) {
                return true;
            }
        }
        return false;
    }

    public List<String> splitIntoSentences(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return extractSentencesPreservingBullets(
                List.of(text.replace("\r\n", "\n").replace("\r", "\n").split("\n"))
        );
    }

    public String buildSummary(String subject, List<String> sentences, String cleanedBody) {
        if (sentences.isEmpty()) {
            if (cleanedBody != null && !cleanedBody.isBlank()) {
                return truncate(cleanedBody, 280);
            }
            return subject != null && !subject.isBlank()
                    ? subject
                    : "No readable content found in this email.";
        }

        // Preserve short and medium emails cleanly without dropping key details
        if (sentences.size() <= 4 && cleanedBody.length() <= 420) {
            return String.join(" ", sentences.stream().map(this::ensureSentencePunctuation).toList());
        }

        String subjectLower = subject != null ? subject.toLowerCase(Locale.ENGLISH) : "";
        String[] subjectWords = subjectLower.split("\\W+");

        record ScoredSentence(int index, String text, int score) {
        }

        List<ScoredSentence> scored = new ArrayList<>();
        for (int i = 0; i < sentences.size(); i++) {
            String sentence = sentences.get(i);
            String lower = sentence.toLowerCase(Locale.ENGLISH);
            int score = 0;

            if (i == 0) score += 2;
            if (ACTION_VERB_PATTERN.matcher(sentence).find()) score += 3;
            if (containsAny(lower, URGENT_KEYWORDS)) score += 3;
            if (containsAny(lower, DEADLINE_KEYWORDS)) score += 3;
            if (containsAny(lower, MEETING_KEYWORDS) || containsAny(lower, APPOINTMENT_KEYWORDS)) score += 3;
            if (containsDateKeyword(lower)) score += 2;
            for (String word : subjectWords) {
                if (word.length() >= 4 && lower.contains(word)) {
                    score += 1;
                }
            }
            scored.add(new ScoredSentence(i, sentence, score));
        }

        // Pick up to 4 high-value sentences in original order so requests, deadlines, and meetings all stay
        List<ScoredSentence> top = scored.stream()
                .sorted(Comparator.comparingInt(ScoredSentence::score).reversed()
                        .thenComparingInt(ScoredSentence::index))
                .limit(4)
                .sorted(Comparator.comparingInt(ScoredSentence::index))
                .toList();

        StringBuilder summary = new StringBuilder();
        for (ScoredSentence s : top) {
            String piece = ensureSentencePunctuation(s.text());
            if (!summary.isEmpty()) {
                summary.append(" ");
            }
            summary.append(piece);
        }
        return truncate(summary.toString(), 480);
    }

    public List<ClassifiedDateDTO> classifyDates(List<String> sentences, String subject, LocalDate referenceDate) {
        LocalDate base = referenceDate != null ? referenceDate : LocalDate.now();
        List<ClassifiedDateDTO> classified = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();

        for (String sentence : sentences) {
            List<DetectedDeadline> found = extractDeadlines(sentence, base);
            if (found.isEmpty()) {
                continue;
            }
            String type = classifySentenceDateType(sentence);
            String context = cleanContext(sentence);

            for (DetectedDeadline dl : found) {
                String key = type + "|" + (dl.date() != null ? dl.date() : dl.label());
                if (seen.add(key)) {
                    String label = formatClassifiedLabel(type, context, dl);
                    classified.add(new ClassifiedDateDTO(type, label, dl.date(), context));
                }
            }
        }

        // Also check subject if no dates found in body sentences
        if (classified.isEmpty() && subject != null && !subject.isBlank()) {
            List<DetectedDeadline> found = extractDeadlines(subject, base);
            String type = classifySentenceDateType(subject);
            for (DetectedDeadline dl : found) {
                String key = type + "|" + (dl.date() != null ? dl.date() : dl.label());
                if (seen.add(key)) {
                    classified.add(new ClassifiedDateDTO(
                            type,
                            formatClassifiedLabel(type, cleanContext(subject), dl),
                            dl.date(),
                            cleanContext(subject)
                    ));
                }
            }
        }

        return classified;
    }

    private String classifySentenceDateType(String sentence) {
        String lower = sentence.toLowerCase(Locale.ENGLISH);
        boolean hasAppointment = containsAny(lower, APPOINTMENT_KEYWORDS);
        boolean hasMeeting = containsAny(lower, MEETING_KEYWORDS);
        boolean hasDeadline = containsAny(lower, DEADLINE_KEYWORDS);

        if (hasAppointment && !hasDeadline) {
            return "APPOINTMENT";
        }
        if (hasMeeting && !startsWithDirectAction(sentence)) {
            return "MEETING";
        }
        if (hasDeadline) {
            return "DEADLINE";
        }
        if (hasMeeting) {
            return "MEETING";
        }
        if (hasAppointment) {
            return "APPOINTMENT";
        }
        return "OTHER";
    }

    private String formatClassifiedLabel(String type, String context, DetectedDeadline dl) {
        String dateText = dl.date() != null ? dl.date().format(DISPLAY_DATE_FORMATTER) : dl.label();
        return switch (type) {
            case "DEADLINE" -> context + " (" + dateText + ")";
            case "MEETING" -> "Meeting: " + dateText;
            case "APPOINTMENT" -> "Appointment: " + dateText;
            default -> dateText;
        };
    }

    public List<DetectedDeadline> extractDeadlines(String text, LocalDate referenceDate) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        LocalDate base = referenceDate != null ? referenceDate : LocalDate.now();
        List<DetectedDeadline> results = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();

        if (Pattern.compile("\\btoday\\b", Pattern.CASE_INSENSITIVE).matcher(text).find()) {
            addDeadline(results, seen, "Today (" + base.format(DISPLAY_DATE_FORMATTER) + ")", base);
        }

        if (Pattern.compile("\\btomorrow\\b", Pattern.CASE_INSENSITIVE).matcher(text).find()) {
            LocalDate tomorrow = base.plusDays(1);
            addDeadline(results, seen, "Tomorrow (" + tomorrow.format(DISPLAY_DATE_FORMATTER) + ")", tomorrow);
        }

        Matcher withinMatcher = WITHIN_DAYS_PATTERN.matcher(text);
        while (withinMatcher.find()) {
            try {
                int days = Integer.parseInt(withinMatcher.group(1));
                if (days >= 1 && days <= 365) {
                    LocalDate target = base.plusDays(days);
                    String phrase = withinMatcher.group(0).strip();
                    addDeadline(results, seen, capitalize(phrase) + " (" + target.format(DISPLAY_DATE_FORMATTER) + ")", target);
                }
            } catch (NumberFormatException ignored) {
                // Skip malformed number safely
            }
        }

        Matcher nextWeekday = NEXT_WEEKDAY_PATTERN.matcher(text);
        while (nextWeekday.find()) {
            DayOfWeek dow = parseDayOfWeek(nextWeekday.group(1));
            if (dow != null) {
                LocalDate target = base.with(TemporalAdjusters.next(dow));
                String phrase = nextWeekday.group(0).strip();
                addDeadline(results, seen, capitalize(phrase) + " (" + target.format(DISPLAY_DATE_FORMATTER) + ")", target);
            }
        }

        Matcher beforeWeekday = BEFORE_WEEKDAY_PATTERN.matcher(text);
        while (beforeWeekday.find()) {
            String fullMatch = beforeWeekday.group(0).strip();
            if (fullMatch.toLowerCase(Locale.ENGLISH).startsWith("next ")) {
                continue;
            }
            DayOfWeek dow = parseDayOfWeek(beforeWeekday.group(1));
            if (dow != null) {
                LocalDate target = base.with(TemporalAdjusters.nextOrSame(dow));
                addDeadline(results, seen, capitalize(fullMatch) + " (" + target.format(DISPLAY_DATE_FORMATTER) + ")", target);
            }
        }

        Matcher dmyMatcher = DMY_MONTH_PATTERN.matcher(text);
        while (dmyMatcher.find()) {
            String raw = dmyMatcher.group(1) + " " + dmyMatcher.group(2) + " " + dmyMatcher.group(3);
            LocalDate parsed = tryParseMonthDate(raw);
            if (parsed != null) {
                addDeadline(results, seen, parsed.format(DISPLAY_DATE_FORMATTER), parsed);
            }
        }

        Matcher mdyMatcher = MDY_MONTH_PATTERN.matcher(text);
        while (mdyMatcher.find()) {
            String raw = mdyMatcher.group(2) + " " + mdyMatcher.group(1) + " " + mdyMatcher.group(3);
            LocalDate parsed = tryParseMonthDate(raw);
            if (parsed != null) {
                addDeadline(results, seen, parsed.format(DISPLAY_DATE_FORMATTER), parsed);
            }
        }

        Matcher isoMatcher = ISO_DATE_PATTERN.matcher(text);
        while (isoMatcher.find()) {
            try {
                LocalDate parsed = LocalDate.parse(isoMatcher.group(1));
                addDeadline(results, seen, parsed.format(DISPLAY_DATE_FORMATTER), parsed);
            } catch (DateTimeParseException ignored) {
                // Skip invalid ISO dates such as 2026-99-99
            }
        }

        Matcher slashMatcher = SLASH_DATE_PATTERN.matcher(text);
        while (slashMatcher.find()) {
            try {
                LocalDate parsed = LocalDate.parse(slashMatcher.group(1), SLASH_DMY_FORMATTER);
                addDeadline(results, seen, parsed.format(DISPLAY_DATE_FORMATTER), parsed);
            } catch (DateTimeParseException ignored) {
                // Skip ambiguous or invalid numeric dates safely
            }
        }

        return results;
    }

    private void addDeadline(List<DetectedDeadline> list, Set<String> seen, String label, LocalDate date) {
        String key = date != null ? date.toString() : label.toLowerCase(Locale.ENGLISH);
        if (seen.add(key)) {
            list.add(new DetectedDeadline(label, date));
        }
    }

    private LocalDate tryParseMonthDate(String normalizedDmy) {
        try {
            return LocalDate.parse(normalizedDmy, MONTH_NAME_FORMATTER);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDate.parse(normalizedDmy, SHORT_MONTH_FORMATTER);
            } catch (DateTimeParseException ignoredAgain) {
                return null;
            }
        }
    }

    private DayOfWeek parseDayOfWeek(String word) {
        try {
            return DayOfWeek.valueOf(word.strip().toUpperCase(Locale.ENGLISH));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public List<String> extractActionItems(List<String> sentences) {
        return extractTaskCandidates(sentences).stream()
                .map(TaskCandidate::title)
                .toList();
    }

    private List<TaskCandidate> extractTaskCandidates(List<String> sentences) {
        Map<String, TaskCandidate> unique = new LinkedHashMap<>();
        for (String sentence : sentences) {
            if (!ACTION_VERB_PATTERN.matcher(sentence).find()) {
                continue;
            }

            // Skip informational meeting/appointment sentences unless they start with a clear user task verb
            if (isInformationalMeetingSentence(sentence)) {
                continue;
            }

            String cleaned = cleanActionSentence(sentence);
            if (cleaned.length() < 8) {
                continue;
            }

            String key = cleaned.toLowerCase(Locale.ENGLISH).replaceAll("[^a-z0-9 ]", "").strip();
            unique.putIfAbsent(key, new TaskCandidate(truncate(cleaned, 180), sentence));
        }
        return new ArrayList<>(unique.values());
    }

    private boolean isInformationalMeetingSentence(String sentence) {
        String lower = sentence.toLowerCase(Locale.ENGLISH);
        boolean mentionsMeeting = containsAny(lower, MEETING_KEYWORDS) || containsAny(lower, APPOINTMENT_KEYWORDS);
        if (!mentionsMeeting) {
            return false;
        }
        // Keep sentences like "Send the presentation before the meeting." or "Attend the review meeting."
        return !startsWithDirectAction(sentence);
    }

    private boolean startsWithDirectAction(String sentence) {
        String stripped = LEAD_IN_PATTERN.matcher(sentence.strip()).replaceFirst("");
        return DIRECT_ACTION_START_PATTERN.matcher(stripped).find();
    }

    private String cleanActionSentence(String sentence) {
        String cleaned = BULLET_PREFIX_PATTERN.matcher(sentence.strip()).replaceFirst("");
        cleaned = LEAD_IN_PATTERN.matcher(cleaned).replaceFirst("");
        cleaned = cleaned.replaceAll("[.!?]+$", "").strip();
        return capitalize(cleaned);
    }

    private List<SuggestedTaskDTO> buildSuggestedTasks(
            List<TaskCandidate> candidates,
            List<ClassifiedDateDTO> classifiedDates,
            String overallPriority,
            LocalDate referenceDate
    ) {
        List<SuggestedTaskDTO> tasks = new ArrayList<>();
        Set<String> seenTitles = new LinkedHashSet<>();

        List<ClassifiedDateDTO> deadlines = classifiedDates.stream()
                .filter(cd -> "DEADLINE".equals(cd.type()) && cd.date() != null)
                .toList();

        for (TaskCandidate candidate : candidates) {
            String normalizedTitle = candidate.title().toLowerCase(Locale.ENGLISH)
                    .replaceAll("[^a-z0-9 ]", "").strip();
            if (!seenTitles.add(normalizedTitle)) {
                continue;
            }

            LocalDate taskDueDate = resolveTaskDueDate(candidate, deadlines, referenceDate);
            String taskPriority = inferTaskPriority(candidate.sourceSentence(), taskDueDate, overallPriority, referenceDate);

            tasks.add(new SuggestedTaskDTO(candidate.title(), taskDueDate, taskPriority, false));
        }
        return tasks;
    }

    private LocalDate resolveTaskDueDate(
            TaskCandidate candidate,
            List<ClassifiedDateDTO> deadlines,
            LocalDate referenceDate
    ) {
        // 1. Direct date inside this exact task sentence (if it's a deadline sentence)
        List<DetectedDeadline> direct = extractDeadlines(candidate.sourceSentence(), referenceDate);
        if (!direct.isEmpty() && direct.get(0).date() != null) {
            return direct.get(0).date();
        }

        // 2. Match topic keywords against classified DEADLINE sentences only (never meeting dates!)
        Set<String> taskTokens = extractContentTokens(candidate.title());
        for (ClassifiedDateDTO dl : deadlines) {
            Set<String> deadlineTokens = extractContentTokens(dl.context());
            for (String token : taskTokens) {
                if (deadlineTokens.contains(token)) {
                    return dl.date();
                }
            }
        }

        return null;
    }

    private String inferTaskPriority(String sentence, LocalDate dueDate, String overallPriority, LocalDate referenceDate) {
        String lower = sentence.toLowerCase(Locale.ENGLISH);
        if (containsAny(lower, URGENT_KEYWORDS)) {
            return "HIGH";
        }
        if (dueDate != null && referenceDate != null) {
            long daysUntil = ChronoUnit.DAYS.between(referenceDate, dueDate);
            if (daysUntil <= 2) {
                return "HIGH";
            }
        }
        return overallPriority != null ? overallPriority : "MEDIUM";
    }

    private Set<String> extractContentTokens(String text) {
        Set<String> tokens = new LinkedHashSet<>();
        if (text == null) {
            return tokens;
        }
        for (String word : text.toLowerCase(Locale.ENGLISH).split("[^a-z0-9]+")) {
            if (word.length() >= 4 && !STOP_WORDS.contains(word)) {
                tokens.add(word);
            }
        }
        return tokens;
    }

    public List<String> extractMeetingDetails(List<String> sentences, String subject) {
        return extractMeetingDetails(sentences, subject, LocalDate.now());
    }

    public List<String> extractMeetingDetails(List<String> sentences, String subject, LocalDate referenceDate) {
        Set<String> meetings = new LinkedHashSet<>();
        for (String sentence : sentences) {
            String lower = sentence.toLowerCase(Locale.ENGLISH);
            if (!containsAny(lower, MEETING_KEYWORDS) && !containsAny(lower, APPOINTMENT_KEYWORDS)) {
                continue;
            }
            // Skip pure task lines like "Send the presentation before the meeting."
            if (startsWithDirectAction(sentence) && !lower.contains("attend")) {
                continue;
            }

            List<DetectedDeadline> dates = extractDeadlines(sentence, referenceDate);
            Matcher timeMatcher = TIME_PATTERN.matcher(sentence);
            String foundTime = timeMatcher.find() ? timeMatcher.group(1).toUpperCase(Locale.ENGLISH) : null;
            String foundDate = !dates.isEmpty() && dates.get(0).date() != null
                    ? dates.get(0).date().format(DISPLAY_DATE_FORMATTER)
                    : null;

            String contextTitle = MEETING_DATE_TIME_STRIP_PATTERN.matcher(cleanContext(sentence))
                    .replaceFirst("")
                    .strip();
            if (contextTitle.isBlank()) {
                contextTitle = cleanContext(sentence);
            }

            StringBuilder formatted = new StringBuilder(truncate(contextTitle, 140));
            if (foundDate != null || foundTime != null) {
                formatted.append(" — ");
                if (foundDate != null) {
                    formatted.append("Date: ").append(foundDate);
                }
                if (foundTime != null) {
                    if (foundDate != null) {
                        formatted.append(", ");
                    }
                    formatted.append("Time: ").append(foundTime);
                }
            }
            meetings.add(formatted.toString());
        }

        if (meetings.isEmpty() && subject != null && containsAny(subject.toLowerCase(Locale.ENGLISH), MEETING_KEYWORDS)) {
            meetings.add(subject.strip());
        }
        return new ArrayList<>(meetings);
    }

    public PriorityAssessment assessPriority(
            Email email,
            String subject,
            String cleanedBody,
            List<ClassifiedDateDTO> classifiedDates,
            List<String> meetings,
            List<String> actionItems,
            LocalDate referenceDate
    ) {
        String combined = (subject + " " + cleanedBody).toLowerCase(Locale.ENGLISH);
        LocalDate base = referenceDate != null ? referenceDate : LocalDate.now();
        List<String> highReasons = new ArrayList<>();
        List<String> mediumReasons = new ArrayList<>();

        for (String keyword : URGENT_KEYWORDS) {
            if (combined.contains(keyword)) {
                highReasons.add("contains urgent/important keyword \"" + keyword + "\"");
                break;
            }
        }

        if (email.isImportant()) {
            highReasons.add("marked as Important");
        }

        for (ClassifiedDateDTO cd : classifiedDates) {
            if ("DEADLINE".equals(cd.type()) && cd.date() != null) {
                long daysUntil = ChronoUnit.DAYS.between(base, cd.date());
                if (daysUntil <= 2) {
                    highReasons.add("time-sensitive deadline detected (" + cd.date().format(DISPLAY_DATE_FORMATTER) + ")");
                    break;
                } else {
                    mediumReasons.add("upcoming deadline detected (" + cd.date().format(DISPLAY_DATE_FORMATTER) + ")");
                    break;
                }
            }
        }

        if (!meetings.isEmpty()) {
            mediumReasons.add("contains meeting or scheduling details");
        }
        if (!actionItems.isEmpty()) {
            mediumReasons.add("contains " + actionItems.size() + " actionable request(s)");
        }

        if (!highReasons.isEmpty()) {
            return new PriorityAssessment("HIGH", capitalize(String.join("; ", highReasons)) + ".");
        }
        if (!mediumReasons.isEmpty()) {
            return new PriorityAssessment("MEDIUM", capitalize(String.join("; ", mediumReasons)) + ".");
        }
        return new PriorityAssessment("LOW", "No urgent keywords, deadlines, or meetings detected.");
    }

    private LocalDate resolveReferenceDate(LocalDateTime receivedAt) {
        return receivedAt != null ? receivedAt.toLocalDate() : LocalDate.now();
    }

    private boolean containsAny(String lowerText, List<String> keywords) {
        for (String keyword : keywords) {
            if (lowerText.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private boolean containsDateKeyword(String lowerText) {
        return lowerText.contains("today")
                || lowerText.contains("tomorrow")
                || lowerText.contains("deadline")
                || lowerText.contains("due")
                || lowerText.contains("before ")
                || lowerText.contains("next ")
                || lowerText.contains("within ");
    }

    private String cleanContext(String sentence) {
        return BULLET_PREFIX_PATTERN.matcher(sentence.strip())
                .replaceFirst("")
                .replaceAll("[.!?]+$", "")
                .strip();
    }

    private String ensureSentencePunctuation(String sentence) {
        String s = sentence.strip();
        if (s.endsWith(".") || s.endsWith("!") || s.endsWith("?")) {
            return s;
        }
        return s + ".";
    }

    private String capitalize(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }

    private String truncate(String value, int maxLen) {
        if (value == null || value.length() <= maxLen) {
            return value;
        }
        return value.substring(0, maxLen - 3).strip() + "...";
    }
}
