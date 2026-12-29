package com.liptodon6904.roadmap_app.controller;

import com.liptodon6904.roadmap_app.entity.Priority;
import com.liptodon6904.roadmap_app.service.TaskService;
import com.liptodon6904.roadmap_app.dto.CheerResponse;
import com.liptodon6904.roadmap_app.dto.TaskDetailDto;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class TaskController {
    private final TaskService taskService;
    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @GetMapping
    public String index() {
        return "redirect:/tasks";
    }

    @GetMapping("/tasks")
    public String listTasks(Model model){
        model.addAttribute("highTasks",
                taskService.getActiveTaskDtosByPriority(Priority.H));
        model.addAttribute("mediumTasks",
                taskService.getActiveTaskDtosByPriority(Priority.M));
        model.addAttribute("lowTasks",
                taskService.getActiveTaskDtosByPriority(Priority.L));
        model.addAttribute("expiredTasks",
                taskService.getExpiredTaskDtos());
        model.addAttribute("completedTasks",
                taskService.getCompletedTaskDtos());
        return "tasks/list";
    }
    @GetMapping("/tasks/{id}")
    public String detailTask(
            @PathVariable("id") Long id,
            Model model
    ) {
        TaskDetailDto task;
        try {
            task = taskService.getTaskDetailDto(id);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "タスクが見つかりません",
                    e
            );
        }
        model.addAttribute("task", task);
        return "tasks/detail";
    }

    @PostMapping("/tasks/{id}/cheer")
    @ResponseBody
    public ResponseEntity<CheerResponse> cheerTask(
            @PathVariable("id") Long id) {
        try {
            int cheerCount = taskService.cheerTask(id);
            return ResponseEntity.ok(
                    new CheerResponse(id, cheerCount)
            );
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
    }
}
