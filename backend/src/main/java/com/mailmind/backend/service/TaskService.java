package com.mailmind.backend.service;

import com.mailmind.backend.dto.TaskCreateRequestDTO;
import com.mailmind.backend.dto.TaskResponseDTO;
import com.mailmind.backend.dto.TaskUpdateRequestDTO;
import com.mailmind.backend.entity.Email;
import com.mailmind.backend.entity.Task;
import com.mailmind.backend.entity.User;
import com.mailmind.backend.exception.ForbiddenException;
import com.mailmind.backend.exception.ResourceNotFoundException;
import com.mailmind.backend.exception.UnauthorizedException;
import com.mailmind.backend.repository.EmailRepository;
import com.mailmind.backend.repository.TaskRepository;
import com.mailmind.backend.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final EmailRepository emailRepository;
    private final UserRepository userRepository;

    public TaskService(
            TaskRepository taskRepository,
            EmailRepository emailRepository,
            UserRepository userRepository
    ) {
        this.taskRepository = taskRepository;
        this.emailRepository = emailRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<TaskResponseDTO> getTasks(Long ownerId, Boolean completed) {
        List<Task> tasks = (completed != null)
                ? taskRepository.findByOwnerIdAndCompletedOrderByDueDateAscCreatedAtDesc(ownerId, completed)
                : taskRepository.findByOwnerIdOrderByCompletedAscDueDateAscCreatedAtDesc(ownerId);
        return tasks.stream().map(TaskResponseDTO::fromEntity).toList();
    }

    @Transactional(readOnly = true)
    public TaskResponseDTO getTaskById(Long ownerId, Long id) {
        return TaskResponseDTO.fromEntity(findOwnedTaskOrThrow(ownerId, id));
    }

    @Transactional
    public TaskResponseDTO createTask(Long ownerId, TaskCreateRequestDTO request) {
        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new UnauthorizedException("Authenticated user not found"));

        String cleanTitle = request.title().strip();
        if (request.emailId() != null
                && taskRepository.existsByOwnerIdAndSourceEmailIdAndTitleIgnoreCase(ownerId, request.emailId(), cleanTitle)) {
            throw new IllegalArgumentException("A task with this title already exists for this email.");
        }

        Task task = new Task();
        task.setOwner(owner);
        task.setTitle(cleanTitle);
        task.setDescription(
                request.description() != null && !request.description().isBlank()
                        ? request.description().strip()
                        : null
        );
        task.setDueDate(request.dueDate());
        task.setPriority(normalizePriority(request.priority()));
        task.setCompleted(false);

        if (request.emailId() != null) {
            Email email = emailRepository.findById(request.emailId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Source email not found with id: " + request.emailId()
                    ));
            if (email.getOwner() == null || !email.getOwner().getId().equals(ownerId)) {
                throw new ForbiddenException("You do not have permission to link tasks to this email");
            }
            task.setSourceEmail(email);
        }

        return TaskResponseDTO.fromEntity(taskRepository.save(task));
    }

    @Transactional
    public TaskResponseDTO updateTask(Long ownerId, Long id, TaskUpdateRequestDTO request) {
        Task task = findOwnedTaskOrThrow(ownerId, id);
        task.setTitle(request.title().strip());
        task.setDescription(
                request.description() != null && !request.description().isBlank()
                        ? request.description().strip()
                        : null
        );
        task.setDueDate(request.dueDate());
        task.setPriority(normalizePriority(request.priority()));
        if (request.completed() != null) {
            task.setCompleted(request.completed());
        }
        return TaskResponseDTO.fromEntity(taskRepository.save(task));
    }

    @Transactional
    public TaskResponseDTO toggleCompleted(Long ownerId, Long id, Boolean completed) {
        Task task = findOwnedTaskOrThrow(ownerId, id);
        boolean nextState = (completed != null) ? completed : !task.isCompleted();
        task.setCompleted(nextState);
        return TaskResponseDTO.fromEntity(taskRepository.save(task));
    }

    @Transactional
    public void deleteTask(Long ownerId, Long id) {
        Task task = findOwnedTaskOrThrow(ownerId, id);
        taskRepository.delete(task);
    }

    private Task findOwnedTaskOrThrow(Long ownerId, Long id) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + id));
        if (task.getOwner() == null || !task.getOwner().getId().equals(ownerId)) {
            throw new ForbiddenException("You do not have permission to access this task");
        }
        return task;
    }

    private String normalizePriority(String priority) {
        if (priority == null || priority.isBlank()) {
            return "MEDIUM";
        }
        String normalized = priority.strip().toUpperCase();
        return switch (normalized) {
            case "LOW", "MEDIUM", "HIGH" -> normalized;
            default -> "MEDIUM";
        };
    }
}
