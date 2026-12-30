package com.liptodon6904.roadmap_app.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.DynamicUpdate;

@Entity
@DynamicUpdate
@Table(name = "tasks")
public class Task {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 200)
    private String taskName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 1)
    private Priority priority;

    @Column(nullable = false)
    private LocalDateTime deadline;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private boolean completed = false;

    private LocalDateTime completedAt;

    @Column(nullable = false)
    private int cheerCount = 0;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(
            mappedBy = "task",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )

    @OrderBy("sortOrder ASC")
    private List<SubTask> subTasks = new ArrayList<>();

    // コンストラクタ
    public Task() {
    }

    public Task(User user, String taskName, Priority priority, LocalDateTime deadline, String description) {
        this.user = user;
        this.taskName = taskName;
        this.priority = priority;
        this.deadline = deadline;
        this.description = description;
    }

    // 登録・更新日時の自動設定
    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    // タスクの完了・未完了処理
    public void complete() {
        if (!completed) {
            completed = true;
            completedAt = LocalDateTime.now();
        }
    }
    public void reopen() {
        completed = false;
        completedAt = null;
    }
    // 期限切れ判定
    public boolean isExpired() {
        return !completed && !deadline.isAfter(LocalDateTime.now());
    }
    // 応援ボタン判定
    public boolean canCheer() {
        return !completed && !isExpired();
    }

    // ゲッター・セッター(一部未実装）
    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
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

    public LocalDateTime getDeadline() {
        return deadline;
    }

    public void setDeadline(LocalDateTime deadline) {
        this.deadline = deadline;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isCompleted() {
        return completed;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public int getCheerCount() {
        return cheerCount;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public List<SubTask> getSubTasks() {
        return subTasks;
    }

    // 小タスクの追加・削除
    public SubTask addSubTask(String taskName, int sortOrder) {
        SubTask subTask = new SubTask(this, taskName, sortOrder);
        subTasks.add(subTask);
        return subTask;
    }
    public void removeSubTask(SubTask subTask) {
        subTasks.remove(subTask);
    }

    // 小タスクの総数・完了数の取得
    public int getTotalSubTaskCount() {
        return subTasks.size();
    }

    public long getCompletedSubTaskCount() {
        return subTasks.stream()
                .filter(SubTask::isCompleted)
                .count();
    }

    // 進捗率の計算
    public int getProgressPercentage() {
        if (completed) {
            return 100;
        }
        if (subTasks.isEmpty()) {
            return 0;
        }
        return (int) (
                getCompletedSubTaskCount() * 100 / getTotalSubTaskCount()
        );
    }

    // 進捗グラフの５段階計算
    public int getProgressLevel() {
        return getProgressPercentage() / 20;
    }

    // 完了判定
    public boolean areAllSubTasksCompleted() {
        return !subTasks.isEmpty() && subTasks.stream().allMatch(SubTask::isCompleted);
    }
}

