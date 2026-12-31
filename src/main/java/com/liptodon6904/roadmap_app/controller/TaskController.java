package com.liptodon6904.roadmap_app.controller;

import com.liptodon6904.roadmap_app.dto.TaskListDto;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Function;

@Controller
public class TaskController {
    private final TaskService taskService;
    private static final int ACTIVE_PAGE_SIZE = 5;
    private static final int EXPIRED_PAGE_SIZE = 5;
    private static final int COMPLETED_PAGE_SIZE = 5;
    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @GetMapping
    public String index() {
        return "redirect:/tasks";
    }

    @GetMapping("/tasks")
    public String listTasks(
            @RequestParam(name = "activePage", defaultValue = "1")
            int activePage,

            @RequestParam(name = "expiredPage", defaultValue = "1")
            int expiredPage,

            @RequestParam(name = "completedPage", defaultValue = "1")
            int completedPage,

            @RequestParam(name = "openGroup", defaultValue = "")
            String openGroup,

            Model model
    ) {
        LocalDateTime now = LocalDateTime.now();
        // 進行中タスク
        Page<TaskListDto> activeTaskPage = loadPage(
                activePage,
                ACTIVE_PAGE_SIZE,
                pageable -> taskService.getActiveTaskDtoPage(now, pageable)
        );
        // 期限切れタスク
        Page<TaskListDto> expiredTaskPage = loadPage(
                expiredPage,
                EXPIRED_PAGE_SIZE,
                pageable -> taskService.getExpiredTaskDtoPage(now, pageable)
        );
        // 完了済みタスク
        Page<TaskListDto> completedTaskPage = loadPage(
                completedPage,
                COMPLETED_PAGE_SIZE,
                taskService::getCompletedTaskDtoPage
        );
        // 現在のページに含まれる進行中タスク
        List<TaskListDto> activeTasks = activeTaskPage.getContent();

        model.addAttribute("highTasks", filterByPriority(activeTasks, Priority.H));
        model.addAttribute("mediumTasks", filterByPriority(activeTasks, Priority.M));
        model.addAttribute("lowTasks", filterByPriority(activeTasks, Priority.L));
        model.addAttribute("expiredTasks", expiredTaskPage.getContent());
        model.addAttribute("completedTasks", completedTaskPage.getContent());

        // ページ情報
        model.addAttribute("activeTaskPage", activeTaskPage);
        model.addAttribute("expiredTaskPage", expiredTaskPage);
        model.addAttribute("completedTaskPage", completedTaskPage);
        model.addAttribute("openGroup", openGroup);

        return "tasks/list";
    }
    // ページ取得・ページ番号の補正
    private Page<TaskListDto> loadPage(
            int pageNumber,
            int pageSize,
            Function<Pageable, Page<TaskListDto>> pageLoader
    ) {
        int requestedIndex = Math.max(1, pageNumber) - 1;

        // 過大なページ番号によるオフセットの範囲超過を防止
        int maxIndex = Integer.MAX_VALUE / pageSize;
        int initialIndex = requestedIndex > maxIndex ? 0 : requestedIndex;

        Page<TaskListDto> page = pageLoader.apply(
                PageRequest.of(initialIndex, pageSize)
        );

        int lastIndex = Math.max(0, page.getTotalPages() - 1);
        int targetIndex = Math.min(requestedIndex, Math.min(lastIndex, maxIndex));

        // 存在しないページを指定された場合
        if (page.getNumber() != targetIndex) {
            return pageLoader.apply(
                    PageRequest.of(targetIndex, pageSize)
            );
        }
        return page;
    }
    // 取得済みタスクを優先度別に分類
    private List<TaskListDto> filterByPriority(
            List<TaskListDto> tasks,
            Priority priority
    ) {
        return tasks.stream()
                .filter(task ->
                        priority.name().equals(
                                String.valueOf(task.priority())
                        )
                )
                .toList();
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
