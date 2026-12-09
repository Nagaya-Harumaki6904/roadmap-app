package com.liptodon6904.roadmap_app.dto;

import com.liptodon6904.roadmap_app.entity.Priority;
import com.liptodon6904.roadmap_app.dto.TaskDetailDto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;


import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public class TaskForm {

    @NotBlank(message = "タスク名を入力してください")
    @Size(max = 50, message = "タスク名は50文字以内で入力してください")
    private String taskName;

    @NotNull(message = "優先度を選択してください")
    private Priority priority = Priority.H;

    @NotNull(message = "締切日を入力してください")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate deadlineDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
    private LocalTime deadlineTime;

    @Size(max = 500, message = "説明は500文字以内で入力してください")
    private String description;

    public TaskForm() {
    }

    public String getTaskName() {
        return taskName;
    }

    public void setTaskName(String taskName) {
        this.taskName = taskName;
    }

    public Priority getPriority() {
        return priority;
    }

    public void setPriority(Priority priority) {
        this.priority = priority;
    }

    public LocalDate getDeadlineDate() {
        return deadlineDate;
    }

    public void setDeadlineDate(LocalDate deadlineDate) {
        this.deadlineDate = deadlineDate;
    }

    public LocalTime getDeadlineTime() {
        return deadlineTime;
    }

    public void setDeadlineTime(LocalTime deadlineTime) {
        this.deadlineTime = deadlineTime;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDateTime toDeadline() {
        LocalTime time = deadlineTime != null
                ? deadlineTime
                : LocalTime.of(23, 59);

        return LocalDateTime.of(deadlineDate, time);
    }
    public static TaskForm from(TaskDetailDto task) {

        TaskForm form = new TaskForm();

        form.setTaskName(task.taskName());
        form.setPriority(task.priority());
        form.setDeadlineDate(task.deadline().toLocalDate());
        form.setDeadlineTime(task.deadline().toLocalTime());
        form.setDescription(task.description());

        return form;
    }

}
