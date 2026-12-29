package com.mailmind.backend.service;

import com.mailmind.backend.dto.AiEmailAnalysisDTO;
import com.mailmind.backend.entity.Email;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalEmailIntelligenceServiceTest {

    private final LocalEmailIntelligenceService service = new LocalEmailIntelligenceService();

    private Email buildEmail(String subject, String body, boolean important, LocalDate receivedDate) {
        Email email = new Email();
        email.setId(1L);
        email.setSenderName("Rahul Sharma");
        email.setSenderEmail("rahul@example.com");
        email.setRecipientEmail("om@example.com");
        email.setSubject(subject);
        email.setBody(body);
        email.setImportant(important);
        email.setReceivedAt(receivedDate.atTime(9, 30));
        return email;
    }

    @Test
    void summarize_stripsGreetingAndSignature() {
        Email email = buildEmail(
                "Project Report",
                "Hi Om,\n\nPlease complete the final project report before Friday. Upload the PDF to the portal.\n\nBest regards,\nRahul Sharma",
                false,
                LocalDate.of(2026, 12, 21) // Monday
        );

        AiEmailAnalysisDTO result = service.analyze(email);

        assertEquals("LOCAL", result.analysisMode());
        assertFalse(result.summary().toLowerCase().contains("hi om"));
        assertFalse(result.summary().toLowerCase().contains("best regards"));
        assertTrue(result.summary().contains("project report"));
    }

    @Test
    void extractDeadlines_parsesRelativeAndExplicitDatesSafely() {
        String text = "Submit today. Send slides tomorrow. Demo next Monday. "
                + "Final exam on 28 December 2026. Finish before Friday. Reply within 3 days. Ignore 2026-99-99.";
        LocalDate monday = LocalDate.of(2026, 12, 21);

        List<LocalEmailIntelligenceService.DetectedDeadline> deadlines = service.extractDeadlines(text, monday);
        List<LocalDate> dates = deadlines.stream()
                .map(LocalEmailIntelligenceService.DetectedDeadline::date)
                .toList();

        assertTrue(dates.contains(LocalDate.of(2026, 12, 21))); // Today
        assertTrue(dates.contains(LocalDate.of(2026, 12, 22))); // Tomorrow
        assertTrue(dates.contains(LocalDate.of(2026, 12, 24))); // Within 3 days
        assertTrue(dates.contains(LocalDate.of(2026, 12, 25))); // Before Friday
        assertTrue(dates.contains(LocalDate.of(2026, 12, 28))); // Next Monday & 28 December 2026
    }

    @Test
    void extractActionItems_identifiesActionableSentences() {
        Email email = buildEmail(
                "Sprint checklist",
                "Hello team,\nPlease review the pull request. Prepare the demo slides. Have a nice weekend.\nThanks,\nLead",
                false,
                LocalDate.of(2026, 12, 21)
        );

        AiEmailAnalysisDTO result = service.analyze(email);

        assertEquals(2, result.actionItems().size());
        assertTrue(result.actionItems().stream().anyMatch(s -> s.toLowerCase().contains("review the pull request")));
        assertTrue(result.actionItems().stream().anyMatch(s -> s.toLowerCase().contains("prepare the demo slides")));
        assertEquals(2, result.suggestedTasks().size());
    }

    @Test
    void extractMeetingDetails_detectsMeetingsAndTimes() {
        Email email = buildEmail(
                "Interview Schedule",
                "Hi Om,\nYour technical interview call is scheduled for tomorrow at 10:30 AM on Google Meet.\nRegards,\nHR",
                false,
                LocalDate.of(2026, 12, 21)
        );

        AiEmailAnalysisDTO result = service.analyze(email);

        assertFalse(result.meetingDetails().isEmpty());
        assertTrue(result.meetingDetails().get(0).contains("10:30 AM"));
    }

    @Test
    void assessPriority_classifiesHighMediumLowWithReason() {
        LocalDate base = LocalDate.of(2026, 12, 21);

        Email highEmail = buildEmail(
                "Urgent: Submit report tomorrow",
                "Please submit the final report tomorrow.",
                false,
                base
        );
        AiEmailAnalysisDTO high = service.analyze(highEmail);
        assertEquals("HIGH", high.priority());
        assertFalse(high.priorityReason().isBlank());

        Email mediumEmail = buildEmail(
                "Team sync",
                "We have a meeting scheduled next Monday to discuss milestones.",
                false,
                base
        );
        AiEmailAnalysisDTO medium = service.analyze(mediumEmail);
        assertEquals("MEDIUM", medium.priority());

        Email lowEmail = buildEmail(
                "Weekend newsletter",
                "Hope you are doing well. Here are some interesting Java articles to read whenever you are free.",
                false,
                base
        );
        AiEmailAnalysisDTO low = service.analyze(lowEmail);
        assertEquals("LOW", low.priority());
    }

    @Test
    void analyze_mailMindReviewEmail_accuratelySeparatesDeadlinesMeetingsAndTasks() {
        Email email = buildEmail(
                "Urgent: MailMind Project Documentation and Review",
                """
                        Hi Om,

                        - Complete MailMind project documentation.
                        - Submit documentation by 30 December 2026.
                        - Project review meeting on 29 December 2026 at 11:00 AM.
                        - Prepare the presentation.
                        - Send the presentation before the meeting.

                        Best regards,
                        Rahul Sharma
                        """,
                false,
                LocalDate.of(2026, 12, 28)
        );

        AiEmailAnalysisDTO result = service.analyze(email);

        // 1. Mode & Priority
        assertEquals("LOCAL", result.analysisMode());
        assertEquals("HIGH", result.priority());

        // 2. Summary preserves both documentation and meeting details
        String summaryLower = result.summary().toLowerCase();
        assertTrue(summaryLower.contains("documentation"));
        assertTrue(summaryLower.contains("30 december 2026"));
        assertTrue(summaryLower.contains("meeting"));
        assertTrue(summaryLower.contains("29 december 2026"));

        // 3. Date classification separates deadline (30 Dec) from meeting (29 Dec)
        assertTrue(result.deadlines().stream().anyMatch(d -> d.contains("30 Dec 2026")));
        assertFalse(result.deadlines().stream().anyMatch(d -> d.contains("29 Dec 2026")));
        assertTrue(result.classifiedDates().stream()
                .anyMatch(cd -> "DEADLINE".equals(cd.type()) && LocalDate.of(2026, 12, 30).equals(cd.date())));
        assertTrue(result.classifiedDates().stream()
                .anyMatch(cd -> "MEETING".equals(cd.type()) && LocalDate.of(2026, 12, 29).equals(cd.date())));

        // 4. Meeting details extract title/context, date, and time
        assertFalse(result.meetingDetails().isEmpty());
        String meeting = result.meetingDetails().get(0);
        assertTrue(meeting.toLowerCase().contains("project review meeting"));
        assertTrue(meeting.contains("29 Dec 2026"));
        assertTrue(meeting.contains("11:00 AM"));

        // 5. Meeting sentence is NOT classified as an action item
        assertFalse(result.actionItems().stream()
                .anyMatch(item -> item.toLowerCase().startsWith("project review meeting")));

        // 6. Distinct suggested tasks without duplicates
        assertEquals(4, result.suggestedTasks().size());
        assertTrue(result.suggestedTasks().stream()
                .anyMatch(t -> t.title().toLowerCase().contains("complete mailmind project documentation")
                        && LocalDate.of(2026, 12, 30).equals(t.dueDate())));
        assertTrue(result.suggestedTasks().stream()
                .anyMatch(t -> t.title().toLowerCase().contains("submit documentation")
                        && LocalDate.of(2026, 12, 30).equals(t.dueDate())));
        assertTrue(result.suggestedTasks().stream()
                .anyMatch(t -> t.title().toLowerCase().contains("prepare the presentation")
                        && t.dueDate() == null));
        assertTrue(result.suggestedTasks().stream()
                .anyMatch(t -> t.title().toLowerCase().contains("send the presentation before the meeting")
                        && t.dueDate() == null));
    }
}
