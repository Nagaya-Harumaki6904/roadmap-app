package com.liptodon6904.roadmap_app.controller;

import com.liptodon6904.roadmap_app.entity.Task;
import com.liptodon6904.roadmap_app.entity.User;
import com.liptodon6904.roadmap_app.entity.Priority;
import com.liptodon6904.roadmap_app.entity.Role;
import com.liptodon6904.roadmap_app.repository.TaskRepository;
import com.liptodon6904.roadmap_app.repository.UserRepository;
import com.liptodon6904.roadmap_app.service.TaskService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class SecurityControllerTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private TaskService taskService;
    @Autowired
    private TaskRepository taskRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private EntityManager entityManager;

    private User createTestUser() {
        return userRepository.save(
                new User(
                        "test_" + UUID.randomUUID(),
                        null,
                        "dummy-password-hash",
                        Role.ADMIN
                )
        );
    }
    private Task createTestTask() {
        User admin = createTestUser();
        return taskService.createTask(
                admin.getId(),
                "テストタスク",
                Priority.H,
                LocalDateTime.now().plusDays(10),
                "テスト用の説明"
        );
    }

    /** 未認証ユーザーによる管理画面へのアクセス制限 */
    @Test
    void anonymousAdminAccessTest() throws Exception {
        // 新規登録画面へのアクセス
        mockMvc.perform(get("/admin/tasks/new"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login"));
        // 編集画面へのアクセス
        mockMvc.perform(get("/admin/tasks/{id}/edit", 1L))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login"));
    }
    /** 一般ユーザーによる管理画面へのアクセス制限 */
    @Test
    void generalUserAdminAccessTest() throws Exception {
        // 新規登録画面へのアクセス
        mockMvc.perform(get("/admin/tasks/new")
                        .with(user("viewer").roles("USER")))
                .andExpect(status().isForbidden());
        // 編集画面へのアクセス
        mockMvc.perform(get("/admin/tasks/{id}/edit", 1L)
                        .with(user("viewer").roles("USER")))
                .andExpect(status().isForbidden());
    }
    /** 未認証ユーザーによるタスク削除の拒否 */
    @Test
    void anonymousDeleteTaskTest() throws Exception {
        Task task = createTestTask();
        Long taskId = task.getId();

        entityManager.flush();
        entityManager.clear();

        long countBefore = taskRepository.count();

        // 未認証状態で削除リクエストを送信
        mockMvc.perform(
                        post("/admin/tasks/{id}/delete", taskId)
                                .with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login"));
        entityManager.flush();
        entityManager.clear();

        // タスクが削除されていないことを確認
        assertTrue(taskRepository.existsById(taskId));
        assertEquals(countBefore, taskRepository.count());

        Task savedTask = taskService.getTask(taskId);

        assertEquals("テストタスク", savedTask.getTaskName());
        assertFalse(savedTask.isCompleted());
        assertEquals(0, savedTask.getCheerCount());
    }
    /** 一般ユーザーによるタスク削除の拒否 */
    @Test
    void generalUserDeleteTaskTest() throws Exception {
        Task task = createTestTask();
        Long taskId = task.getId();

        entityManager.flush();
        entityManager.clear();

        long countBefore = taskRepository.count();
        // 一般ユーザーとして削除リクエストを送信
        mockMvc.perform(
                post("/admin/tasks/{id}/delete", taskId)
                        .with(user("viewer").roles("USER"))
                        .with(csrf()))
                .andExpect(status().isForbidden());
        entityManager.flush();
        entityManager.clear();

        // タスクが削除されていないことを確認
        assertTrue(taskRepository.existsById(taskId));
        assertEquals(countBefore, taskRepository.count());

        Task savedTask = taskService.getTask(taskId);

        assertEquals("テストタスク", savedTask.getTaskName());
        assertFalse(savedTask.isCompleted());
        assertEquals(0, savedTask.getCheerCount());
    }
}
