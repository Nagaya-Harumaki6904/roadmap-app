package com.liptodon6904.roadmap_app.controller;

import com.liptodon6904.roadmap_app.entity.Priority;
import com.liptodon6904.roadmap_app.entity.Role;
import com.liptodon6904.roadmap_app.entity.Task;
import com.liptodon6904.roadmap_app.entity.User;
import com.liptodon6904.roadmap_app.repository.SubTaskRepository;
import com.liptodon6904.roadmap_app.repository.UserRepository;
import com.liptodon6904.roadmap_app.service.TaskService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminSubTaskControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TaskService taskService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SubTaskRepository subTaskRepository;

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
    /** 管理者による小タスクの追加 */
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void addSubTaskTest() throws Exception {
        User admin = createTestUser();

        try {
            Task task = taskService.createTask(
                    admin.getId(),
                    "テストタスク",
                    Priority.H,
                    LocalDateTime.now().plusDays(10),
                    "テスト用の説明"
            );

            Long taskId = task.getId();

            try {
                taskService.cheerTask(taskId);
                taskService.updateTaskStatus(taskId, true);

                var completedTask =
                        taskService.getTaskDetailDto(taskId);

                assertTrue(completedTask.completed());
                assertEquals(0, completedTask.totalSubTaskCount());

                long countBefore = subTaskRepository.count();

                mockMvc.perform(
                                post("/admin/tasks/{taskId}/subtasks", taskId)
                                        .with(user(admin.getUsername())
                                                .roles("ADMIN"))
                                        .with(csrf())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("""
                                            {"taskName": "追加した小タスク"}
                                            """))
                        .andExpect(status().isCreated())
                        .andExpect(content().contentTypeCompatibleWith(
                                MediaType.APPLICATION_JSON))
                        .andExpect(jsonPath("$.id").value(taskId))
                        .andExpect(jsonPath("$.completed").value(false))
                        .andExpect(jsonPath("$.totalSubTaskCount").value(1))
                        .andExpect(jsonPath("$.completedSubTaskCount").value(0))
                        .andExpect(jsonPath("$.progressPercentage").value(0))
                        .andExpect(jsonPath("$.progressLevel").value(0))
                        .andExpect(jsonPath("$.canCheer").value(true))
                        .andExpect(jsonPath("$.cheerCount").value(1))
                        .andExpect(jsonPath("$.subTasks.length()").value(1))
                        .andExpect(jsonPath("$.subTasks[0].id").isNumber())
                        .andExpect(jsonPath("$.subTasks[0].taskName")
                                .value("追加した小タスク"))
                        .andExpect(jsonPath("$.subTasks[0].completed")
                                .value(false));

                // コミット後のDB登録内容を確認
                var updatedTask =
                        taskService.getTaskDetailDto(taskId);

                assertEquals(countBefore + 1, subTaskRepository.count());
                assertEquals(1, updatedTask.totalSubTaskCount());
                assertEquals(0L, updatedTask.completedSubTaskCount());

                assertNotNull(updatedTask.subTasks().getFirst().id());
                assertEquals(
                        "追加した小タスク",
                        updatedTask.subTasks().getFirst().taskName()
                );
                assertFalse(updatedTask.subTasks().getFirst().completed());

                assertFalse(updatedTask.completed());
                assertEquals(0, updatedTask.progressPercentage());
                assertEquals(0, updatedTask.progressLevel());
                assertEquals(1, updatedTask.cheerCount());
                assertTrue(updatedTask.canCheer());

            } finally {
                taskService.deleteTask(taskId);
            }
        } finally {
            userRepository.deleteById(admin.getId());
        }
    }
    /** 管理者による小タスクの名称変更 */
    @Test
    void updateSubTaskTest() throws Exception {
        Task task = createTestTask();
        Long taskId = task.getId();

        taskService.addSubTask(taskId, "更新前の小タスク");
        taskService.addSubTask(taskId, "変更対象外の小タスク");
        taskService.cheerTask(taskId);

        entityManager.flush();
        entityManager.clear();

        Task savedTask = taskService.getTask(taskId);

        Long subTaskId =
                savedTask.getSubTasks().getFirst().getId();

        Long otherSubTaskId =
                savedTask.getSubTasks().getLast().getId();

        int sortOrder =
                savedTask.getSubTasks().getFirst().getSortOrder();

        // 更新対象の小タスクを完了させる
        taskService.updateSubTaskStatus(taskId, subTaskId, true);

        entityManager.flush();
        entityManager.clear();

        long countBefore = subTaskRepository.count();

        // 小タスク名称変更リクエスト
        mockMvc.perform(
                        patch(
                                "/admin/tasks/{taskId}/subtasks/{subTaskId}",
                                taskId,
                                subTaskId
                        )
                                .with(user("admin").roles("ADMIN"))
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                    {"taskName": "更新後の小タスク"}
                                    """))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(taskId))
                .andExpect(jsonPath("$.completed").value(false))
                .andExpect(jsonPath("$.totalSubTaskCount").value(2))
                .andExpect(jsonPath("$.completedSubTaskCount").value(1))
                .andExpect(jsonPath("$.progressPercentage").value(50))
                .andExpect(jsonPath("$.progressLevel").value(2))
                .andExpect(jsonPath("$.cheerCount").value(1))
                .andExpect(jsonPath("$.canCheer").value(true))
                .andExpect(jsonPath("$.subTasks[0].id").value(subTaskId))
                .andExpect(jsonPath("$.subTasks[0].taskName")
                        .value("更新後の小タスク"))
                .andExpect(jsonPath("$.subTasks[0].completed").value(true))
                .andExpect(jsonPath("$.subTasks[0].sortOrder").value(sortOrder))
                .andExpect(jsonPath("$.subTasks[1].id").value(otherSubTaskId))
                .andExpect(jsonPath("$.subTasks[1].taskName")
                        .value("変更対象外の小タスク"))
                .andExpect(jsonPath("$.subTasks[1].completed").value(false));

        entityManager.flush();
        entityManager.clear();

        // DBへの反映を確認
        Task updatedTask = taskService.getTask(taskId);

        assertEquals(countBefore, subTaskRepository.count());
        assertEquals(2, updatedTask.getTotalSubTaskCount());
        assertEquals(1L, updatedTask.getCompletedSubTaskCount());

        var updatedSubTask = updatedTask.getSubTasks().getFirst();
        var otherSubTask = updatedTask.getSubTasks().getLast();

        assertEquals(subTaskId, updatedSubTask.getId());
        assertEquals("更新後の小タスク", updatedSubTask.getTaskName());
        assertEquals(sortOrder, updatedSubTask.getSortOrder());
        assertTrue(updatedSubTask.isCompleted());

        // 変更対象外の小タスクを確認
        assertEquals(otherSubTaskId, otherSubTask.getId());
        assertEquals("変更対象外の小タスク", otherSubTask.getTaskName());
        assertFalse(otherSubTask.isCompleted());

        // 親タスクの状態が維持されていることを確認
        assertFalse(updatedTask.isCompleted());
        assertNull(updatedTask.getCompletedAt());
        assertEquals(50, updatedTask.getProgressPercentage());
        assertEquals(2, updatedTask.getProgressLevel());
        assertEquals(1, updatedTask.getCheerCount());
        assertTrue(updatedTask.canCheer());
    }
    /** 管理者による小タスクの完了状態変更 */
    @Test
    void updateSubTaskStatusTest() throws Exception {
        Task task = createTestTask();
        Long taskId = task.getId();

        taskService.addSubTask(taskId, "小タスク1");
        taskService.addSubTask(taskId, "小タスク2");
        taskService.cheerTask(taskId);

        entityManager.flush();
        entityManager.clear();

        Task savedTask = taskService.getTask(taskId);

        Long firstSubTaskId =
                savedTask.getSubTasks().getFirst().getId();

        Long secondSubTaskId =
                savedTask.getSubTasks().getLast().getId();

        // 1件目の小タスクを完了させる
        taskService.updateSubTaskStatus(
                taskId, firstSubTaskId, true
        );

        entityManager.flush();
        entityManager.clear();

        // 2件目の小タスクを完了させる
        mockMvc.perform(
                        patch(
                                "/admin/tasks/{taskId}/subtasks/{subTaskId}/status",
                                taskId,
                                secondSubTaskId
                        )
                                .with(user("admin").roles("ADMIN"))
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                    {"completed": true}
                                    """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(taskId))
                .andExpect(jsonPath("$.completed").value(true))
                .andExpect(jsonPath("$.totalSubTaskCount").value(2))
                .andExpect(jsonPath("$.completedSubTaskCount").value(2))
                .andExpect(jsonPath("$.progressPercentage").value(100))
                .andExpect(jsonPath("$.progressLevel").value(5))
                .andExpect(jsonPath("$.canCheer").value(false))
                .andExpect(jsonPath("$.cheerCount").value(1))
                .andExpect(jsonPath("$.subTasks[0].completed").value(true))
                .andExpect(jsonPath("$.subTasks[1].completed").value(true));

        entityManager.flush();
        entityManager.clear();

        // 親タスクの完了状態をDBから確認
        Task completedTask = taskService.getTask(taskId);

        assertTrue(completedTask.isCompleted());
        assertNotNull(completedTask.getCompletedAt());
        assertEquals(2, completedTask.getTotalSubTaskCount());
        assertEquals(2L, completedTask.getCompletedSubTaskCount());
        assertEquals(100, completedTask.getProgressPercentage());
        assertEquals(5, completedTask.getProgressLevel());
        assertEquals(1, completedTask.getCheerCount());
        assertFalse(completedTask.canCheer());

        assertTrue(completedTask.getSubTasks().getFirst().isCompleted());
        assertTrue(completedTask.getSubTasks().getLast().isCompleted());

        // 2件目の小タスクを未完了に戻す
        mockMvc.perform(
                        patch(
                                "/admin/tasks/{taskId}/subtasks/{subTaskId}/status",
                                taskId,
                                secondSubTaskId
                        )
                                .with(user("admin").roles("ADMIN"))
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                    {"completed": false}
                                    """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(taskId))
                .andExpect(jsonPath("$.completed").value(false))
                .andExpect(jsonPath("$.totalSubTaskCount").value(2))
                .andExpect(jsonPath("$.completedSubTaskCount").value(1))
                .andExpect(jsonPath("$.progressPercentage").value(50))
                .andExpect(jsonPath("$.progressLevel").value(2))
                .andExpect(jsonPath("$.canCheer").value(true))
                .andExpect(jsonPath("$.cheerCount").value(1))
                .andExpect(jsonPath("$.subTasks[0].completed").value(true))
                .andExpect(jsonPath("$.subTasks[1].completed").value(false));

        entityManager.flush();
        entityManager.clear();

        // 親タスクの未完了状態をDBから確認
        Task reopenedTask = taskService.getTask(taskId);

        assertFalse(reopenedTask.isCompleted());
        assertNull(reopenedTask.getCompletedAt());
        assertEquals(2, reopenedTask.getTotalSubTaskCount());
        assertEquals(1L, reopenedTask.getCompletedSubTaskCount());
        assertEquals(50, reopenedTask.getProgressPercentage());
        assertEquals(2, reopenedTask.getProgressLevel());
        assertEquals(1, reopenedTask.getCheerCount());
        assertTrue(reopenedTask.canCheer());

        assertTrue(reopenedTask.getSubTasks().getFirst().isCompleted());
        assertFalse(reopenedTask.getSubTasks().getLast().isCompleted());

        assertEquals(
                firstSubTaskId,
                reopenedTask.getSubTasks().getFirst().getId()
        );
        assertEquals(
                secondSubTaskId,
                reopenedTask.getSubTasks().getLast().getId()
        );
    }
    /** 管理者による小タスクの削除 */
    @Test
    void deleteSubTaskTest() throws Exception {
        Task task = createTestTask();
        Long taskId = task.getId();

        taskService.addSubTask(taskId, "完了する小タスク");
        taskService.addSubTask(taskId, "削除する小タスク");
        taskService.cheerTask(taskId);

        entityManager.flush();
        entityManager.clear();

        Task savedTask = taskService.getTask(taskId);

        Long firstSubTaskId =
                savedTask.getSubTasks().getFirst().getId();

        Long secondSubTaskId =
                savedTask.getSubTasks().getLast().getId();

        // 1件目の小タスクを完了させる
        taskService.updateSubTaskStatus(
                taskId, firstSubTaskId, true
        );

        entityManager.flush();
        entityManager.clear();

        long countBefore = subTaskRepository.count();

        // 未完了の小タスクを削除する
        mockMvc.perform(
                        delete(
                                "/admin/tasks/{taskId}/subtasks/{subTaskId}",
                                taskId,
                                secondSubTaskId
                        )
                                .with(user("admin").roles("ADMIN"))
                                .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(taskId))
                .andExpect(jsonPath("$.completed").value(true))
                .andExpect(jsonPath("$.totalSubTaskCount").value(1))
                .andExpect(jsonPath("$.completedSubTaskCount").value(1))
                .andExpect(jsonPath("$.progressPercentage").value(100))
                .andExpect(jsonPath("$.progressLevel").value(5))
                .andExpect(jsonPath("$.canCheer").value(false))
                .andExpect(jsonPath("$.cheerCount").value(1))
                .andExpect(jsonPath("$.subTasks.length()").value(1))
                .andExpect(jsonPath("$.subTasks[0].id").value(firstSubTaskId))
                .andExpect(jsonPath("$.subTasks[0].completed").value(true));

        entityManager.flush();
        entityManager.clear();

        // 削除結果と親タスクの完了状態を確認
        Task completedTask = taskService.getTask(taskId);

        assertFalse(subTaskRepository.existsById(secondSubTaskId));
        assertTrue(subTaskRepository.existsById(firstSubTaskId));
        assertEquals(countBefore - 1, subTaskRepository.count());

        assertTrue(completedTask.isCompleted());
        assertNotNull(completedTask.getCompletedAt());
        assertEquals(1, completedTask.getTotalSubTaskCount());
        assertEquals(1L, completedTask.getCompletedSubTaskCount());
        assertEquals(100, completedTask.getProgressPercentage());
        assertEquals(5, completedTask.getProgressLevel());
        assertEquals(1, completedTask.getCheerCount());
        assertFalse(completedTask.canCheer());

        // 最後の小タスクを削除する
        mockMvc.perform(
                        delete(
                                "/admin/tasks/{taskId}/subtasks/{subTaskId}",
                                taskId,
                                firstSubTaskId
                        )
                                .with(user("admin").roles("ADMIN"))
                                .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(taskId))
                .andExpect(jsonPath("$.completed").value(false))
                .andExpect(jsonPath("$.totalSubTaskCount").value(0))
                .andExpect(jsonPath("$.completedSubTaskCount").value(0))
                .andExpect(jsonPath("$.progressPercentage").value(0))
                .andExpect(jsonPath("$.progressLevel").value(0))
                .andExpect(jsonPath("$.canCheer").value(true))
                .andExpect(jsonPath("$.cheerCount").value(1))
                .andExpect(jsonPath("$.subTasks.length()").value(0));

        entityManager.flush();
        entityManager.clear();

        // 全小タスクの削除と親タスクの未完了状態を確認
        Task reopenedTask = taskService.getTask(taskId);

        assertFalse(subTaskRepository.existsById(firstSubTaskId));
        assertFalse(subTaskRepository.existsById(secondSubTaskId));
        assertEquals(countBefore - 2, subTaskRepository.count());

        assertEquals(taskId, reopenedTask.getId());
        assertTrue(reopenedTask.getSubTasks().isEmpty());
        assertFalse(reopenedTask.isCompleted());
        assertNull(reopenedTask.getCompletedAt());
        assertEquals(0, reopenedTask.getTotalSubTaskCount());
        assertEquals(0L, reopenedTask.getCompletedSubTaskCount());
        assertEquals(0, reopenedTask.getProgressPercentage());
        assertEquals(0, reopenedTask.getProgressLevel());
        assertEquals(1, reopenedTask.getCheerCount());
        assertTrue(reopenedTask.canCheer());
    }
}