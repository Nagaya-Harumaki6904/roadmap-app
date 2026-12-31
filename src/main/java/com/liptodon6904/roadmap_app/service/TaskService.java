package com.liptodon6904.roadmap_app.service;

import com.liptodon6904.roadmap_app.entity.Priority;
import com.liptodon6904.roadmap_app.entity.SubTask;
import com.liptodon6904.roadmap_app.entity.Task;
import com.liptodon6904.roadmap_app.entity.User;
import com.liptodon6904.roadmap_app.repository.TaskRepository;
import com.liptodon6904.roadmap_app.repository.UserRepository;
import com.liptodon6904.roadmap_app.dto.TaskListDto;
import com.liptodon6904.roadmap_app.dto.TaskDetailDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class TaskService {
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;

    public TaskService(TaskRepository taskRepository, UserRepository userRepository) {
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
    }
    // タスクの検索機能
    public List<Task> getActiveTasks() {
        return taskRepository
                .findByCompletedFalseAndDeadlineAfterOrderByDeadlineAsc(LocalDateTime.now());
    }
    public List<Task> getExpiredTasks() {
        return taskRepository
                .findByCompletedFalseAndDeadlineLessThanEqualOrderByDeadlineAsc(LocalDateTime.now());
    }
    public List<Task> getCompletedTasks() {
        return taskRepository
                .findByCompletedTrueOrderByCompletedAtDesc();
    }
    public Task getTask(Long taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() ->
                        new IllegalArgumentException("タスクが見つかりません" + taskId));
    }
    // タスクの新規登録
    @Transactional
    public Task createTask(Long userId,
                           String taskName,
                           Priority priority,
                           LocalDateTime deadline,
                           String description) {
        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "ユーザーが見つかりません: " + userId));
        Task task = new Task(
                user, taskName, priority, deadline, description);

        return taskRepository.save(task);
    }
    // タスクの更新・削除
    @Transactional
    public void updateTask(Long taskId,
                           String taskName,
                           Priority priority,
                           LocalDateTime deadline,
                           String description) {
        Task task = getTask(taskId);

        task.setTaskName(taskName);
        task.setPriority(priority);
        task.setDeadline(deadline);
        task.setDescription(description);
    }
    @Transactional
    public void deleteTask(Long taskId) {
        Task task = getTask(taskId);
        taskRepository.delete(task);
    }

    // 小タスクの追加
    @Transactional
    public void addSubTask(Long taskId, String taskName) {
        Task task = getTask(taskId);

        int sortOrder = task.getSubTasks().stream()
                .mapToInt(SubTask::getSortOrder)
                .max()
                .orElse(0) + 1;
        task.addSubTask(taskName, sortOrder);
        synchronizeTaskStatus(task);
    }

    // 小タスクの取得
    private SubTask getSubTask(Task task, Long subTaskId) {
        return task.getSubTasks().stream()
                .filter(subTask -> subTaskId.equals(subTask.getId()))
                .findFirst()
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "小タスクが見つかりません" + subTaskId));
    }

    // 小タスクの更新
    @Transactional
    public void updateSubTask(
            Long taskId,
            Long subTaskId,
            String taskName) {
        Task task = getTask(taskId);
        SubTask subTask = getSubTask(task, subTaskId);
        subTask.setTaskName(taskName);
    }

    // 小タスクの削除・名前の変更
    @Transactional
    public void deleteSubTask(Long taskId, Long subTaskId) {
        Task task = getTask(taskId);
        SubTask subTask = getSubTask(task, subTaskId);
        task.removeSubTask(subTask);
        synchronizeTaskStatus(task);
    }
    // 完了・未完了の切り替え
    @Transactional
    public void updateSubTaskStatus(Long taskId,
                                    Long subTaskId,
                                    boolean completed) {
        Task task = getTask(taskId);
        SubTask subTask = getSubTask(task, subTaskId);
        if (completed) {
            subTask.complete();
        } else {
            subTask.reopen();
        }
        synchronizeTaskStatus(task);
    }
    // 親タスクの同期
    private void synchronizeTaskStatus(Task task) {
        if (task.areAllSubTasksCompleted()) {
            task.complete();
        } else {
            task.reopen();
        }
    }

    // 小タスクがない親タスクの手動完了
    @Transactional
    public void updateTaskStatus(Long taskId, boolean completed) {
        Task task = getTask(taskId);
        if (!task.getSubTasks().isEmpty()) {
            throw new IllegalStateException(
                    "小タスクの完了状態を変更してください");
        }
        if (completed) {
            task.complete();
        } else {
            task.reopen();
        }
    }
    // 優先度表示用メソッド
    public List<Task> getActiveTasksByPriority(Priority priority) {
        return taskRepository
                .findByPriorityAndCompletedFalseAndDeadlineAfterOrderByDeadlineAsc(
                        priority, LocalDateTime.now());
    }
    // 応援ボタンの実装
    @Transactional
    public int cheerTask(Long taskId) {
        int updated = taskRepository.incrementCheerCount(
                taskId, LocalDateTime.now());

        if (updated == 0) {
            throw new IllegalStateException(
                    "このタスクには応援できません");
        }
        return getTask(taskId).getCheerCount();
    }

    // 期限内・未完了タスクの一覧
    public List<TaskListDto> getActivateTaskDtos() {
        return getActiveTasks().stream()
                .map(TaskListDto::from)
                .toList();
    }

    // 優先度別のタスク一覧
    public List<TaskListDto> getActiveTaskDtosByPriority(Priority priority) {
        return getActiveTasksByPriority(priority).stream()
                .map(TaskListDto::from)
                .toList();
    }

    // 期限切れのタスクの一覧
    public List<TaskListDto> getExpiredTaskDtos() {
        return getExpiredTasks().stream()
                .map(TaskListDto::from)
                .toList();
    }

    // 完了済みタスクの一覧
    public List<TaskListDto> getCompletedTaskDtos() {
        return getCompletedTasks().stream()
                .map(TaskListDto::from)
                .toList();
    }

    // タスクの詳細情報を取得
    public TaskDetailDto getTaskDetailDto(Long taskId) {
        Task task = getTask(taskId);
        return TaskDetailDto.from(task);
    }
    // 進行中タスクのページ取得
    @Transactional
    public Page<TaskListDto> getActiveTaskDtoPage (
            LocalDateTime now,
            Pageable pageable
    ) {
        return taskRepository
                .findActiveTaskPage(now, pageable)
                .map(TaskListDto::from);
    }
    // 期限切れタスクのページ取得
    @Transactional
    public Page<TaskListDto> getExpiredTaskDtoPage (
            LocalDateTime now,
            Pageable pageable
    ) {
        return taskRepository
                .findByCompletedFalseAndDeadlineLessThanEqualOrderByDeadlineAscIdAsc(
                        now, pageable
                )
                .map(TaskListDto::from);
    }
    // 完了済みタスクのページ取得
    @Transactional
    public Page<TaskListDto> getCompletedTaskDtoPage(
            Pageable pageable
    ) {
        return taskRepository
                .findByCompletedTrueOrderByCompletedAtDescIdDesc(pageable)
                .map(TaskListDto::from);
    }

}
