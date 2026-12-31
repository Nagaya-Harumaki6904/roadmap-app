package com.liptodon6904.roadmap_app.repository;

import com.liptodon6904.roadmap_app.entity.Task;
import com.liptodon6904.roadmap_app.entity.Priority;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

public interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findByCompletedFalseAndDeadlineAfterOrderByDeadlineAsc(LocalDateTime now);

    List<Task> findByCompletedFalseAndDeadlineLessThanEqualOrderByDeadlineAsc(LocalDateTime now);

    List<Task> findByCompletedTrueOrderByCompletedAtDesc();

    List<Task> findByPriorityAndCompletedFalseAndDeadlineAfterOrderByDeadlineAsc(Priority priority, LocalDateTime now);

    // 期限切れタスクのページ取得
    Page<Task> findByCompletedFalseAndDeadlineLessThanEqualOrderByDeadlineAscIdAsc(
            LocalDateTime now,
            Pageable pageable
    );

    // 完了済みタスクのページ取得
    Page<Task> findByCompletedTrueOrderByCompletedAtDescIdDesc(
            Pageable pageable
    );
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

    // 進行中タスクのページ取得
    @Query(
            value = """
        SELECT t
        FROM Task t
        WHERE t.completed = false
            AND t.deadline > :now
        ORDER BY
            CASE
                WHEN t.priority =
                    com.liptodon6904.roadmap_app.entity.Priority.H THEN 0
                WHEN t.priority =
                    com.liptodon6904.roadmap_app.entity.Priority.M THEN 1
                ELSE 2
            END,
            t.deadline ASC,
            t.id ASC
        """,
            countQuery = """
        SELECT COUNT(t)
        FROM Task t
        WHERE t.completed = false
            AND t.deadline > :now
        """
    )
    Page<Task> findActiveTaskPage(
            @Param("now") LocalDateTime now,
            Pageable pageable
    );
}
