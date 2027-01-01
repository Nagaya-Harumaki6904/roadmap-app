package com.liptodon6904.roadmap_app.service;

import com.liptodon6904.roadmap_app.entity.*;
import com.liptodon6904.roadmap_app.dto.TaskListDto;
import com.liptodon6904.roadmap_app.dto.TaskDetailDto;
import com.liptodon6904.roadmap_app.repository.SubTaskRepository;
import com.liptodon6904.roadmap_app.repository.UserRepository;
import com.liptodon6904.roadmap_app.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import jakarta.persistence.EntityManager;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class TaskServiceTest {

    @Autowired
    private TaskService taskService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private SubTaskRepository subTaskRepository;

    // テストユーザーの作成
    private User createTestUser() {
        User user = new User(
                "test_" + UUID.randomUUID(),
                null,
                "dummy-password-hash",
                Role.ADMIN);
        return userRepository.save(user);
    }
    // タスクの新規登録テスト
    @Test
    void createTaskTest() {
        User user = createTestUser();
        Task task = taskService.createTask(
                user.getId(),
                "ロードマップアプリの開発",
                Priority.H,
                LocalDateTime.now().plusDays(10),
                "Spring Bootでアプリを開発する");
        taskRepository.flush();
        assertNotNull(task.getId());
        assertEquals("ロードマップアプリの開発", task.getTaskName());
        assertEquals(Priority.H, task.getPriority());
        assertFalse(task.isCompleted());
        assertEquals(0, task.getCheerCount());
    }

    // テスト用タスク作成メソッド
    private Task createTestTask() {
        User user = createTestUser();

        return taskService.createTask(
                user.getId(),
                "テストタスク",
                Priority.H,
                LocalDateTime.now().plusDays(10),
                "テスト用の説明");
    }

    //タスクの更新テスト
    @Test
    void updateTaskTest() {
        Task task = createTestTask();
        taskService.updateTask(
                task.getId(),
                "更新後のタスク",
                Priority.M,
                LocalDateTime.now().plusDays(20),
                "更新後の説明");

        taskRepository.flush();
        entityManager.clear();

        Task updateTask = taskService.getTask(task.getId());

        assertEquals("更新後のタスク", updateTask.getTaskName());
        assertEquals(Priority.M, updateTask.getPriority());
        assertEquals("更新後の説明", updateTask.getDescription());
    }

    // タスクの削除テスト
    @Test
    void deleteTaskTest() {
        Task task = createTestTask();
        Long taskId = task.getId();

        taskService.deleteTask(taskId);

        taskRepository.flush();
        entityManager.clear();

        assertFalse(taskRepository.existsById(taskId));
    }

    // タスクの検索テスト
    @Test
    void getTaskTest() {
        Task task = createTestTask();
        Long taskId = task.getId();

        taskRepository.flush();
        entityManager.clear();

        Task foundTask = taskService.getTask(taskId);

        assertEquals(taskId, foundTask.getId());
        assertEquals("テストタスク", foundTask.getTaskName());
    }
    // 小タスクの追加テスト
    @Test
    void addSubTaskTest() {
        Task task = createTestTask();
        long taskId = task.getId();

        taskService.addSubTask(taskId, "Spring Bootの設定");
        taskService.addSubTask(taskId, "MySQLの設定");

        taskRepository.flush();
        entityManager.clear();

        Task foundTask = taskService.getTask(taskId);

        assertEquals(2, foundTask.getSubTasks().size());
        assertEquals("Spring Bootの設定", foundTask.getSubTasks().get(0).getTaskName());
        assertEquals("MySQLの設定", foundTask.getSubTasks().get(1).getTaskName());
        assertFalse(foundTask.isCompleted());
    }
    // 小タスクの削除テスト
    @Test
    void deleteSubTaskTest() {
        Task task = createTestTask();
        Long taskId = task.getId();

        taskService.addSubTask(taskId, "削除対象のタスク");

        taskRepository.flush();
        entityManager.clear();

        Task foundTask = taskService.getTask(taskId);
        Long subTaskId = foundTask.getSubTasks().getFirst().getId();

        taskService.deleteSubTask(taskId, subTaskId);

        taskRepository.flush();
        entityManager.clear();

        Task updatedTask = taskService.getTask(taskId);

        assertTrue(updatedTask.getSubTasks().isEmpty());
        assertFalse(updatedTask.isCompleted());
    }

    // 進捗率のテスト
    @Test
    void progressTest() {
        Task task = createTestTask();
        Long taskId = task.getId();

        for (int i = 1; i <= 5; i++) {
            taskService.addSubTask(taskId, "小タスク" + i);
        }
        taskRepository.flush();
        entityManager.clear();

        Task foundTask = taskService.getTask(taskId);

        Long firstId = foundTask.getSubTasks().get(0).getId();
        Long secondId = foundTask.getSubTasks().get(1).getId();

        taskService.updateSubTaskStatus(taskId, firstId, true);
        taskService.updateSubTaskStatus(taskId, secondId, true);

        taskRepository.flush();
        entityManager.clear();

        Task updatedTask = taskService.getTask(taskId);

        assertEquals(5, updatedTask.getTotalSubTaskCount());
        assertEquals(2L, updatedTask.getCompletedSubTaskCount());
        assertEquals(40, updatedTask.getProgressPercentage());
        assertEquals(2, updatedTask.getProgressLevel());
        assertFalse(updatedTask.isCompleted());
    }
    // 親タスクの自動完了・再開テスト
    @Test
    void synchronizeTaskStatusTest() {
        Task task = createTestTask();
        Long taskId = task.getId();

        taskService.addSubTask(taskId, "小タスク1");
        taskService.addSubTask(taskId, "小タスク2");

        taskRepository.flush();
        entityManager.clear();

        Task foundTask = taskService.getTask(taskId);

        Long firstId = foundTask.getSubTasks().get(0).getId();
        Long secondId = foundTask.getSubTasks().get(1).getId();

        // 小タスクをすべて完了
        taskService.updateSubTaskStatus(taskId, firstId, true);
        taskService.updateSubTaskStatus(taskId, secondId, true);

        taskRepository.flush();
        entityManager.clear();

        Task completedTask = taskService.getTask(taskId);

        assertTrue(completedTask.isCompleted());
        assertNotNull(completedTask.getCompletedAt());
        assertEquals(100, completedTask.getProgressPercentage());
        assertEquals(5, completedTask.getProgressLevel());

        // 小タスクを1件未完了に戻す
        taskService.updateSubTaskStatus(taskId, firstId, false);

        taskRepository.flush();
        entityManager.clear();

        Task reopenedTask = taskService.getTask(taskId);

        assertFalse(reopenedTask.isCompleted());
        assertNull(reopenedTask.getCompletedAt());
        assertEquals(50, reopenedTask.getProgressPercentage());
        assertEquals(2, reopenedTask.getProgressLevel());
    }

    // 応援数の加算テスト
    @Test
    void cheerTaskTest() {
        Task task = createTestTask();
        Long taskId = task.getId();

        assertEquals(0, task.getCheerCount());

        assertEquals(1, taskService.cheerTask(taskId));
        assertEquals(2, taskService.cheerTask(taskId));
        assertEquals(3, taskService.cheerTask(taskId));

        taskRepository.flush();
        entityManager.clear();

        Task updatedTask = taskService.getTask(taskId);

        assertEquals(3, updatedTask.getCheerCount());
    }
    //完了済みタスクの応援拒否テスト
    @Test
    void cheerCompletedTaskTest() {
        Task task = createTestTask();
        Long taskId = task.getId();

        // 完了前に1回応援する
        taskService.cheerTask(taskId);

        // 親タスクを完了させる
        taskService.updateTaskStatus(taskId, true);

        assertThrows(
                IllegalStateException.class,
                () -> taskService.cheerTask(taskId));

        taskRepository.flush();
        entityManager.clear();

        Task completedTask = taskService.getTask(taskId);

        assertTrue(completedTask.isCompleted());
        assertFalse(completedTask.canCheer());
        assertEquals(1, completedTask.getCheerCount());
    }
    /** 期限切れタスクへの応援拒否 */
    @Test
    void cheerExpiredTaskTest() {
        User user = createTestUser();

        Task task = taskService.createTask(
                user.getId(),
                "期限切れテストタスク",
                Priority.H,
                LocalDateTime.now().minusDays(1),
                "期限切れタスクの応援テスト"
        );

        Long taskId = task.getId();

        entityManager.flush();
        entityManager.clear();

        // 期限切れタスクへの応援は拒否される
        assertThrows(
                IllegalStateException.class,
                () -> taskService.cheerTask(taskId)
        );

        entityManager.flush();
        entityManager.clear();

        Task savedTask = taskService.getTask(taskId);

        assertTrue(savedTask.isExpired());
        assertFalse(savedTask.isCompleted());
        assertFalse(savedTask.canCheer());
        assertEquals(0, savedTask.getCheerCount());
    }
    /** 小タスク名の更新 */
    @Test
    void updateSubTaskTest() {
        Task task = createTestTask();
        Long taskId = task.getId();

        taskService.addSubTask(taskId, "更新前の小タスク");

        entityManager.flush();
        entityManager.clear();

        Task savedTask = taskService.getTask(taskId);
        SubTask subTask = savedTask.getSubTasks().getFirst();

        Long subTaskId = subTask.getId();
        int sortOrder = subTask.getSortOrder();

        // 小タスク名を更新
        taskService.updateSubTask(
                taskId,
                subTaskId,
                "更新後の小タスク"
        );

        entityManager.flush();
        entityManager.clear();

        Task updatedTask = taskService.getTask(taskId);

        assertEquals(1, updatedTask.getSubTasks().size());

        SubTask updatedSubTask = updatedTask.getSubTasks().getFirst();

        assertEquals(subTaskId, updatedSubTask.getId());
        assertEquals("更新後の小タスク", updatedSubTask.getTaskName());
        assertEquals(sortOrder, updatedSubTask.getSortOrder());
        assertFalse(updatedSubTask.isCompleted());
        assertFalse(updatedTask.isCompleted());
    }
    /** 親タスクの手動完了 */
    @Test
    void completeTaskTest() {
        Task task = createTestTask();
        Long taskId = task.getId();

        // 完了前に応援する
        taskService.cheerTask(taskId);

        // 手動で完了状態に変更
        taskService.updateTaskStatus(taskId, true);

        entityManager.flush();
        entityManager.clear();

        Task savedTask = taskService.getTask(taskId);

        assertTrue(savedTask.isCompleted());
        assertNotNull(savedTask.getCompletedAt());
        assertEquals(0, savedTask.getTotalSubTaskCount());
        assertEquals(100, savedTask.getProgressPercentage());
        assertEquals(5, savedTask.getProgressLevel());
        assertFalse(savedTask.canCheer());
        assertEquals(1, savedTask.getCheerCount());
    }

    /** 親タスクの手動再開 */
    @Test
    void reopenTaskTest() {
        Task task = createTestTask();
        Long taskId = task.getId();

        // 応援してから完了状態にする
        taskService.cheerTask(taskId);
        taskService.updateTaskStatus(taskId, true);

        entityManager.flush();
        entityManager.clear();

        // 再開前の状態を確認
        Task completedTask = taskService.getTask(taskId);

        assertTrue(completedTask.isCompleted());
        assertNotNull(completedTask.getCompletedAt());
        assertFalse(completedTask.canCheer());

        // 未完了状態に戻す
        taskService.updateTaskStatus(taskId, false);

        entityManager.flush();
        entityManager.clear();

        Task reopenedTask = taskService.getTask(taskId);

        assertFalse(reopenedTask.isCompleted());
        assertNull(reopenedTask.getCompletedAt());
        assertEquals(0, reopenedTask.getTotalSubTaskCount());
        assertEquals(0, reopenedTask.getProgressPercentage());
        assertEquals(0, reopenedTask.getProgressLevel());
        assertTrue(reopenedTask.canCheer());
        assertEquals(1, reopenedTask.getCheerCount());
    }
    /** 小タスクがある場合の手動完了拒否 */
    @Test
    void completeTaskWithSubTasksTest() {
        Task task = createTestTask();
        Long taskId = task.getId();

        taskService.addSubTask(taskId, "未完了の小タスク");
        taskService.cheerTask(taskId);

        entityManager.flush();
        entityManager.clear();

        // 小タスクがある場合は手動完了できない
        assertThrows(
                IllegalStateException.class,
                () -> taskService.updateTaskStatus(taskId, true)
        );

        entityManager.flush();
        entityManager.clear();

        Task savedTask = taskService.getTask(taskId);

        assertFalse(savedTask.isCompleted());
        assertNull(savedTask.getCompletedAt());
        assertEquals(1, savedTask.getTotalSubTaskCount());
        assertFalse(savedTask.getSubTasks().getFirst().isCompleted());
        assertEquals(0, savedTask.getProgressPercentage());
        assertEquals(0, savedTask.getProgressLevel());
        assertEquals(1, savedTask.getCheerCount());
        assertTrue(savedTask.canCheer());
    }
    /** 存在しないタスクの取得 */
    @Test
    void getNonExistentTaskTest() {
        Long taskId = Long.MAX_VALUE;

        long taskCount = taskRepository.count();

        // 指定したIDが存在しないことを確認
        assertFalse(taskRepository.existsById(taskId));

        // 存在しないタスクの取得を拒否
        assertThrows(
                IllegalArgumentException.class,
                () -> taskService.getTask(taskId)
        );

        entityManager.flush();
        entityManager.clear();

        assertEquals(taskCount, taskRepository.count());
    }
    /** 存在しないタスクの更新 */
    @Test
    void updateNonExistentTaskTest() {
        Task task = createTestTask();
        Long existingTaskId = task.getId();
        Long taskId = Long.MAX_VALUE;

        entityManager.flush();
        entityManager.clear();

        long taskCount = taskRepository.count();

        assertFalse(taskRepository.existsById(taskId));

        // 存在しないタスクの更新を拒否
        assertThrows(
                IllegalArgumentException.class,
                () -> taskService.updateTask(
                        taskId,
                        "不正な更新",
                        Priority.L,
                        LocalDateTime.now().plusDays(30),
                        "不正な更新内容"
                )
        );

        entityManager.flush();
        entityManager.clear();

        assertEquals(taskCount, taskRepository.count());
        assertFalse(taskRepository.existsById(taskId));

        // 既存タスクへの影響を確認
        Task savedTask = taskService.getTask(existingTaskId);

        assertEquals("テストタスク", savedTask.getTaskName());
        assertEquals(Priority.H, savedTask.getPriority());
        assertEquals("テスト用の説明", savedTask.getDescription());
        assertFalse(savedTask.isCompleted());
    }
    /** 存在しないタスクの削除 */
    @Test
    void deleteNonExistentTaskTest() {
        Task task = createTestTask();
        Long existingTaskId = task.getId();
        Long taskId = Long.MAX_VALUE;

        taskService.addSubTask(existingTaskId, "削除されてはいけない小タスク");

        entityManager.flush();
        entityManager.clear();

        long taskCount = taskRepository.count();

        assertFalse(taskRepository.existsById(taskId));

        // 存在しないタスクの削除を拒否
        assertThrows(
                IllegalArgumentException.class,
                () -> taskService.deleteTask(taskId)
        );

        entityManager.flush();
        entityManager.clear();

        // タスク件数と既存タスクの存在を確認
        assertEquals(taskCount, taskRepository.count());
        assertTrue(taskRepository.existsById(existingTaskId));

        // 既存タスクと小タスクへの影響を確認
        Task savedTask = taskService.getTask(existingTaskId);

        assertEquals("テストタスク", savedTask.getTaskName());
        assertEquals(1, savedTask.getTotalSubTaskCount());
        assertEquals(
                "削除されてはいけない小タスク",
                savedTask.getSubTasks().getFirst().getTaskName()
        );
        assertFalse(savedTask.getSubTasks().getFirst().isCompleted());
        assertFalse(savedTask.isCompleted());
    }
    /** 存在しない小タスクの操作 */
    @Test
    void operateNonExistentSubTaskTest() {
        Task task = createTestTask();
        Long taskId = task.getId();

        taskService.addSubTask(taskId, "既存の小タスク");

        entityManager.flush();
        entityManager.clear();

        Task savedTask = taskService.getTask(taskId);
        Long existingSubTaskId = savedTask.getSubTasks().getFirst().getId();
        Long subTaskId = Long.MAX_VALUE;

        assertNotEquals(subTaskId, existingSubTaskId);

        // 存在しない小タスクの名前更新を拒否
        assertThrows(
                IllegalArgumentException.class,
                () -> taskService.updateSubTask(
                        taskId, subTaskId, "不正な更新"
                )
        );

        // 存在しない小タスクの状態変更を拒否
        assertThrows(
                IllegalArgumentException.class,
                () -> taskService.updateSubTaskStatus(
                        taskId, subTaskId, true
                )
        );

        // 存在しない小タスクの削除を拒否
        assertThrows(
                IllegalArgumentException.class,
                () -> taskService.deleteSubTask(taskId, subTaskId)
        );

        entityManager.flush();
        entityManager.clear();

        Task updatedTask = taskService.getTask(taskId);

        // 既存の小タスクへの影響を確認
        assertEquals(1, updatedTask.getTotalSubTaskCount());

        SubTask subTask = updatedTask.getSubTasks().getFirst();

        assertEquals(existingSubTaskId, subTask.getId());
        assertEquals("既存の小タスク", subTask.getTaskName());
        assertFalse(subTask.isCompleted());

        // 親タスクへの影響を確認
        assertFalse(updatedTask.isCompleted());
        assertNull(updatedTask.getCompletedAt());
        assertEquals(0, updatedTask.getProgressPercentage());
        assertTrue(updatedTask.canCheer());
    }
    /** 異なる親タスクの小タスク操作拒否 */
    @Test
    void operateOtherTaskSubTaskTest() {
        Task taskA = createTestTask();
        Task taskB = createTestTask();

        Long taskAId = taskA.getId();
        Long taskBId = taskB.getId();

        taskService.addSubTask(taskAId, "小タスクA");
        taskService.addSubTask(taskBId, "小タスクB");

        entityManager.flush();
        entityManager.clear();

        Task savedTaskA = taskService.getTask(taskAId);
        Task savedTaskB = taskService.getTask(taskBId);

        Long subTaskAId = savedTaskA.getSubTasks().getFirst().getId();
        Long subTaskBId = savedTaskB.getSubTasks().getFirst().getId();

        assertNotEquals(taskAId, taskBId);
        assertNotEquals(subTaskAId, subTaskBId);

        // 異なる親タスクの小タスク名更新を拒否
        assertThrows(
                IllegalArgumentException.class,
                () -> taskService.updateSubTask(
                        taskAId, subTaskBId, "不正な更新"
                )
        );

        // 異なる親タスクの小タスク状態変更を拒否
        assertThrows(
                IllegalArgumentException.class,
                () -> taskService.updateSubTaskStatus(
                        taskAId, subTaskBId, true
                )
        );

        // 異なる親タスクの小タスク削除を拒否
        assertThrows(
                IllegalArgumentException.class,
                () -> taskService.deleteSubTask(taskAId, subTaskBId)
        );

        entityManager.flush();
        entityManager.clear();

        Task updatedTaskA = taskService.getTask(taskAId);
        Task updatedTaskB = taskService.getTask(taskBId);

        // 小タスクの件数を確認
        assertEquals(1, updatedTaskA.getTotalSubTaskCount());
        assertEquals(1, updatedTaskB.getTotalSubTaskCount());

        SubTask subTaskA = updatedTaskA.getSubTasks().getFirst();
        SubTask subTaskB = updatedTaskB.getSubTasks().getFirst();

        // 小タスクAへの影響を確認
        assertEquals(subTaskAId, subTaskA.getId());
        assertEquals("小タスクA", subTaskA.getTaskName());
        assertFalse(subTaskA.isCompleted());

        // 小タスクBへの影響を確認
        assertEquals(subTaskBId, subTaskB.getId());
        assertEquals("小タスクB", subTaskB.getTaskName());
        assertFalse(subTaskB.isCompleted());

        // 親タスクへの影響を確認
        assertFalse(updatedTaskA.isCompleted());
        assertFalse(updatedTaskB.isCompleted());
        assertNull(updatedTaskA.getCompletedAt());
        assertNull(updatedTaskB.getCompletedAt());
        assertEquals(0, updatedTaskA.getProgressPercentage());
        assertEquals(0, updatedTaskB.getProgressPercentage());
    }

    /** 親タスク削除時の小タスク連動削除 */
    @Test
    void deleteTaskWithSubTasksTest() {
        Task taskA = createTestTask();
        Task taskB = createTestTask();

        Long taskAId = taskA.getId();
        Long taskBId = taskB.getId();

        taskService.addSubTask(taskAId, "小タスクA-1");
        taskService.addSubTask(taskAId, "小タスクA-2");
        taskService.addSubTask(taskAId, "小タスクA-3");
        taskService.addSubTask(taskBId, "小タスクB-1");

        entityManager.flush();
        entityManager.clear();

        Task savedTaskA = taskService.getTask(taskAId);
        Task savedTaskB = taskService.getTask(taskBId);

        Long subTaskA1Id = savedTaskA.getSubTasks().get(0).getId();
        Long subTaskA2Id = savedTaskA.getSubTasks().get(1).getId();
        Long subTaskA3Id = savedTaskA.getSubTasks().get(2).getId();
        Long subTaskB1Id = savedTaskB.getSubTasks().getFirst().getId();

        long taskCount = taskRepository.count();
        long subTaskCount = subTaskRepository.count();

        // 削除前の件数を確認
        assertEquals(3, savedTaskA.getTotalSubTaskCount());
        assertEquals(1, savedTaskB.getTotalSubTaskCount());

        // 親タスクAを削除
        taskService.deleteTask(taskAId);

        entityManager.flush();
        entityManager.clear();

        // 親タスクAと小タスクの削除を確認
        assertFalse(taskRepository.existsById(taskAId));
        assertFalse(subTaskRepository.existsById(subTaskA1Id));
        assertFalse(subTaskRepository.existsById(subTaskA2Id));
        assertFalse(subTaskRepository.existsById(subTaskA3Id));

        // データベース全体の件数を確認
        assertEquals(taskCount - 1, taskRepository.count());
        assertEquals(subTaskCount - 3, subTaskRepository.count());

        // 親タスクBへの影響を確認
        assertTrue(taskRepository.existsById(taskBId));
        assertTrue(subTaskRepository.existsById(subTaskB1Id));

        Task remainingTask = taskService.getTask(taskBId);

        assertEquals(1, remainingTask.getTotalSubTaskCount());
        assertEquals(
                subTaskB1Id,
                remainingTask.getSubTasks().getFirst().getId()
        );
        assertEquals(
                "小タスクB-1",
                remainingTask.getSubTasks().getFirst().getTaskName()
        );
        assertFalse(remainingTask.isCompleted());
    }
    /** 完了済みタスクへの小タスク追加 */
    @Test
    void addSubTaskToCompletedTaskTest() {
        Task task = createTestTask();
        Long taskId = task.getId();

        // 応援してから親タスクを完了させる
        taskService.cheerTask(taskId);
        taskService.updateTaskStatus(taskId, true);

        entityManager.flush();
        entityManager.clear();

        // 小タスク追加前の状態を確認
        Task completedTask = taskService.getTask(taskId);

        assertTrue(completedTask.isCompleted());
        assertNotNull(completedTask.getCompletedAt());
        assertEquals(0, completedTask.getTotalSubTaskCount());
        assertFalse(completedTask.canCheer());

        // 完了済みタスクに小タスクを追加
        taskService.addSubTask(taskId, "追加の小タスク");

        entityManager.flush();
        entityManager.clear();

        Task updatedTask = taskService.getTask(taskId);

        // 小タスクの確認
        assertEquals(1, updatedTask.getTotalSubTaskCount());

        SubTask subTask = updatedTask.getSubTasks().getFirst();

        assertEquals("追加の小タスク", subTask.getTaskName());
        assertFalse(subTask.isCompleted());

        // 親タスクの状態を確認
        assertFalse(updatedTask.isCompleted());
        assertNull(updatedTask.getCompletedAt());
        assertEquals(0, updatedTask.getProgressPercentage());
        assertEquals(0, updatedTask.getProgressLevel());
        assertTrue(updatedTask.canCheer());
        assertEquals(1, updatedTask.getCheerCount());
    }
    /** 小タスク削除による親タスクの自動完了 */
    @Test
    void completeTaskByDeletingSubTaskTest() {
        Task task = createTestTask();
        Long taskId = task.getId();

        taskService.addSubTask(taskId, "完了する小タスク");
        taskService.addSubTask(taskId, "削除する小タスク");
        taskService.cheerTask(taskId);

        entityManager.flush();
        entityManager.clear();

        Task savedTask = taskService.getTask(taskId);

        Long completedSubTaskId =
                savedTask.getSubTasks().get(0).getId();
        Long deletedSubTaskId =
                savedTask.getSubTasks().get(1).getId();

        // 1件目の小タスクを完了させる
        taskService.updateSubTaskStatus(
                taskId, completedSubTaskId, true
        );

        entityManager.flush();
        entityManager.clear();

        // 削除前の状態を確認
        Task beforeTask = taskService.getTask(taskId);

        assertFalse(beforeTask.isCompleted());
        assertNull(beforeTask.getCompletedAt());
        assertEquals(2, beforeTask.getTotalSubTaskCount());
        assertEquals(1L, beforeTask.getCompletedSubTaskCount());
        assertEquals(50, beforeTask.getProgressPercentage());
        assertTrue(beforeTask.canCheer());

        // 未完了の小タスクを削除
        taskService.deleteSubTask(taskId, deletedSubTaskId);

        entityManager.flush();
        entityManager.clear();

        Task updatedTask = taskService.getTask(taskId);

        // 小タスクの状態を確認
        assertFalse(subTaskRepository.existsById(deletedSubTaskId));
        assertEquals(1, updatedTask.getTotalSubTaskCount());
        assertEquals(1L, updatedTask.getCompletedSubTaskCount());

        SubTask remainingSubTask = updatedTask.getSubTasks().getFirst();

        assertEquals(completedSubTaskId, remainingSubTask.getId());
        assertTrue(remainingSubTask.isCompleted());

        // 親タスクの自動完了を確認
        assertTrue(updatedTask.isCompleted());
        assertNotNull(updatedTask.getCompletedAt());
        assertEquals(100, updatedTask.getProgressPercentage());
        assertEquals(5, updatedTask.getProgressLevel());
        assertFalse(updatedTask.canCheer());
        assertEquals(1, updatedTask.getCheerCount());
    }
    /** 最後の小タスク削除時の進捗率と状態の確認 */
    @Test
    void deleteLastSubTaskProgressTest() {
        Task task = createTestTask();
        Long taskId = task.getId();

        taskService.addSubTask(taskId, "最後の小タスク");
        taskService.cheerTask(taskId);

        entityManager.flush();
        entityManager.clear();

        Task savedTask = taskService.getTask(taskId);

        Long subTaskId =
                savedTask.getSubTasks().getFirst().getId();

        // 小タスクを完了させる
        taskService.updateSubTaskStatus(taskId, subTaskId, true);

        entityManager.flush();
        entityManager.clear();

        // 削除前の状態を確認
        Task completedTask = taskService.getTask(taskId);

        assertTrue(completedTask.isCompleted());
        assertNotNull(completedTask.getCompletedAt());
        assertEquals(1, completedTask.getTotalSubTaskCount());
        assertEquals(1L, completedTask.getCompletedSubTaskCount());
        assertEquals(100, completedTask.getProgressPercentage());
        assertEquals(5, completedTask.getProgressLevel());
        assertFalse(completedTask.canCheer());

        // 最後の小タスクを削除
        taskService.deleteSubTask(taskId, subTaskId);

        entityManager.flush();
        entityManager.clear();

        Task updatedTask = taskService.getTask(taskId);

        // 小タスクの削除を確認
        assertFalse(subTaskRepository.existsById(subTaskId));
        assertTrue(updatedTask.getSubTasks().isEmpty());
        assertEquals(0, updatedTask.getTotalSubTaskCount());
        assertEquals(0L, updatedTask.getCompletedSubTaskCount());

        // 親タスクの状態と進捗率を確認
        assertFalse(updatedTask.isCompleted());
        assertNull(updatedTask.getCompletedAt());
        assertEquals(0, updatedTask.getProgressPercentage());
        assertEquals(0, updatedTask.getProgressLevel());
        assertTrue(updatedTask.canCheer());
        assertEquals(1, updatedTask.getCheerCount());
    }
    /** 優先度別のタスク取得と締切順の確認 */
    @Test
    void getActiveTasksByPriorityTest() {
        User user = createTestUser();
        Long userId = user.getId();

        LocalDateTime now = LocalDateTime.now();

        // あえて締切順ではない順序で登録
        Task highA = taskService.createTask(
                userId, "高優先度A", Priority.H,
                now.plusDays(10), "テスト用の説明"
        );

        Task mediumA = taskService.createTask(
                userId, "中優先度A", Priority.M,
                now.plusDays(5), "テスト用の説明"
        );

        Task highB = taskService.createTask(
                userId, "高優先度B", Priority.H,
                now.plusDays(3), "テスト用の説明"
        );

        Task lowA = taskService.createTask(
                userId, "低優先度A", Priority.L,
                now.plusDays(1), "テスト用の説明"
        );

        Task highC = taskService.createTask(
                userId, "高優先度C", Priority.H,
                now.plusDays(7), "テスト用の説明"
        );

        entityManager.flush();
        entityManager.clear();

        // 優先度別にDTOを取得
        List<TaskListDto> highTasks =
                taskService.getActiveTaskDtosByPriority(Priority.H);

        List<TaskListDto> mediumTasks =
                taskService.getActiveTaskDtosByPriority(Priority.M);

        List<TaskListDto> lowTasks =
                taskService.getActiveTaskDtosByPriority(Priority.L);

        // 優先度別の件数を確認
        assertEquals(3, highTasks.size());
        assertEquals(1, mediumTasks.size());
        assertEquals(1, lowTasks.size());

        // 優先度による分類を確認
        assertTrue(highTasks.stream()
                .allMatch(t -> t.priority() == Priority.H));

        assertTrue(mediumTasks.stream()
                .allMatch(t -> t.priority() == Priority.M));

        assertTrue(lowTasks.stream()
                .allMatch(t -> t.priority() == Priority.L));

        // 高優先度タスクの締切順を確認
        assertEquals(
                List.of(highB.getId(), highC.getId(), highA.getId()),
                highTasks.stream()
                        .map(TaskListDto::id)
                        .toList()
        );

        // 中・低優先度タスクの取得結果を確認
        assertEquals(mediumA.getId(), mediumTasks.getFirst().id());
        assertEquals(lowA.getId(), lowTasks.getFirst().id());
    }

    /** 進行中・期限切れ・完了済みタスクの分類 */
    @Test
    void classifyTasksByStatusTest() {
        User user = createTestUser();
        Long userId = user.getId();

        LocalDateTime now = LocalDateTime.now();

        // 進行中のタスク
        Task activeTask = taskService.createTask(
                userId, "進行中のタスク", Priority.H,
                now.plusDays(10), "テスト用の説明"
        );

        // 期限切れの未完了タスク
        Task expiredTask = taskService.createTask(
                userId, "期限切れのタスク", Priority.H,
                now.minusDays(10), "テスト用の説明"
        );

        // 締切前の完了済みタスク
        Task completedTask = taskService.createTask(
                userId, "完了済みのタスク", Priority.H,
                now.plusDays(5), "テスト用の説明"
        );

        // 締切を過ぎた完了済みタスク
        Task expiredCompletedTask = taskService.createTask(
                userId, "締切経過後の完了済みタスク", Priority.H,
                now.minusDays(5), "テスト用の説明"
        );

        taskService.updateTaskStatus(completedTask.getId(), true);
        taskService.updateTaskStatus(expiredCompletedTask.getId(), true);

        entityManager.flush();
        entityManager.clear();

        // 各一覧を取得
        List<TaskListDto> activeTasks =
                taskService.getActiveTaskDtosByPriority(Priority.H);

        List<TaskListDto> expiredTasks =
                taskService.getExpiredTaskDtos();

        List<TaskListDto> completedTasks =
                taskService.getCompletedTaskDtos();

        // 各一覧の件数を確認
        assertEquals(1, activeTasks.size());
        assertEquals(1, expiredTasks.size());
        assertEquals(2, completedTasks.size());

        // 進行中のタスクを確認
        assertEquals(
                activeTask.getId(),
                activeTasks.getFirst().id()
        );

        // 期限切れタスクを確認
        assertEquals(
                expiredTask.getId(),
                expiredTasks.getFirst().id()
        );

        // 完了済みタスクのID一覧を取得
        List<Long> completedTaskIds = completedTasks.stream()
                .map(TaskListDto::id)
                .toList();

        // 締切に関係なく完了済み一覧に含まれることを確認
        assertTrue(completedTaskIds.contains(completedTask.getId()));
        assertTrue(completedTaskIds.contains(expiredCompletedTask.getId()));
    }
    /** タスク詳細DTOへの変換 */
    @Test
    void getTaskDetailDtoTest() {
        User user = createTestUser();

        LocalDateTime deadline =
                LocalDateTime.now().plusDays(10).withNano(0);

        Task task = taskService.createTask(
                user.getId(),
                "DTO変換テスト",
                Priority.M,
                deadline,
                "DTO変換確認用の説明"
        );

        Long taskId = task.getId();

        taskService.addSubTask(taskId, "完了済みの小タスク");
        taskService.addSubTask(taskId, "未完了の小タスク");

        taskService.cheerTask(taskId);
        taskService.cheerTask(taskId);

        entityManager.flush();
        entityManager.clear();

        Task savedTask = taskService.getTask(taskId);

        Long firstSubTaskId =
                savedTask.getSubTasks().getFirst().getId();

        Long secondSubTaskId =
                savedTask.getSubTasks().getLast().getId();

        taskService.updateSubTaskStatus(
                taskId, firstSubTaskId, true
        );

        entityManager.flush();
        entityManager.clear();

        // 詳細DTOを取得
        TaskDetailDto dto = taskService.getTaskDetailDto(taskId);

        // 基本情報
        assertEquals(taskId, dto.id());
        assertEquals("DTO変換テスト", dto.taskName());
        assertEquals(Priority.M, dto.priority());
        assertEquals(deadline, dto.deadline());
        assertEquals("DTO変換確認用の説明", dto.description());

        // タスクの状態
        assertFalse(dto.completed());
        assertFalse(dto.expired());
        assertTrue(dto.canCheer());

        // 応援数と進捗情報
        assertEquals(2, dto.cheerCount());
        assertEquals(50, dto.progressPercentage());
        assertEquals(2, dto.progressLevel());
        assertEquals(2, dto.totalSubTaskCount());
        assertEquals(1L, dto.completedSubTaskCount());

        // 小タスクの件数
        assertEquals(2, dto.subTasks().size());

        // 1件目の小タスク
        var firstSubTask = dto.subTasks().getFirst();

        assertEquals(firstSubTaskId, firstSubTask.id());
        assertEquals("完了済みの小タスク", firstSubTask.taskName());
        assertTrue(firstSubTask.completed());

        // 2件目の小タスク
        var secondSubTask = dto.subTasks().getLast();

        assertEquals(secondSubTaskId, secondSubTask.id());
        assertEquals("未完了の小タスク", secondSubTask.taskName());
        assertFalse(secondSubTask.completed());

        // 小タスクの並び順
        assertTrue(
                firstSubTask.sortOrder() < secondSubTask.sortOrder()
        );
    }
    // 進行中タスクのページ取得テスト
    @Test
    void getActiveTaskDtoPageTest() {
        User user = createTestUser();
        LocalDateTime now = LocalDateTime.now();
        // 各優先度4件、合計12件を登録
        for (int i = 4; i >= 1; i--) {
            for (Priority priority : Priority.values()) {
                taskService.createTask(
                        user.getId(),
                        priority.name() + "-" + i,
                        priority,
                        now.plusDays(i),
                        "ページネーションテスト"
                );
            }
        }
        entityManager.flush();
        entityManager.clear();
        // 1ページ目
        Page<TaskListDto> firstPage =
                taskService.getActiveTaskDtoPage(
                        now, PageRequest.of(0, 5)
                );
        // 2ページ目
        Page<TaskListDto> secondPage =
                taskService.getActiveTaskDtoPage(
                        now, PageRequest.of(1, 5)
                );
        // 3ページ目
        Page<TaskListDto> thirdPage =
                taskService.getActiveTaskDtoPage(
                        now, PageRequest.of(2, 5)
                );
        // 総件数・総ページ数
        assertEquals(12L, firstPage.getTotalElements());
        assertEquals(3, firstPage.getTotalPages());
        // 各ページの取得件数
        assertEquals(5, firstPage.getNumberOfElements());
        assertEquals(5, secondPage.getNumberOfElements());
        assertEquals(2, thirdPage.getNumberOfElements());
        // 1ページ目の並び順
        assertEquals(
                List.of("H-1", "H-2", "H-3", "H-4", "M-1"),
                firstPage.getContent().stream()
                        .map(TaskListDto::taskName)
                        .toList()
        );
        // 2ページ目の並び順
        assertEquals(
                List.of("M-2", "M-3", "M-4", "L-1", "L-2"),
                secondPage.getContent().stream()
                        .map(TaskListDto::taskName)
                        .toList()
        );
        // 3ページ目の並び順
        assertEquals(
                List.of("L-3", "L-4"),
                thirdPage.getContent().stream()
                        .map(TaskListDto::taskName)
                        .toList()
        );
        // ページ移動の可否
        assertFalse(firstPage.hasPrevious());
        assertTrue(firstPage.hasNext());

        assertTrue(secondPage.hasPrevious());
        assertTrue(secondPage.hasNext());

        assertTrue(thirdPage.hasPrevious());
        assertFalse(thirdPage.hasNext());
    }
    // 期限切れタスクのページ取得テスト
    @Test
    void getExpiredTaskDtoPageTest() {
        User user = createTestUser();
        LocalDateTime now = LocalDateTime.now().withNano(0);
        // 期限切れタスクを7件登録
        for (int i = 1; i <= 7; i++) {
            taskService.createTask(
                    user.getId(),
                    "期限切れ-" + i,
                    Priority.M,
                    now.minusDays(i),
                    "期限切れテスト"
            );
        }
        // 取得対象外：進行中タスク
        taskService.createTask(
                user.getId(),
                "進行中タスク",
                Priority.H,
                now.plusDays(10),
                "取得対象外"
        );
        // 取得対象外：期限切れ・完了済みタスク
        Task completedTask = taskService.createTask(
                user.getId(),
                "完了済みタスク",
                Priority.L,
                now.minusDays(10),
                "取得対象外"
        );
        taskService.updateTaskStatus(
                completedTask.getId(), true
        );
        entityManager.flush();
        entityManager.clear();
        // 1ページ目
        Page<TaskListDto> firstPage =
                taskService.getExpiredTaskDtoPage(
                        now, PageRequest.of(0, 5)
                );
        // 2ページ目
        Page<TaskListDto> secondPage =
                taskService.getExpiredTaskDtoPage(
                        now, PageRequest.of(1, 5)
                );
        // 総件数・総ページ数
        assertEquals(7L, firstPage.getTotalElements());
        assertEquals(2, firstPage.getTotalPages());
        // 取得件数
        assertEquals(5, firstPage.getNumberOfElements());
        assertEquals(2, secondPage.getNumberOfElements());
        // 1ページ目の並び順
        assertEquals(
                List.of(
                        "期限切れ-7",
                        "期限切れ-6",
                        "期限切れ-5",
                        "期限切れ-4",
                        "期限切れ-3"
                ),
                firstPage.getContent().stream()
                        .map(TaskListDto::taskName)
                        .toList()
        );
        // 2ページ目の並び順
        assertEquals(
                List.of("期限切れ-2", "期限切れ-1"),
                secondPage.getContent().stream()
                        .map(TaskListDto::taskName)
                        .toList()
        );
        // ページ移動の可否
        assertFalse(firstPage.hasPrevious());
        assertTrue(firstPage.hasNext());

        assertTrue(secondPage.hasPrevious());
        assertFalse(secondPage.hasNext());
    }
    // 完了済みタスクのページ取得テスト
    @Test
    void getCompletedTaskDtoPageTest() {
        User user = createTestUser();
        LocalDateTime now = LocalDateTime.now().withNano(0);

        // 完了済みタスクを7件登録
        for (int i = 1; i <= 7; i++) {
            Task task = taskService.createTask(
                    user.getId(),
                    "完了済み-" + i,
                    Priority.M,
                    now.plusDays(10),
                    "完了済みテスト"
            );

            taskService.updateTaskStatus(task.getId(), true);
            entityManager.flush();
            // 1件目と2件目は同じ完了日時に設定
            LocalDateTime completedAt =
                    now.minusDays(i == 2 ? 1 : i);
            // テスト用の完了日時を設定
            entityManager.createQuery("""
                UPDATE Task t
                SET t.completedAt = :completedAt
                WHERE t.id = :taskId
                """)
                    .setParameter("completedAt", completedAt)
                    .setParameter("taskId", task.getId())
                    .executeUpdate();
        }
        // 取得対象外：進行中タスク
        taskService.createTask(
                user.getId(),
                "進行中タスク",
                Priority.H,
                now.plusDays(10),
                "取得対象外"
        );
        // 取得対象外：期限切れタスク
        taskService.createTask(
                user.getId(),
                "期限切れタスク",
                Priority.L,
                now.minusDays(10),
                "取得対象外"
        );
        entityManager.flush();
        entityManager.clear();
        // 1ページ目
        Page<TaskListDto> firstPage =
                taskService.getCompletedTaskDtoPage(
                        PageRequest.of(0, 5)
                );
        // 2ページ目
        Page<TaskListDto> secondPage =
                taskService.getCompletedTaskDtoPage(
                        PageRequest.of(1, 5)
                );
        // 総件数・総ページ数
        assertEquals(7L, firstPage.getTotalElements());
        assertEquals(2, firstPage.getTotalPages());
        // 取得件数
        assertEquals(5, firstPage.getNumberOfElements());
        assertEquals(2, secondPage.getNumberOfElements());
        // 1ページ目の並び順
        assertEquals(
                List.of(
                        "完了済み-2",
                        "完了済み-1",
                        "完了済み-3",
                        "完了済み-4",
                        "完了済み-5"
                ),
                firstPage.getContent().stream()
                        .map(TaskListDto::taskName)
                        .toList()
        );
        // 2ページ目の並び順
        assertEquals(
                List.of("完了済み-6", "完了済み-7"),
                secondPage.getContent().stream()
                        .map(TaskListDto::taskName)
                        .toList()
        );
        // ページ移動の可否
        assertFalse(firstPage.hasPrevious());
        assertTrue(firstPage.hasNext());

        assertTrue(secondPage.hasPrevious());
        assertFalse(secondPage.hasNext());
    }
    // ページネーションの境界値テスト
    @Test
    void paginationBoundaryTest() {
        User user = createTestUser();
        Long userId = user.getId();
        LocalDateTime now = LocalDateTime.now().withNano(0);
        // 0件の場合
        assertTaskPages(now, 0, 0L, 0, 0);
        for (int i = 1; i <= 6; i++) {
            // 進行中
            taskService.createTask(
                    userId,
                    "進行中-" + i,
                    Priority.H,
                    now.plusDays(i),
                    "境界値テスト"
            );
            // 期限切れ
            taskService.createTask(
                    userId,
                    "期限切れ-" + i,
                    Priority.M,
                    now.minusDays(i),
                    "境界値テスト"
            );
            // 完了済み
            Task completedTask = taskService.createTask(
                    userId,
                    "完了済み-" + i,
                    Priority.L,
                    now.plusDays(i),
                    "境界値テスト"
            );
            taskService.updateTaskStatus(
                    completedTask.getId(), true
            );
            // 5件登録時の検証
            if (i == 5) {
                entityManager.flush();
                entityManager.clear();

                assertTaskPages(now, 0, 5L, 1, 5);
            }
        }
        entityManager.flush();
        entityManager.clear();

        // 6件登録時の1ページ目
        assertTaskPages(now, 0, 6L, 2, 5);
        // 6件登録時の2ページ目
        assertTaskPages(now, 1, 6L, 2, 1);
    }
    // 各タスク区分のページ情報を共通検証
    private void assertTaskPages(
            LocalDateTime now,
            int pageIndex,
            long expectedTotalElements,
            int expectedTotalPages,
            int expectedNumberOfElements
    ) {
        PageRequest pageable = PageRequest.of(pageIndex, 5);
        List<Page<TaskListDto>> pages = List.of(
                taskService.getActiveTaskDtoPage(now, pageable),
                taskService.getExpiredTaskDtoPage(now, pageable),
                taskService.getCompletedTaskDtoPage(pageable)
        );
        for (Page<TaskListDto> page : pages) {
            assertEquals(
                    expectedTotalElements,
                    page.getTotalElements()
            );
            assertEquals(
                    expectedTotalPages,
                    page.getTotalPages()
            );
            assertEquals(
                    expectedNumberOfElements,
                    page.getNumberOfElements()
            );
        }
    }
}