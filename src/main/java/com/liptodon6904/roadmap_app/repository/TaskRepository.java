package com.liptodon6904.roadmap_app.repository;

import com.liptodon6904.roadmap_app.entity.Task;
import com.liptodon6904.roadmap_app.entity.Priority;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findByCompletedFalseAndDeadlineAfterOrderByDeadlineAsc(LocalDateTime now);

    List<Task> findByCompletedFalseAndDeadlineLessThanEqualOrderByDeadlineAsc(LocalDateTime now);

    List<Task> findByCompletedTrueOrderByCompletedAtDesc();

    List<Task> findByPriorityAndCompletedFalseAndDeadlineAfterOrderByDeadlineAsc(Priority priority, LocalDateTime now);
}
