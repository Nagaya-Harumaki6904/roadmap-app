package com.liptodon6904.roadmap_app.controller;

import com.liptodon6904.roadmap_app.dto.TaskForm;
import com.liptodon6904.roadmap_app.dto.TaskStatusRequest;
import com.liptodon6904.roadmap_app.entity.Task;
import com.liptodon6904.roadmap_app.entity.User;
import com.liptodon6904.roadmap_app.repository.UserRepository;
import com.liptodon6904.roadmap_app.service.TaskService;
import com.liptodon6904.roadmap_app.dto.TaskDetailDto;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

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
                                "ログインユーザーが見つかりません")
                );
        Task task = taskService.createTask(
                user.getId(),
                taskForm.getTaskName().strip(),
                taskForm.getPriority(),
                taskForm.toDeadline(),
                taskForm.getDescription()
        );
        return "redirect:/tasks/" + task.getId();
    }
    // タスク編集画面
    @GetMapping("/{id}/edit")
    public String editTask(
            @PathVariable("id") Long id,
            Model model) {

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

        model.addAttribute("taskForm", TaskForm.from(task));
        model.addAttribute("editMode", true);
        model.addAttribute("taskId", id);

        return "tasks/form";
    }
    // タスク更新処理
    @PostMapping("/{id}/edit")
    public String updateTask(
            @PathVariable("id") Long id,
            @Valid @ModelAttribute("taskForm") TaskForm taskForm,
            BindingResult bindingResult,
            Model model) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("editMode", true);
            model.addAttribute("taskId", id);

            return "tasks/form";
        }
        try {
            taskService.updateTask(
                    id,
                    taskForm.getTaskName().strip(),
                    taskForm.getPriority(),
                    taskForm.toDeadline(),
                    taskForm.getDescription()
            );
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "タスクが見つかりません",
                    e
            );
        }
        return "redirect:/tasks/" + id;
    }
    // タスク削除処理
    @PostMapping("/{id}/delete")
    public String deleteTask(
            @PathVariable("id") Long id) {
        try {
            taskService.deleteTask(id);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "タスクが見つかりません",
                    e
            );
        }
        return "redirect:/tasks";
    }
    // 親タスクの完了状態を変更
    @PatchMapping("/{id}/status")
    @ResponseBody
    public TaskDetailDto updateTaskStatus(
            @PathVariable("id") Long id,
            @Valid @RequestBody TaskStatusRequest request
    ) {
        try {
            taskService.updateTaskStatus(
                    id,
                    request.completed()
            );

            return taskService.getTaskDetailDto(id);

        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "タスクが見つかりません",
                    e
            );

        } catch (IllegalStateException e) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "小タスクが存在するため手動変更できません",
                    e
            );
        }
    }
}