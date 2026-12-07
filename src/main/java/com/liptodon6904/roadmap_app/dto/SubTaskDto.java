package com.liptodon6904.roadmap_app.dto;

import com.liptodon6904.roadmap_app.entity.SubTask;

public record SubTaskDto(
        Long id,
        String taskName,
        boolean completed,
        int sortOrder
) {
    public static SubTaskDto from(SubTask subTask) {
        return new SubTaskDto(
                subTask.getId(),
                subTask.getTaskName(),
                subTask.isCompleted(),
                subTask.getSortOrder()
        );
    }
}
