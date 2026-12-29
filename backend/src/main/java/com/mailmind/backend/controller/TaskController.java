package com.mailmind.backend.controller;

import com.mailmind.backend.dto.TaskCreateRequestDTO;
import com.mailmind.backend.dto.TaskResponseDTO;
import com.mailmind.backend.dto.TaskUpdateRequestDTO;
import com.mailmind.backend.security.AuthenticatedUser;
import com.mailmind.backend.security.CurrentUserProvider;
import com.mailmind.backend.service.TaskService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final TaskService taskService;
    private final CurrentUserProvider currentUserProvider;

    public TaskController(TaskService taskService, CurrentUserProvider currentUserProvider) {
        this.taskService = taskService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping
    public ResponseEntity<List<TaskResponseDTO>> getTasks(
            @RequestParam(required = false) Boolean completed,
            HttpServletRequest httpRequest
    ) {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser(httpRequest);
        return ResponseEntity.ok(taskService.getTasks(user.id(), completed));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TaskResponseDTO> getTaskById(
            @PathVariable Long id,
            HttpServletRequest httpRequest
    ) {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser(httpRequest);
        return ResponseEntity.ok(taskService.getTaskById(user.id(), id));
    }

    @PostMapping
    public ResponseEntity<TaskResponseDTO> createTask(
            @Valid @RequestBody TaskCreateRequestDTO request,
            HttpServletRequest httpRequest
    ) {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser(httpRequest);
        TaskResponseDTO created = taskService.createTask(user.id(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<TaskResponseDTO> updateTask(
            @PathVariable Long id,
            @Valid @RequestBody TaskUpdateRequestDTO request,
            HttpServletRequest httpRequest
    ) {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser(httpRequest);
        return ResponseEntity.ok(taskService.updateTask(user.id(), id, request));
    }

    @PatchMapping("/{id}/complete")
    public ResponseEntity<TaskResponseDTO> toggleCompleted(
            @PathVariable Long id,
            @RequestParam(required = false) Boolean value,
            HttpServletRequest httpRequest
    ) {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser(httpRequest);
        return ResponseEntity.ok(taskService.toggleCompleted(user.id(), id, value));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTask(
            @PathVariable Long id,
            HttpServletRequest httpRequest
    ) {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser(httpRequest);
        taskService.deleteTask(user.id(), id);
        return ResponseEntity.noContent().build();
    }
}
