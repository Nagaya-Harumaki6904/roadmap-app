package com.liptodon6904.roadmap_app.controller;

import com.liptodon6904.roadmap_app.dto.TaskDetailDto;
import com.liptodon6904.roadmap_app.entity.Task;
import com.liptodon6904.roadmap_app.entity.User;
import com.liptodon6904.roadmap_app.repository.UserRepository;
import com.liptodon6904.roadmap_app.repository.TaskRepository;
import com.liptodon6904.roadmap_app.entity.Priority;
import com.liptodon6904.roadmap_app.entity.Role;
import com.liptodon6904.roadmap_app.service.TaskService;
import jakarta.persistence.EntityManager;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.MediaType;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class TaskControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private TaskService taskService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private TaskRepository taskRepository;

    private User createTestUser() {
        return userRepository.save(new User(
             "test_" + UUID.randomUUID(),
                null,
                "dummy-password-hash",
                Role.ADMIN
        ));
    }

    private Task createTestTask() {
        User user = createTestUser();
        return taskService.createTask(
                user.getId(),
                "テストタスク",
                Priority.H,
                LocalDateTime.now().plusDays(10),
                "テスト用の説明"
        );
    }

    /** ルートURLからタスク一覧へのリダイレクト */
    @Test
    void redirectToTaskListTest() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/tasks"));
    }

    /** タスク一覧画面の取得 */
    @Test
    void getTaskListTest() throws Exception {
        mockMvc.perform(get("/tasks"))
                .andExpect(status().isOk())
                .andExpect(view().name("tasks/list"))
                .andExpect(model().attributeExists(
                        "highTasks",
                        "mediumTasks",
                        "lowTasks",
                        "expiredTasks",
                        "completedTasks"
                ));
    }
    /** タスク詳細画面の取得 */
    @Test
    void getTaskDetailTest() throws Exception {
        Task task = createTestTask();
        Long taskId = task.getId();

        taskService.addSubTask(taskId, "テスト用の小タスク");
        entityManager.flush();
        entityManager.clear();

        var result = mockMvc.perform(get("/tasks/{id}", taskId))
                .andExpect(status().isOk())
                .andExpect(view().name("tasks/detail"))
                .andExpect(model().attributeExists("task"))
                .andReturn();
        // Modelから詳細DTOを取得
        var modelAndView = result.getModelAndView();
        assertNotNull(modelAndView);
        TaskDetailDto dto = assertInstanceOf(
                TaskDetailDto.class,
                modelAndView.getModel().get("task")
        );

        // タスク情報を確認
        assertEquals(taskId, dto.id());
        assertEquals("テストタスク", dto.taskName());
        assertEquals(Priority.H, dto.priority());
        assertEquals("テスト用の説明", dto.description());
        assertFalse(dto.completed());
        assertTrue(dto.canCheer());

        // 小タスク情報を確認
        assertEquals(1, dto.subTasks().size());
        assertEquals(
                "テスト用の小タスク",
                dto.subTasks().getFirst().taskName()
        );
    }
    /** 存在しないタスクの詳細取得 */
    @Test
    void getNonExistentTaskDetailTest() throws Exception {
        Long taskId = Long.MAX_VALUE;

        // 指定したIDが存在しないことを確認
        assertFalse(taskRepository.existsById(taskId));

        // 存在しないタスクへのアクセス
        mockMvc.perform(get("/tasks/{id}", taskId))
                .andExpect(status().isNotFound());
    }
    /** 応援ボタンの正常処理 */
    @Test
    void cheerTaskTest() throws Exception {
        Task task = createTestTask();
        Long taskId = task.getId();

        entityManager.flush();
        entityManager.clear();

        // 応援前の状態を確認
        assertEquals(0, taskService.getTask(taskId).getCheerCount());

        // 1回目の応援
        mockMvc.perform(post("/tasks/{id}/cheer", taskId)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.taskId").value(taskId))
                .andExpect(jsonPath("$.cheerCount").value(1));

        // 2回目の応援
        mockMvc.perform(post("/tasks/{id}/cheer", taskId)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId").value(taskId))
                .andExpect(jsonPath("$.cheerCount").value(2));

        entityManager.flush();
        entityManager.clear();

        // DBに保存された応援数を確認
        Task savedTask = taskService.getTask(taskId);

        assertEquals(2, savedTask.getCheerCount());
        assertFalse(savedTask.isCompleted());
        assertTrue(savedTask.canCheer());
    }

    /** 期限切れタスクへの応援拒否 */
    @Test
    void cheerExpiredTaskTest() throws Exception {
        User user = createTestUser();

        Task task = taskService.createTask(
                user.getId(),
                "期限切れのテストタスク",
                Priority.H,
                LocalDateTime.now().minusDays(1),
                "テスト用の説明"
        );

        Long taskId = task.getId();

        entityManager.flush();
        entityManager.clear();

        // 応援前の状態を確認
        Task expiredTask = taskService.getTask(taskId);

        assertTrue(expiredTask.isExpired());
        assertFalse(expiredTask.isCompleted());
        assertFalse(expiredTask.canCheer());
        assertEquals(0, expiredTask.getCheerCount());

        // 期限切れタスクへの応援
        mockMvc.perform(post("/tasks/{id}/cheer", taskId)
                        .with(csrf()))
                .andExpect(status().isConflict());

        entityManager.flush();
        entityManager.clear();

        // 応援数とタスク状態が変化していないことを確認
        Task savedTask = taskService.getTask(taskId);

        assertEquals(0, savedTask.getCheerCount());
        assertTrue(savedTask.isExpired());
        assertFalse(savedTask.isCompleted());
        assertFalse(savedTask.canCheer());
    }
    /** 完了済みタスクへの応援拒否 */
    @Test
    void cheerCompletedTaskTest() throws Exception {
        Task task = createTestTask();
        Long taskId = task.getId();

        // 応援してからタスクを完了
        taskService.cheerTask(taskId);
        taskService.updateTaskStatus(taskId, true);

        entityManager.flush();
        entityManager.clear();

        // 応援前の状態を確認
        Task completedTask = taskService.getTask(taskId);

        assertTrue(completedTask.isCompleted());
        assertNotNull(completedTask.getCompletedAt());
        assertFalse(completedTask.canCheer());
        assertEquals(1, completedTask.getCheerCount());

        // 完了済みタスクへの応援
        mockMvc.perform(post("/tasks/{id}/cheer", taskId)
                        .with(csrf()))
                .andExpect(status().isConflict());

        entityManager.flush();
        entityManager.clear();

        // 応援数とタスク状態が変化していないことを確認
        Task savedTask = taskService.getTask(taskId);

        assertTrue(savedTask.isCompleted());
        assertNotNull(savedTask.getCompletedAt());
        assertFalse(savedTask.isExpired());
        assertFalse(savedTask.canCheer());
        assertEquals(1, savedTask.getCheerCount());
        assertEquals(100, savedTask.getProgressPercentage());
    }
}
