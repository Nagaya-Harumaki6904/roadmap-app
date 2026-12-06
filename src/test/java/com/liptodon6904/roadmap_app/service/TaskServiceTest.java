package com.liptodon6904.roadmap_app.service;

import com.liptodon6904.roadmap_app.entity.Task;
import com.liptodon6904.roadmap_app.entity.User;
import com.liptodon6904.roadmap_app.entity.Role;
import com.liptodon6904.roadmap_app.entity.Priority;
import com.liptodon6904.roadmap_app.repository.UserRepository;
import com.liptodon6904.roadmap_app.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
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
    void deleteTaskTast() {
        Task task = createTestTask();
        Long taskId = task.getId();

        taskService.deleteTask(taskId);

        taskRepository.flush();
        entityManager.clear();

        assertFalse(taskRepository.existsById(taskId));
    }


}