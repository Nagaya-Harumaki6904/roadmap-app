package com.liptodon6904.roadmap_app.repository;

import com.liptodon6904.roadmap_app.entity.Task;
import com.liptodon6904.roadmap_app.entity.Priority;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findByCompletedFalseAndDeadlineAfterOrderByDeadlineAsc(LocalDateTime now);

    List<Task> findByCompletedFalseAndDeadlineLessThanEqualOrderByDeadlineAsc(LocalDateTime now);

    List<Task> findByCompletedTrueOrderByCompletedAtDesc();

    List<Task> findByPriorityAndCompletedFalseAndDeadlineAfterOrderByDeadlineAsc(Priority priority, LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        UPDATE Task t
        SET t.cheerCount = t.cheerCount + 1,
            t.updatedAt = :now
        WHERE t.id = :taskId
            AND t.completed = false
            AND t.deadline > :now
        """)
    int incrementCheerCount(
            @Param("taskId") Long taskId,
            @Param("now") LocalDateTime now);
}
