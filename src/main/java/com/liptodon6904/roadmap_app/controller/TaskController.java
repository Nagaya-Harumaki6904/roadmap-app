package com.liptodon6904.roadmap_app.controller;

import com.liptodon6904.roadmap_app.entity.Priority;
import com.liptodon6904.roadmap_app.service.TaskService;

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
        return "redirect/tasks";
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
}
