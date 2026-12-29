package com.mailmind.backend.service;

import com.mailmind.backend.dto.TaskCreateRequestDTO;
import com.mailmind.backend.dto.TaskResponseDTO;
import com.mailmind.backend.dto.TaskUpdateRequestDTO;
import com.mailmind.backend.entity.Email;
import com.mailmind.backend.entity.Task;
import com.mailmind.backend.entity.User;
import com.mailmind.backend.exception.ResourceNotFoundException;
import com.mailmind.backend.repository.EmailRepository;
import com.mailmind.backend.repository.TaskRepository;
import com.mailmind.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private EmailRepository emailRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private TaskService taskService;

    private User owner;

    @BeforeEach
    void setUp() {
        owner = new User();
        owner.setId(1L);
        owner.setFullName("Om Sawlani");
        owner.setEmail("om@example.com");
    }

    @Test
    void createTask_normalizesPriorityAndLinksOwnedSourceEmail() {
        Email email = new Email();
        email.setId(5L);
        email.setOwner(owner);
        email.setSenderName("Placement Cell");
        email.setSubject("Placement drive");

        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(emailRepository.findById(5L)).thenReturn(Optional.of(email));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> {
            Task t = inv.getArgument(0);
            t.setId(2L);
            return t;
        });

        TaskCreateRequestDTO request = new TaskCreateRequestDTO(
                "Register for drive",
                "Complete Google form",
                LocalDate.of(2026, 12, 30),
                "high",
                5L
        );

        TaskResponseDTO result = taskService.createTask(1L, request);

        assertEquals(2L, result.id());
        assertEquals("HIGH", result.priority());
        assertEquals(5L, result.emailId());
        assertEquals("Placement Cell", result.emailSenderName());
        assertFalse(result.completed());
    }

    @Test
    void createTask_withMissingEmail_throwsNotFound() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(emailRepository.findById(404L)).thenReturn(Optional.empty());
        TaskCreateRequestDTO request = new TaskCreateRequestDTO("Follow up", null, null, "INVALID", 404L);

        assertThrows(ResourceNotFoundException.class, () -> taskService.createTask(1L, request));
    }

    @Test
    void createTask_duplicateForSameEmailAndUser_throwsBadRequest() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(taskRepository.existsByOwnerIdAndSourceEmailIdAndTitleIgnoreCase(1L, 5L, "Register for drive"))
                .thenReturn(true);
        TaskCreateRequestDTO request = new TaskCreateRequestDTO("Register for drive", null, null, "HIGH", 5L);

        assertThrows(IllegalArgumentException.class, () -> taskService.createTask(1L, request));
    }

    @Test
    void updateTask_updatesOwnedTask() {
        Task task = new Task();
        task.setId(3L);
        task.setOwner(owner);
        task.setTitle("Old title");
        when(taskRepository.findById(3L)).thenReturn(Optional.of(task));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        TaskResponseDTO updated = taskService.updateTask(
                1L, 3L,
                new TaskUpdateRequestDTO("New title", "Updated notes", LocalDate.of(2026, 12, 31), "high", true)
        );
        assertEquals("New title", updated.title());
        assertEquals("HIGH", updated.priority());
        assertTrue(updated.completed());
    }

    @Test
    void toggleCompleted_flipsState() {
        Task task = new Task();
        task.setId(3L);
        task.setOwner(owner);
        task.setTitle("Review notes");
        task.setCompleted(false);

        when(taskRepository.findById(3L)).thenReturn(Optional.of(task));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        TaskResponseDTO updated = taskService.toggleCompleted(1L, 3L, null);
        assertTrue(updated.completed());
    }

    @Test
    void deleteTask_removesExistingOwnedTask() {
        Task task = new Task();
        task.setId(3L);
        task.setOwner(owner);
        when(taskRepository.findById(3L)).thenReturn(Optional.of(task));

        taskService.deleteTask(1L, 3L);
        verify(taskRepository).delete(task);
    }
}
