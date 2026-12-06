package com.liptodon6904.roadmap_app.repository;

import com.liptodon6904.roadmap_app.entity.SubTask;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SubTaskRepository extends JpaRepository<SubTask, Long> {

    List<SubTask> findByTaskIdOrderBySortOrderAsc(Long taskId);

    long countByTaskId(Long taskId);

    long countByTaskIdAndCompletedTrue(Long taskId);
}