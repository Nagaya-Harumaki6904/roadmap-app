package com.liptodon6904.roadmap_app.controller;

import com.liptodon6904.roadmap_app.dto.SubTaskRequest;
import com.liptodon6904.roadmap_app.dto.SubTaskStatusRequest;
import com.liptodon6904.roadmap_app.dto.TaskDetailDto;
import com.liptodon6904.roadmap_app.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/admin/tasks/{taskId}/subtasks")
public class AdminSubTaskController {

    private final TaskService taskService;
    public AdminSubTaskController(TaskService taskService) {
        this.taskService = taskService;
    }
    // 小タスクの追加
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TaskDetailDto addSubTask(
            @PathVariable("taskId") Long taskId,
            @Valid @RequestBody SubTaskRequest request) {
        try {
            taskService.addSubTask(
                    taskId,
                    request.taskName().strip()
            );
            return taskService.getTaskDetailDto(taskId);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "タスクが見つかりません",
                    e
            );
        }
    }
    // 小タスク名の編集
    @PatchMapping("/{subTaskId}")
    public  TaskDetailDto updateSubTask(
            @PathVariable("taskId") Long taskId,
            @PathVariable("subTaskId") Long subTaskId,
            @Valid @RequestBody SubTaskRequest request) {

        try {
            taskService.updateSubTask(
                    taskId,
                    subTaskId,
                    request.taskName().strip()
            );
            return taskService.getTaskDetailDto(taskId);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "タスクまたは小タスクが見つかりません",
                    e
            );
        }
    }
    // 小タスクの完了状態を変更
    @PatchMapping("/{subTaskId}/status")
    public TaskDetailDto updateSubTaskStatus(
            @PathVariable("taskId") Long taskId,
            @PathVariable("subTaskId") Long subTaskId,
            @Valid @RequestBody SubTaskStatusRequest request) {
        try {
            taskService.updateSubTaskStatus(
                    taskId,
                    subTaskId,
                    request.completed()
            );
            return taskService.getTaskDetailDto(taskId);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "タスクまたは小タスクが見つかりません",
                    e
            );
        }
    }
    // 小タスクの削除
    @DeleteMapping("/{subTaskId}")
    public TaskDetailDto deleteSubTask(
            @PathVariable("taskId") Long taskId,
            @PathVariable("subTaskId") Long subTaskId) {
        try {
            taskService.deleteSubTask(
                    taskId,
                    subTaskId
            );
            return taskService.getTaskDetailDto(taskId);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "タスクまたは小タスクが見つかりません",
                    e
            );
        }
    }
}
