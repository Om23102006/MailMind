package com.mailmind.backend.service;

import com.mailmind.backend.dto.EmailCreateRequestDTO;
import com.mailmind.backend.dto.EmailResponseDTO;
import com.mailmind.backend.entity.Email;
import com.mailmind.backend.entity.User;
import com.mailmind.backend.exception.ResourceNotFoundException;
import com.mailmind.backend.repository.EmailRepository;
import com.mailmind.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

    @Mock
    private EmailRepository emailRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private EmailService emailService;

    private User owner;
    private Email sampleEmail;

    @BeforeEach
    void setUp() {
        owner = new User();
        owner.setId(1L);
        owner.setFullName("Om Sawlani");
        owner.setEmail("om@example.com");

        sampleEmail = new Email();
        sampleEmail.setId(1L);
        sampleEmail.setOwner(owner);
        sampleEmail.setSenderName("Rahul Sharma");
        sampleEmail.setSenderEmail("rahul@example.com");
        sampleEmail.setRecipientEmail("om@example.com");
        sampleEmail.setSubject("Project submission deadline");
        sampleEmail.setBody("Please submit the final report tomorrow.");
        sampleEmail.setCategory("Important");
        sampleEmail.setImportant(false);
        sampleEmail.setRead(false);
        sampleEmail.setFolder("INBOX");
        sampleEmail.setReceivedAt(LocalDateTime.now());
    }

    @Test
    void createEmail_savesAndReturnsDto() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        EmailCreateRequestDTO request = new EmailCreateRequestDTO(
                "  Rahul Sharma  ",
                "rahul@example.com",
                "om@example.com",
                "Project submission",
                "Submit report",
                "Deadline",
                true,
                "inbox"
        );
        when(emailRepository.save(any(Email.class))).thenAnswer(inv -> {
            Email e = inv.getArgument(0);
            e.setId(10L);
            return e;
        });

        EmailResponseDTO result = emailService.createEmail(1L, request);

        assertEquals(10L, result.id());
        assertEquals("Rahul Sharma", result.senderName());
        assertEquals("INBOX", result.folder());
        assertTrue(result.important());
        assertFalse(result.read());
    }

    @Test
    void getEmailById_whenMissing_throwsNotFound() {
        when(emailRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> emailService.getEmailById(1L, 99L));
    }

    @Test
    void toggleImportant_flipsFlagWhenValueNull() {
        when(emailRepository.findById(1L)).thenReturn(Optional.of(sampleEmail));
        when(emailRepository.save(any(Email.class))).thenAnswer(inv -> inv.getArgument(0));

        EmailResponseDTO toggled = emailService.toggleImportant(1L, 1L, null);
        assertTrue(toggled.important());

        EmailResponseDTO toggledBack = emailService.toggleImportant(1L, 1L, false);
        assertFalse(toggledBack.important());
    }

    @Test
    void markAsRead_updatesReadFlag() {
        when(emailRepository.findById(1L)).thenReturn(Optional.of(sampleEmail));
        when(emailRepository.save(any(Email.class))).thenAnswer(inv -> inv.getArgument(0));

        EmailResponseDTO updated = emailService.markAsRead(1L, 1L, true);
        assertTrue(updated.read());
    }

    @Test
    void searchEmails_blankQuery_returnsAllUserEmails() {
        when(emailRepository.findByOwnerIdOrderByReceivedAtDesc(1L)).thenReturn(List.of(sampleEmail));

        List<EmailResponseDTO> results = emailService.searchEmails(1L, "   ");
        assertEquals(1, results.size());
        verify(emailRepository).findByOwnerIdOrderByReceivedAtDesc(1L);
    }

    @Test
    void deleteEmail_deletesExistingOwnedEntity() {
        when(emailRepository.findById(1L)).thenReturn(Optional.of(sampleEmail));
        emailService.deleteEmail(1L, 1L);
        verify(emailRepository).delete(sampleEmail);
    }
}
