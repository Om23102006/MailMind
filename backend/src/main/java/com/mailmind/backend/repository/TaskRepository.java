package com.mailmind.backend.repository;

import com.mailmind.backend.entity.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findByOwnerIdOrderByCompletedAscDueDateAscCreatedAtDesc(Long ownerId);

    List<Task> findByOwnerIdAndCompletedOrderByDueDateAscCreatedAtDesc(Long ownerId, boolean completed);

    long countByOwnerIdAndCompletedFalse(Long ownerId);

    long countByOwnerIdAndCompletedTrue(Long ownerId);

    boolean existsByOwnerIdAndSourceEmailIdAndTitleIgnoreCase(Long ownerId, Long emailId, String title);

    void deleteByOwnerId(Long ownerId);

    @Query("""
            SELECT COUNT(t) FROM Task t
            WHERE t.owner.id = :ownerId
              AND t.completed = false
              AND t.dueDate IS NOT NULL
              AND t.dueDate <= :untilDate
            """)
    long countUpcomingDeadlines(
            @Param("ownerId") Long ownerId,
            @Param("untilDate") LocalDate untilDate
    );
}
