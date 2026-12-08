package com.liptodon6904.roadmap_app.controller;

import com.liptodon6904.roadmap_app.dto.TaskForm;
import com.liptodon6904.roadmap_app.entity.Task;
import com.liptodon6904.roadmap_app.entity.User;
import com.liptodon6904.roadmap_app.repository.UserRepository;
import com.liptodon6904.roadmap_app.service.TaskService;

import jakarta.validation.Valid;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.security.Principal;

@Controller
@RequestMapping("/admin/tasks")
public class AdminTaskController {

    private final TaskService taskService;
    private final UserRepository userRepository;

    public AdminTaskController(
            TaskService taskService,
            UserRepository userRepository) {

        this.taskService = taskService;
        this.userRepository = userRepository;
    }

    // 新規投稿画面
    @GetMapping("/new")
    public String newTask(Model model) {

        model.addAttribute("taskForm", new TaskForm());
        model.addAttribute("editMode", false);

        return "tasks/form";
    }

    // 新規投稿処理
    @PostMapping
    public String createTask(
            @Valid @ModelAttribute("taskForm") TaskForm taskForm,
            BindingResult bindingResult,
            Principal principal,
            Model model) {

        if (bindingResult.hasErrors()) {

            model.addAttribute("editMode", false);

            return "tasks/form";
        }

        User user = userRepository
                .findByUsername(principal.getName())
                .orElseThrow(() ->
                        new IllegalStateException(
                                "ログインユーザーが見つかりません"));

        Task task = taskService.createTask(
                user.getId(),
                taskForm.getTaskName().strip(),
                taskForm.getPriority(),
                taskForm.toDeadline(),
                taskForm.getDescription()
        );

        return "redirect:/tasks/" + task.getId();
    }
}