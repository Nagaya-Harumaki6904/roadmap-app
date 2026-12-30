package com.liptodon6904.roadmap_app.controller;

import com.liptodon6904.roadmap_app.entity.Task;
import com.liptodon6904.roadmap_app.entity.User;
import com.liptodon6904.roadmap_app.entity.Priority;
import com.liptodon6904.roadmap_app.entity.Role;
import com.liptodon6904.roadmap_app.repository.TaskRepository;
import com.liptodon6904.roadmap_app.repository.UserRepository;
import com.liptodon6904.roadmap_app.service.TaskService;
import com.liptodon6904.roadmap_app.repository.SubTaskRepository;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.MediaType;

import java.time.LocalDate;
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
    @Autowired
    private SubTaskRepository subTaskRepository;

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

    /** 一般ユーザーによる小タスク操作の拒否 */
    @Test
    void generalUserSubTaskOperationTest() throws Exception {
        Task task = createTestTask();
        Long taskId = task.getId();

        taskService.addSubTask(taskId, "テスト用の小タスク");
        taskService.cheerTask(taskId);

        entityManager.flush();
        entityManager.clear();

        Task savedTask = taskService.getTask(taskId);
        Long subTaskId = savedTask.getSubTasks().getFirst().getId();

        long countBefore = subTaskRepository.count();

        // 小タスクの追加を拒否
        mockMvc.perform(
                post("/admin/tasks/{taskId}/subtasks", taskId)
                        .with(user("viewer").roles("USER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                    {"taskName": "不正な追加"}
                                    """))
                .andExpect(status().isForbidden());
        // 小タスクの名称変更を拒否
        mockMvc.perform(
                        patch(
                                "/admin/tasks/{taskId}/subtasks/{subTaskId}",
                                taskId,
                                subTaskId
                        )
                                .with(user("viewer").roles("USER"))
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                    {"taskName": "不正な名称変更"}
                                    """))
                .andExpect(status().isForbidden());

        // 小タスクの完了状態変更を拒否
        mockMvc.perform(
                        patch(
                                "/admin/tasks/{taskId}/subtasks/{subTaskId}/status",
                                taskId,
                                subTaskId
                        )
                                .with(user("viewer").roles("USER"))
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                    {"completed": true}
                                    """))
                .andExpect(status().isForbidden());

        // 小タスクの削除を拒否
        mockMvc.perform(
                        delete(
                                "/admin/tasks/{taskId}/subtasks/{subTaskId}",
                                taskId,
                                subTaskId
                        )
                                .with(user("viewer").roles("USER"))
                                .with(csrf()))
                .andExpect(status().isForbidden());

        entityManager.flush();
        entityManager.clear();

        // 小タスクのデータが変更されていないことを確認
        assertEquals(countBefore, subTaskRepository.count());
        assertTrue(subTaskRepository.existsById(subTaskId));

        Task unchangedTask = taskService.getTask(taskId);

        assertEquals(1, unchangedTask.getTotalSubTaskCount());
        assertEquals(0L, unchangedTask.getCompletedSubTaskCount());

        var unchangedSubTask =
                unchangedTask.getSubTasks().getFirst();

        assertEquals(subTaskId, unchangedSubTask.getId());
        assertEquals("テスト用の小タスク",
                unchangedSubTask.getTaskName());
        assertFalse(unchangedSubTask.isCompleted());

        // 親タスクの状態も変更されていないことを確認
        assertFalse(unchangedTask.isCompleted());
        assertNull(unchangedTask.getCompletedAt());
        assertEquals(0, unchangedTask.getProgressPercentage());
        assertEquals(0, unchangedTask.getProgressLevel());
        assertEquals(1, unchangedTask.getCheerCount());
        assertTrue(unchangedTask.canCheer());
    }
    /** CSRFトークンなしのタスク削除の拒否 */
    @Test
    void deleteTaskWithoutCsrfTest() throws Exception {
        Task task = createTestTask();
        Long taskId = task.getId();

        taskService.addSubTask(taskId, "テスト用の小タスク");
        taskService.cheerTask(taskId);

        entityManager.flush();
        entityManager.clear();

        Task savedTask = taskService.getTask(taskId);
        Long subTaskId = savedTask.getSubTasks().getFirst().getId();

        long taskCountBefore = taskRepository.count();
        long subTaskCountBefore = subTaskRepository.count();

        // CSRFトークンなしで削除リクエストを送信
        mockMvc.perform(
                        post("/admin/tasks/{id}/delete", taskId)
                                .with(user("admin").roles("ADMIN")))
                .andExpect(status().isForbidden());

        entityManager.flush();
        entityManager.clear();

        // 親タスクと小タスクが削除されていないことを確認
        assertTrue(taskRepository.existsById(taskId));
        assertTrue(subTaskRepository.existsById(subTaskId));

        assertEquals(taskCountBefore, taskRepository.count());
        assertEquals(subTaskCountBefore, subTaskRepository.count());

        Task unchangedTask = taskService.getTask(taskId);

        assertEquals("テストタスク", unchangedTask.getTaskName());
        assertEquals(1, unchangedTask.getTotalSubTaskCount());
        assertEquals(0L, unchangedTask.getCompletedSubTaskCount());
        assertFalse(unchangedTask.isCompleted());
        assertNull(unchangedTask.getCompletedAt());
        assertEquals(1, unchangedTask.getCheerCount());
        assertEquals(0, unchangedTask.getProgressPercentage());
        assertTrue(unchangedTask.canCheer());

        var unchangedSubTask =
                unchangedTask.getSubTasks().getFirst();

        assertEquals(subTaskId, unchangedSubTask.getId());
        assertEquals("テスト用の小タスク",
                unchangedSubTask.getTaskName());
        assertFalse(unchangedSubTask.isCompleted());
    }
    /** 不正なCSRFトークンによるタスク削除の拒否 */
    @Test
    void deleteTaskWithInvalidCsrfTest() throws Exception {
        Task task = createTestTask();
        Long taskId = task.getId();

        taskService.addSubTask(taskId, "テスト用の小タスク");
        taskService.cheerTask(taskId);

        entityManager.flush();
        entityManager.clear();

        Task savedTask = taskService.getTask(taskId);
        Long subTaskId = savedTask.getSubTasks().getFirst().getId();

        long taskCountBefore = taskRepository.count();
        long subTaskCountBefore = subTaskRepository.count();

        // 不正なCSRFトークンで削除リクエストを送信
        mockMvc.perform(
                        post("/admin/tasks/{id}/delete", taskId)
                                .with(user("admin").roles("ADMIN"))
                                .with(csrf().useInvalidToken()))
                .andExpect(status().isForbidden());

        entityManager.flush();
        entityManager.clear();

        // 親タスクと小タスクが保持されていることを確認
        assertTrue(taskRepository.existsById(taskId));
        assertTrue(subTaskRepository.existsById(subTaskId));

        assertEquals(taskCountBefore, taskRepository.count());
        assertEquals(subTaskCountBefore, subTaskRepository.count());

        Task unchangedTask = taskService.getTask(taskId);

        assertEquals("テストタスク", unchangedTask.getTaskName());
        assertEquals(1, unchangedTask.getTotalSubTaskCount());
        assertEquals(0L, unchangedTask.getCompletedSubTaskCount());
        assertFalse(unchangedTask.isCompleted());
        assertNull(unchangedTask.getCompletedAt());
        assertEquals(1, unchangedTask.getCheerCount());
        assertEquals(0, unchangedTask.getProgressPercentage());
        assertTrue(unchangedTask.canCheer());

        var unchangedSubTask =
                unchangedTask.getSubTasks().getFirst();

        assertEquals(subTaskId, unchangedSubTask.getId());
        assertEquals("テスト用の小タスク",
                unchangedSubTask.getTaskName());
        assertFalse(unchangedSubTask.isCompleted());
    }
    /** 応援操作におけるCSRFトークンの検証 */
    @Test
    void cheerTaskCsrfTest() throws Exception {
        Task task = createTestTask();
        Long taskId = task.getId();

        entityManager.flush();
        entityManager.clear();

        Task savedTask = taskService.getTask(taskId);
        assertEquals(0, savedTask.getCheerCount());
        assertTrue(savedTask.canCheer());

        long taskCountBefore = taskRepository.count();

        // CSRFトークンなし
        mockMvc.perform(
                        post("/tasks/{id}/cheer", taskId))
                .andExpect(status().isForbidden());
        entityManager.flush();
        entityManager.clear();

        assertEquals(0, taskService.getTask(taskId).getCheerCount());

        // 不正なCSRFトークン
        mockMvc.perform(post("/tasks/{id}/cheer", taskId).with(csrf().useInvalidToken()))
                .andExpect(status().isForbidden());
        entityManager.flush();
        entityManager.clear();

        assertEquals(0, taskService.getTask(taskId).getCheerCount());

        // 正常なCSRFトークン
        mockMvc.perform(post("/tasks/{id}/cheer", taskId).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId").value(taskId))
                .andExpect(jsonPath("$.cheerCount").value(1));
        entityManager.flush();
        entityManager.clear();
        // データベースの最終状態を確認
        assertEquals(taskCountBefore, taskRepository.count());

        Task updatedTask = taskService.getTask(taskId);

        assertEquals("テストタスク", updatedTask.getTaskName());
        assertEquals(1, updatedTask.getCheerCount());
        assertFalse(updatedTask.isCompleted());
        assertNull(updatedTask.getCompletedAt());
        assertEquals(0, updatedTask.getTotalSubTaskCount());
        assertEquals(0, updatedTask.getProgressPercentage());
        assertTrue(updatedTask.canCheer());
    }
    /** 親タスクの新規登録時の入力値検証 */
    @Test
    void createTaskValidationTest() throws Exception {
        User admin = createTestUser();
        String username = admin.getUsername();
        String validDate = LocalDate.now().plusDays(10).toString();

        entityManager.flush();
        entityManager.clear();

        long taskCountBefore = taskRepository.count();

        // 入力項目と不正な値の組み合わせ
        String[][] invalidInputs = {
                {"taskName", ""},
                {"taskName", "   "},
                {"taskName", "あ".repeat(51)},
                {"description", "あ".repeat(501)},
                {"deadlineDate", ""},
                {"deadlineDate", "invalid-date"},
                {"priority", ""},
                {"priority", "X"}
        };
        for (String[] invalidInput : invalidInputs) {
            String field = invalidInput[0];
            String value = invalidInput[1];

            mockMvc.perform(
                    post("/admin/tasks")
                            .with(user(username).roles("ADMIN"))
                            .with(csrf())
                            .param("taskName", field.equals("taskName") ? value : "正常なタスク名")
                            .param("description", field.equals("description") ? value : "正常な説明")
                            .param("deadlineDate", field.equals("deadlineDate") ? value : validDate)
                            .param("deadlineTime", "18:00")
                            .param("priority", field.equals("priority") ? value : "H"))
                    .andExpect(status().isOk())
                    .andExpect(view().name("tasks/form"))
                    .andExpect(model().attributeHasFieldErrors("taskForm", field))
                    .andExpect(model().attribute("editMode", false));
            entityManager.flush();
            entityManager.clear();

            // 不正なタスクが登録されていないことを確認
            assertEquals(taskCountBefore, taskRepository.count(), "不正な入力値による登録" + field);
        }
    }
    /** 親タスクの編集時の入力値検証 */
    @Test
    void updateTaskValidationTest() throws Exception {
        Task task = createTestTask();
        Long taskId = task.getId();

        taskService.addSubTask(taskId, "テスト用の小タスク");
        taskService.cheerTask(taskId);

        entityManager.flush();
        entityManager.clear();

        Task savedTask = taskService.getTask(taskId);

        String originalName = savedTask.getTaskName();
        String originalDescription = savedTask.getDescription();
        Priority originalPriority = savedTask.getPriority();
        LocalDateTime originalDeadline = savedTask.getDeadline();

        Long subTaskId = savedTask.getSubTasks().getFirst().getId();

        long taskCountBefore = taskRepository.count();
        long subTaskCountBefore = subTaskRepository.count();

        String validDate = LocalDate.now()
                .plusDays(20).toString();

        String[][] invalidInputs = {
                {"taskName", ""},
                {"taskName", "   "},
                {"taskName", "あ".repeat(51)},
                {"description", "あ".repeat(501)},
                {"deadlineDate", ""},
                {"deadlineDate", "invalid-date"},
                {"priority", ""},
                {"priority", "X"}
        };

        for (String[] invalidInput : invalidInputs) {
            String field = invalidInput[0];
            String value = invalidInput[1];

            mockMvc.perform(
                            post("/admin/tasks/{id}/edit", taskId)
                                    .with(user("admin").roles("ADMIN"))
                                    .with(csrf())
                                    .param("taskName", field.equals("taskName") ? value : "更新後のタスク")
                                    .param("description", field.equals("description") ? value : "更新後の説明")
                                    .param("deadlineDate", field.equals("deadlineDate") ? value : validDate)
                                    .param("deadlineTime", "20:00")
                                    .param("priority", field.equals("priority") ? value : "L"))
                    .andExpect(status().isOk())
                    .andExpect(view().name("tasks/form"))
                    .andExpect(model().attributeHasFieldErrors("taskForm", field))
                    .andExpect(model().attribute("editMode", true))
                    .andExpect(model().attribute("taskId", taskId));

            entityManager.flush();
            entityManager.clear();

            // 登録件数の維持
            assertEquals(taskCountBefore, taskRepository.count());
            assertEquals(subTaskCountBefore, subTaskRepository.count());

            Task unchangedTask = taskService.getTask(taskId);

            // 編集前のデータが保持されていることを確認
            assertEquals(originalName, unchangedTask.getTaskName());
            assertEquals(originalDescription,
                    unchangedTask.getDescription());
            assertEquals(originalPriority, unchangedTask.getPriority());
            assertEquals(originalDeadline, unchangedTask.getDeadline());

            // 完了状態・進捗率・応援数の維持
            assertFalse(unchangedTask.isCompleted());
            assertNull(unchangedTask.getCompletedAt());
            assertEquals(1, unchangedTask.getCheerCount());
            assertEquals(0, unchangedTask.getProgressPercentage());
            assertEquals(0, unchangedTask.getProgressLevel());
            assertTrue(unchangedTask.canCheer());

            // 小タスクの維持
            assertEquals(1, unchangedTask.getTotalSubTaskCount());
            assertEquals(0L, unchangedTask.getCompletedSubTaskCount());

            var unchangedSubTask =
                    unchangedTask.getSubTasks().getFirst();

            assertEquals(subTaskId, unchangedSubTask.getId());
            assertEquals("テスト用の小タスク",
                    unchangedSubTask.getTaskName());
            assertFalse(unchangedSubTask.isCompleted());
        }
    }
    /** 小タスクの追加時の入力値検証 */
    @Test
    void addSubTaskValidationTest() throws Exception {
        Task task = createTestTask();
        Long taskId = task.getId();

        taskService.addSubTask(taskId, "既存の小タスク");
        taskService.cheerTask(taskId);

        entityManager.flush();
        entityManager.clear();

        Task savedTask = taskService.getTask(taskId);
        Long subTaskId = savedTask.getSubTasks().getFirst().getId();

        long taskCountBefore = taskRepository.count();
        long subTaskCountBefore = subTaskRepository.count();

        String[] invalidNames = {
                "",
                "   ",
                "　　",
                "あ".repeat(51),
                "あ".repeat(201)
        };

        for (String invalidName : invalidNames) {
            String requestBody = "{\"taskName\":\"" + invalidName + "\"}";

            mockMvc.perform(
                            post("/admin/tasks/{taskId}/subtasks", taskId)
                                    .with(user("admin").roles("ADMIN"))
                                    .with(csrf())
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(requestBody))
                    .andExpect(status().isBadRequest());

            entityManager.flush();
            entityManager.clear();

            // 不正な小タスクが追加されていないことを確認
            assertEquals(taskCountBefore, taskRepository.count());
            assertEquals(subTaskCountBefore, subTaskRepository.count());

            Task unchangedTask = taskService.getTask(taskId);

            // 親タスクの状態維持
            assertEquals("テストタスク", unchangedTask.getTaskName());
            assertFalse(unchangedTask.isCompleted());
            assertNull(unchangedTask.getCompletedAt());
            assertEquals(1, unchangedTask.getCheerCount());
            assertEquals(0, unchangedTask.getProgressPercentage());
            assertEquals(0, unchangedTask.getProgressLevel());
            assertTrue(unchangedTask.canCheer());

            // 既存の小タスクの維持
            assertEquals(1, unchangedTask.getTotalSubTaskCount());
            assertEquals(0L, unchangedTask.getCompletedSubTaskCount());

            var unchangedSubTask =
                    unchangedTask.getSubTasks().getFirst();

            assertEquals(subTaskId, unchangedSubTask.getId());
            assertEquals("既存の小タスク",
                    unchangedSubTask.getTaskName());
            assertFalse(unchangedSubTask.isCompleted());
        }
    }
    /** 小タスクの名称変更時の入力値検証 */
    @Test
    void updateSubTaskValidationTest() throws Exception {
        Task task = createTestTask();
        Long taskId = task.getId();

        taskService.addSubTask(taskId, "変更前の小タスク");
        taskService.addSubTask(taskId, "変更対象外の小タスク");
        taskService.cheerTask(taskId);

        entityManager.flush();
        entityManager.clear();

        Task savedTask = taskService.getTask(taskId);

        Long subTaskId = savedTask.getSubTasks().getFirst().getId();
        Long otherSubTaskId = savedTask.getSubTasks().get(1).getId();

        int originalSortOrder =
                savedTask.getSubTasks().getFirst().getSortOrder();

        // 変更対象の小タスクを完了状態にする
        taskService.updateSubTaskStatus(taskId, subTaskId, true);

        entityManager.flush();
        entityManager.clear();

        long taskCountBefore = taskRepository.count();
        long subTaskCountBefore = subTaskRepository.count();

        String[] invalidNames = {
                "",
                "   ",
                "　　",
                "あ".repeat(51),
                "あ".repeat(201)
        };

        for (String invalidName : invalidNames) {
            String requestBody =
                    "{\"taskName\":\"" + invalidName + "\"}";

            mockMvc.perform(
                            patch("/admin/tasks/{taskId}/subtasks/{subTaskId}",
                                    taskId, subTaskId)
                                    .with(user("admin").roles("ADMIN"))
                                    .with(csrf())
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(requestBody))
                    .andExpect(status().isBadRequest());

            entityManager.flush();
            entityManager.clear();

            // 登録件数の維持
            assertEquals(taskCountBefore, taskRepository.count());
            assertEquals(subTaskCountBefore, subTaskRepository.count());

            Task unchangedTask = taskService.getTask(taskId);

            // 親タスクの状態維持
            assertFalse(unchangedTask.isCompleted());
            assertNull(unchangedTask.getCompletedAt());
            assertEquals(1, unchangedTask.getCheerCount());
            assertEquals(2, unchangedTask.getTotalSubTaskCount());
            assertEquals(1L, unchangedTask.getCompletedSubTaskCount());
            assertEquals(50, unchangedTask.getProgressPercentage());
            assertEquals(2, unchangedTask.getProgressLevel());
            assertTrue(unchangedTask.canCheer());

            // 変更対象の小タスクの維持
            var unchangedSubTask =
                    unchangedTask.getSubTasks().getFirst();

            assertEquals(subTaskId, unchangedSubTask.getId());
            assertEquals("変更前の小タスク",
                    unchangedSubTask.getTaskName());
            assertEquals(originalSortOrder,
                    unchangedSubTask.getSortOrder());
            assertTrue(unchangedSubTask.isCompleted());

            // 変更対象外の小タスクの維持
            var otherSubTask =
                    unchangedTask.getSubTasks().get(1);

            assertEquals(otherSubTaskId, otherSubTask.getId());
            assertEquals("変更対象外の小タスク",
                    otherSubTask.getTaskName());
            assertFalse(otherSubTask.isCompleted());
        }
    }
    /** 完了状態変更時の入力値検証 */
    @Test
    void updateTaskStatusValidationTest() throws Exception {
        // 小タスクを持たない親タスク
        Task parentTask = createTestTask();
        Long parentTaskId = parentTask.getId();

        taskService.cheerTask(parentTaskId);
        taskService.updateTaskStatus(parentTaskId, true);

        // 小タスクを持つ親タスク
        Task task = createTestTask();
        Long taskId = task.getId();

        taskService.addSubTask(taskId, "テスト用の小タスク");
        taskService.cheerTask(taskId);

        entityManager.flush();
        entityManager.clear();

        Long subTaskId = taskService.getTask(taskId)
                .getSubTasks().getFirst().getId();

        LocalDateTime originalCompletedAt =
                taskService.getTask(parentTaskId).getCompletedAt();

        assertNotNull(originalCompletedAt);

        long taskCountBefore = taskRepository.count();
        long subTaskCountBefore = subTaskRepository.count();

        String[] invalidBodies = {
                "{}",
                "{\"completed\":null}"
        };

        for (String requestBody : invalidBodies) {

            // 親タスクの完了状態変更
            mockMvc.perform(
                            patch("/admin/tasks/{id}/status", parentTaskId)
                                    .with(user("admin").roles("ADMIN"))
                                    .with(csrf())
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(requestBody))
                    .andExpect(status().isBadRequest());

            entityManager.flush();
            entityManager.clear();

            // 親タスクの完了状態が維持されていることを確認
            Task unchangedParent =
                    taskService.getTask(parentTaskId);

            assertTrue(unchangedParent.isCompleted());
            assertEquals(originalCompletedAt,
                    unchangedParent.getCompletedAt());
            assertEquals(100,
                    unchangedParent.getProgressPercentage());
            assertEquals(5, unchangedParent.getProgressLevel());
            assertEquals(1, unchangedParent.getCheerCount());
            assertEquals(0, unchangedParent.getTotalSubTaskCount());
            assertFalse(unchangedParent.canCheer());

            // 小タスクの完了状態変更
            mockMvc.perform(
                            patch("/admin/tasks/{taskId}/subtasks/{subTaskId}/status", taskId, subTaskId)
                                    .with(user("admin").roles("ADMIN"))
                                    .with(csrf())
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(requestBody))
                    .andExpect(status().isBadRequest());

            entityManager.flush();
            entityManager.clear();

            // 親タスクと小タスクの状態維持
            Task unchangedTask = taskService.getTask(taskId);

            assertFalse(unchangedTask.isCompleted());
            assertNull(unchangedTask.getCompletedAt());
            assertEquals(1, unchangedTask.getCheerCount());
            assertEquals(1, unchangedTask.getTotalSubTaskCount());
            assertEquals(0L, unchangedTask.getCompletedSubTaskCount());
            assertEquals(0, unchangedTask.getProgressPercentage());
            assertEquals(0, unchangedTask.getProgressLevel());
            assertTrue(unchangedTask.canCheer());

            var unchangedSubTask =
                    unchangedTask.getSubTasks().getFirst();

            assertEquals(subTaskId, unchangedSubTask.getId());
            assertEquals("テスト用の小タスク",
                    unchangedSubTask.getTaskName());
            assertFalse(unchangedSubTask.isCompleted());

            // 登録件数の維持
            assertEquals(taskCountBefore, taskRepository.count());
            assertEquals(subTaskCountBefore, subTaskRepository.count());
        }
    }
    /** 不正なIDによる小タスク操作の拒否 */
    @Test
    void invalidSubTaskIdTest() throws Exception {
        // 親タスクA
        Task taskA = createTestTask();
        Long taskAId = taskA.getId();

        taskService.addSubTask(taskAId, "小タスクA");
        taskService.cheerTask(taskAId);

        // 親タスクB
        Task taskB = createTestTask();
        Long taskBId = taskB.getId();

        taskService.addSubTask(taskBId, "小タスクB");
        taskService.cheerTask(taskBId);

        entityManager.flush();
        entityManager.clear();

        Long subTaskAId = taskService.getTask(taskAId)
                .getSubTasks().getFirst().getId();

        Long subTaskBId = taskService.getTask(taskBId)
                .getSubTasks().getFirst().getId();

        Long nonExistentId = Long.MAX_VALUE;

        assertFalse(taskRepository.existsById(nonExistentId));
        assertFalse(subTaskRepository.existsById(nonExistentId));

        long taskCountBefore = taskRepository.count();
        long subTaskCountBefore = subTaskRepository.count();

        // 存在しない親タスクへの小タスク追加
        mockMvc.perform(
                        post("/admin/tasks/{taskId}/subtasks", nonExistentId)
                                .with(user("admin").roles("ADMIN"))
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"taskName\":\"不正な追加\"}"))
                .andExpect(status().isNotFound());

        // 存在しないIDと別の親タスクに所属するID
        Long[] invalidSubTaskIds = {
                nonExistentId,
                subTaskBId
        };

        for (Long invalidSubTaskId : invalidSubTaskIds) {

            // 小タスク名称変更
            mockMvc.perform(
                            patch("/admin/tasks/{taskId}/subtasks/{subTaskId}", taskAId, invalidSubTaskId)
                                    .with(user("admin").roles("ADMIN"))
                                    .with(csrf())
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"taskName\":\"不正な変更\"}"))
                    .andExpect(status().isNotFound());

            // 小タスク完了状態変更
            mockMvc.perform(
                            patch("/admin/tasks/{taskId}/subtasks/{subTaskId}/status", taskAId, invalidSubTaskId)
                                    .with(user("admin").roles("ADMIN"))
                                    .with(csrf())
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"completed\":true}"))
                    .andExpect(status().isNotFound());

            // 小タスク削除
            mockMvc.perform(
                            delete("/admin/tasks/{taskId}/subtasks/{subTaskId}", taskAId, invalidSubTaskId)
                                    .with(user("admin").roles("ADMIN"))
                                    .with(csrf()))
                    .andExpect(status().isNotFound());

            entityManager.flush();
            entityManager.clear();

            // 登録件数の維持
            assertEquals(taskCountBefore, taskRepository.count());
            assertEquals(subTaskCountBefore, subTaskRepository.count());

            assertTrue(subTaskRepository.existsById(subTaskAId));
            assertTrue(subTaskRepository.existsById(subTaskBId));

            Task unchangedTaskA = taskService.getTask(taskAId);
            Task unchangedTaskB = taskService.getTask(taskBId);

            // 親タスクA・Bの状態維持
            for (Task unchangedTask :
                    new Task[]{unchangedTaskA, unchangedTaskB}) {

                assertFalse(unchangedTask.isCompleted());
                assertNull(unchangedTask.getCompletedAt());
                assertEquals(1, unchangedTask.getCheerCount());
                assertEquals(1, unchangedTask.getTotalSubTaskCount());
                assertEquals(0L,
                        unchangedTask.getCompletedSubTaskCount());
                assertEquals(0,
                        unchangedTask.getProgressPercentage());
                assertEquals(0, unchangedTask.getProgressLevel());
                assertTrue(unchangedTask.canCheer());
            }

            // 小タスクAの維持
            var unchangedSubTaskA =
                    unchangedTaskA.getSubTasks().getFirst();

            assertEquals(subTaskAId, unchangedSubTaskA.getId());
            assertEquals("小タスクA", unchangedSubTaskA.getTaskName());
            assertFalse(unchangedSubTaskA.isCompleted());

            // 小タスクBの維持
            var unchangedSubTaskB =
                    unchangedTaskB.getSubTasks().getFirst();

            assertEquals(subTaskBId, unchangedSubTaskB.getId());
            assertEquals("小タスクB", unchangedSubTaskB.getTaskName());
            assertFalse(unchangedSubTaskB.isCompleted());
        }
    }
    /** 小タスクを持つ親タスクの直接完了操作の拒否 */
    @Test
    void completeTaskWithSubTasksTest() throws Exception {
        Task task = createTestTask();
        Long taskId = task.getId();

        taskService.addSubTask(taskId, "完了済みの小タスク");
        taskService.addSubTask(taskId, "未完了の小タスク");
        taskService.cheerTask(taskId);

        entityManager.flush();
        entityManager.clear();

        Task savedTask = taskService.getTask(taskId);

        Long firstSubTaskId =
                savedTask.getSubTasks().getFirst().getId();

        Long secondSubTaskId =
                savedTask.getSubTasks().get(1).getId();

        taskService.updateSubTaskStatus(
                taskId, firstSubTaskId, true);

        entityManager.flush();
        entityManager.clear();

        long taskCountBefore = taskRepository.count();
        long subTaskCountBefore = subTaskRepository.count();

        // 操作前の状態を確認
        Task beforeTask = taskService.getTask(taskId);

        assertFalse(beforeTask.isCompleted());
        assertEquals(50, beforeTask.getProgressPercentage());
        assertEquals(1, beforeTask.getCheerCount());

        // 親タスクを直接完了させようとする
        mockMvc.perform(
                        patch("/admin/tasks/{id}/status", taskId)
                                .with(user("admin").roles("ADMIN"))
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"completed\":true}"))
                .andExpect(status().isConflict());

        entityManager.flush();
        entityManager.clear();

        // 登録件数の維持
        assertEquals(taskCountBefore, taskRepository.count());
        assertEquals(subTaskCountBefore, subTaskRepository.count());

        Task unchangedTask = taskService.getTask(taskId);

        // 親タスクの状態維持
        assertEquals("テストタスク", unchangedTask.getTaskName());
        assertFalse(unchangedTask.isCompleted());
        assertNull(unchangedTask.getCompletedAt());
        assertEquals(2, unchangedTask.getTotalSubTaskCount());
        assertEquals(1L, unchangedTask.getCompletedSubTaskCount());
        assertEquals(50, unchangedTask.getProgressPercentage());
        assertEquals(2, unchangedTask.getProgressLevel());
        assertEquals(1, unchangedTask.getCheerCount());
        assertTrue(unchangedTask.canCheer());

        // 完了済みの小タスクの維持
        var firstSubTask =
                unchangedTask.getSubTasks().getFirst();

        assertEquals(firstSubTaskId, firstSubTask.getId());
        assertEquals("完了済みの小タスク",
                firstSubTask.getTaskName());
        assertTrue(firstSubTask.isCompleted());

        // 未完了の小タスクの維持
        var secondSubTask =
                unchangedTask.getSubTasks().get(1);

        assertEquals(secondSubTaskId, secondSubTask.getId());
        assertEquals("未完了の小タスク",
                secondSubTask.getTaskName());
        assertFalse(secondSubTask.isCompleted());
    }
}
