package com.liptodon6904.roadmap_app.dto;

import com.liptodon6904.roadmap_app.entity.Priority;
import com.liptodon6904.roadmap_app.entity.Task;

import java.time.LocalDateTime;
import java.util.List;

public record TaskDetailDto(
        Long id,
        String TaskName,
        Priority priority,
        LocalDateTime deadline,
        String description,
        boolean completed,
        boolean expired,
        boolean canCheer,
        int cheerCount,
        int progressPercentage,
        int progressLevel,
        int totalSubTaskCount,
        long completedSubTaskCount,
        List<SubTaskDto> subTasks
) {
    public static TaskDetailDto from(Task task) {
        return new TaskDetailDto(
                task.getId(),
                task.getTaskName(),
                task.getPriority(),
                task.getDeadline(),
                task.getDescription(),
                task.isCompleted(),
                task.isExpired(),
                task.canCheer(),
                task.getCheerCount(),
                task.getProgressPercentage(),
                task.getProgressLevel(),
                task.getTotalSubTaskCount(),
                task.getCompletedSubTaskCount(),
                task.getSubTasks().stream().map(SubTaskDto::from).toList()
        );
    }

}
