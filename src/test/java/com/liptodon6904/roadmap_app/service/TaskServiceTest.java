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


}