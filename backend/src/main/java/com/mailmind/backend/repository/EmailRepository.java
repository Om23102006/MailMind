package com.mailmind.backend.repository;

import com.mailmind.backend.entity.Email;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EmailRepository extends JpaRepository<Email, Long> {

    List<Email> findByOwnerIdOrderByReceivedAtDesc(Long ownerId);

    List<Email> findByOwnerIdAndImportantTrueOrderByReceivedAtDesc(Long ownerId);

    List<Email> findByOwnerIdAndReadFalseOrderByReceivedAtDesc(Long ownerId);

    List<Email> findByOwnerIdAndFolderIgnoreCaseOrderByReceivedAtDesc(Long ownerId, String folder);

    @Query("""
            SELECT e FROM Email e
            WHERE e.owner.id = :ownerId
              AND (
                LOWER(e.senderName) LIKE LOWER(CONCAT('%', :query, '%'))
                OR LOWER(e.senderEmail) LIKE LOWER(CONCAT('%', :query, '%'))
                OR LOWER(e.subject) LIKE LOWER(CONCAT('%', :query, '%'))
                OR LOWER(e.body) LIKE LOWER(CONCAT('%', :query, '%'))
              )
            ORDER BY e.receivedAt DESC
            """)
    List<Email> searchEmailsByOwner(@Param("ownerId") Long ownerId, @Param("query") String query);

    long countByOwnerId(Long ownerId);

    long countByOwnerIdAndReadFalse(Long ownerId);

    long countByOwnerIdAndImportantTrue(Long ownerId);

    void deleteByOwnerId(Long ownerId);
}
