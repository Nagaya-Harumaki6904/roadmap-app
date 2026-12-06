package com.liptodon6904.roadmap_app.dto;

import com.liptodon6904.roadmap_app.entity.Priority;
import com.liptodon6904.roadmap_app.entity.Task;

import java.time.LocalDateTime;

public record TaskListDto(
        Long id,
        String taskName,
        Priority priority,
        LocalDateTime deadline,
        boolean completed,
        boolean expired,
        boolean canCheer,
        int cheerCount,
        int progressPercentage,
        int progressLevel
) {
    public static TaskListDto from(Task task) {
        return new TaskListDto(
                task.getId(),
                task.getTaskName(),
                task.getPriority(),
                task.getDeadline(),
                task.isCompleted(),
                task.isExpired(),
                task.canCheer(),
                task.getCheerCount(),
                task.getProgressPercentage(),
                task.getProgressLevel()
        );
    }
}
