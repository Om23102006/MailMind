package com.mailmind.backend.service;

import com.mailmind.backend.dto.EmailCreateRequestDTO;
import com.mailmind.backend.dto.EmailResponseDTO;
import com.mailmind.backend.entity.Email;
import com.mailmind.backend.entity.User;
import com.mailmind.backend.exception.ForbiddenException;
import com.mailmind.backend.exception.ResourceNotFoundException;
import com.mailmind.backend.exception.UnauthorizedException;
import com.mailmind.backend.repository.EmailRepository;
import com.mailmind.backend.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class EmailService {

    private final EmailRepository emailRepository;
    private final UserRepository userRepository;

    public EmailService(EmailRepository emailRepository, UserRepository userRepository) {
        this.emailRepository = emailRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<EmailResponseDTO> getAllEmails(Long ownerId) {
        return emailRepository.findByOwnerIdOrderByReceivedAtDesc(ownerId)
                .stream()
                .map(EmailResponseDTO::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<EmailResponseDTO> getImportantEmails(Long ownerId) {
        return emailRepository.findByOwnerIdAndImportantTrueOrderByReceivedAtDesc(ownerId)
                .stream()
                .map(EmailResponseDTO::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<EmailResponseDTO> getUnreadEmails(Long ownerId) {
        return emailRepository.findByOwnerIdAndReadFalseOrderByReceivedAtDesc(ownerId)
                .stream()
                .map(EmailResponseDTO::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<EmailResponseDTO> getEmailsByFolder(Long ownerId, String folder) {
        return emailRepository.findByOwnerIdAndFolderIgnoreCaseOrderByReceivedAtDesc(ownerId, folder.strip())
                .stream()
                .map(EmailResponseDTO::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<EmailResponseDTO> searchEmails(Long ownerId, String query) {
        if (query == null || query.isBlank()) {
            return getAllEmails(ownerId);
        }
        return emailRepository.searchEmailsByOwner(ownerId, query.strip())
                .stream()
                .map(EmailResponseDTO::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public EmailResponseDTO getEmailById(Long ownerId, Long id) {
        Email email = findOwnedEmailOrThrow(ownerId, id);
        return EmailResponseDTO.fromEntity(email);
    }

    @Transactional
    public EmailResponseDTO createEmail(Long ownerId, EmailCreateRequestDTO request) {
        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new UnauthorizedException("Authenticated user not found"));

        Email email = new Email();
        email.setOwner(owner);
        email.setSenderName(request.senderName().strip());
        email.setSenderEmail(request.senderEmail().strip());
        email.setRecipientEmail(request.recipientEmail().strip());
        email.setSubject(request.subject().strip());
        email.setBody(request.body().strip());
        email.setCategory(
                request.category() != null && !request.category().isBlank()
                        ? request.category().strip()
                        : "General"
        );
        email.setImportant(Boolean.TRUE.equals(request.important()));
        email.setFolder(
                request.folder() != null && !request.folder().isBlank()
                        ? request.folder().strip().toUpperCase()
                        : "INBOX"
        );
        email.setRead(false);

        Email saved = emailRepository.save(email);
        return EmailResponseDTO.fromEntity(saved);
    }

    @Transactional
    public EmailResponseDTO toggleImportant(Long ownerId, Long id, Boolean important) {
        Email email = findOwnedEmailOrThrow(ownerId, id);
        boolean nextState = (important != null) ? important : !email.isImportant();
        email.setImportant(nextState);
        return EmailResponseDTO.fromEntity(emailRepository.save(email));
    }

    @Transactional
    public EmailResponseDTO markAsRead(Long ownerId, Long id, boolean read) {
        Email email = findOwnedEmailOrThrow(ownerId, id);
        email.setRead(read);
        return EmailResponseDTO.fromEntity(emailRepository.save(email));
    }

    @Transactional
    public void deleteEmail(Long ownerId, Long id) {
        Email email = findOwnedEmailOrThrow(ownerId, id);
        emailRepository.delete(email);
    }

    private Email findOwnedEmailOrThrow(Long ownerId, Long id) {
        Email email = emailRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Email not found with id: " + id));
        if (email.getOwner() == null || !email.getOwner().getId().equals(ownerId)) {
            throw new ForbiddenException("You do not have permission to access this email");
        }
        return email;
    }
}
