package com.mailmind.backend.service;

import com.mailmind.backend.dto.TaskCreateRequestDTO;
import com.mailmind.backend.dto.TaskUpdateRequestDTO;
import com.mailmind.backend.entity.Email;
import com.mailmind.backend.entity.Task;
import com.mailmind.backend.entity.User;
import com.mailmind.backend.exception.ForbiddenException;
import com.mailmind.backend.repository.EmailRepository;
import com.mailmind.backend.repository.TaskRepository;
import com.mailmind.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.net.http.HttpClient;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

/**
 * Explicitly verifies multi-user data isolation:
 * User B (id=2) must receive ForbiddenException (HTTP 403) when attempting
 * to read, mutate, delete, or analyze records owned by User A (id=1).
 */
@ExtendWith(MockitoExtension.class)
class DataIsolationTest {

    @Mock
    private EmailRepository emailRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private HttpClient httpClient;

    private EmailService emailService;
    private TaskService taskService;
    private AiService aiService;

    private User userA;
    private User userB;
    private Email userAEmail;
    private Task userATask;

    @BeforeEach
    void setUp() {
        emailService = new EmailService(emailRepository, userRepository);
        taskService = new TaskService(taskRepository, emailRepository, userRepository);
        aiService = new AiService(
                emailRepository, taskRepository, new LocalEmailIntelligenceService(),
                new ObjectMapper(), httpClient, "local", "", "gpt-4o-mini", ""
        );

        userA = new User();
        userA.setId(1L);
        userA.setEmail("alice@example.com");

        userB = new User();
        userB.setId(2L);
        userB.setEmail("bob@example.com");

        userAEmail = new Email();
        userAEmail.setId(100L);
        userAEmail.setOwner(userA);
        userAEmail.setSubject("Alice's private email");

        userATask = new Task();
        userATask.setId(200L);
        userATask.setOwner(userA);
        userATask.setTitle("Alice's private task");
    }

    @Test
    void userB_cannotReadOrMutateUserAEmail() {
        when(emailRepository.findById(100L)).thenReturn(Optional.of(userAEmail));

        assertThrows(ForbiddenException.class, () -> emailService.getEmailById(userB.getId(), 100L));
        assertThrows(ForbiddenException.class, () -> emailService.toggleImportant(userB.getId(), 100L, true));
        assertThrows(ForbiddenException.class, () -> emailService.markAsRead(userB.getId(), 100L, true));
        assertThrows(ForbiddenException.class, () -> emailService.deleteEmail(userB.getId(), 100L));
    }

    @Test
    void userB_cannotAnalyzeUserAEmail() {
        when(emailRepository.findById(100L)).thenReturn(Optional.of(userAEmail));
        assertThrows(ForbiddenException.class, () -> aiService.analyzeEmail(userB.getId(), 100L));
    }

    @Test
    void userB_cannotReadUpdateToggleOrDeleteUserATask() {
        when(taskRepository.findById(200L)).thenReturn(Optional.of(userATask));

        assertThrows(ForbiddenException.class, () -> taskService.getTaskById(userB.getId(), 200L));
        assertThrows(ForbiddenException.class, () -> taskService.toggleCompleted(userB.getId(), 200L, true));
        assertThrows(ForbiddenException.class, () -> taskService.deleteTask(userB.getId(), 200L));
        assertThrows(ForbiddenException.class, () -> taskService.updateTask(
                userB.getId(), 200L, new TaskUpdateRequestDTO("Tampered", null, null, "HIGH", true)
        ));
    }

    @Test
    void userB_cannotLinkNewTaskToUserAEmail() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(userB));
        when(emailRepository.findById(100L)).thenReturn(Optional.of(userAEmail));

        assertThrows(ForbiddenException.class, () -> taskService.createTask(
                userB.getId(),
                new TaskCreateRequestDTO("Hijack task", null, null, "HIGH", 100L)
        ));
    }
}
