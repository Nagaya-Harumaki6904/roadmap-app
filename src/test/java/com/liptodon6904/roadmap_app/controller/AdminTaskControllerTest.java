package com.liptodon6904.roadmap_app.controller;

import com.liptodon6904.roadmap_app.entity.Task;
import com.liptodon6904.roadmap_app.entity.User;
import com.liptodon6904.roadmap_app.entity.Priority;
import com.liptodon6904.roadmap_app.entity.Role;
import com.liptodon6904.roadmap_app.repository.TaskRepository;
import com.liptodon6904.roadmap_app.repository.UserRepository;
import com.liptodon6904.roadmap_app.dto.TaskForm;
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
import java.time.LocalTime;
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
public class AdminTaskControllerTest {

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
        return userRepository.save(new User(
                "test_" + UUID.randomUUID(),
                null,
                "dummy-passwowd-hash",
                Role.ADMIN
        ));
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

    /** 管理者による新規登録画面の取得 */
    @Test
    void getCreateTaskFormTest() throws Exception {
        mockMvc.perform(get("/admin/tasks/new")
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("tasks/form"))
                .andExpect(model().attributeExists("taskForm"))
                .andExpect(model().attribute("editMode", false));
    }
    /** 管理者による親タスクの新規登録 */
    @Test
    void createTaskTest() throws Exception {
        User admin = createTestUser();

        Long userId = admin.getId();
        String username = admin.getUsername();
        LocalDate deadlineDate = LocalDate.now().plusDays(10);
        LocalTime deadlineTime = LocalTime.of(18, 0);

        entityManager.flush();
        entityManager.clear();
        long countBefore = taskRepository.count();

        // 新規登録リクエスト
        var result = mockMvc.perform(post("/admin/tasks")
                        .with(user(username).roles("ADMIN"))
                        .with(csrf())
                        .param("taskName", "新規登録テスト")
                        .param("priority", "H")
                        .param("deadlineDate", deadlineDate.toString())
                        .param("deadlineTime", deadlineTime.toString())
                        .param("description", "新規登録の確認用"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrlPattern("/tasks/*"))
                .andReturn();
        // リダイレクト先からタスクIDを取得
        String redirectUrl = result.getResponse().getRedirectedUrl();

        assertNotNull(redirectUrl);
        Long taskId = Long.valueOf(
                redirectUrl.substring(redirectUrl.lastIndexOf("/") + 1)
        );

        entityManager.flush();
        entityManager.clear();
        // DBへの登録結果を確認
        assertEquals(countBefore + 1, taskRepository.count());
        Task savedTask = taskService.getTask(taskId);

        assertEquals("新規登録テスト", savedTask.getTaskName());
        assertEquals(Priority.H, savedTask.getPriority());
        assertEquals(
                LocalDateTime.of(deadlineDate, deadlineTime),
                savedTask.getDeadline()
        );
        assertEquals("新規登録の確認用", savedTask.getDescription());
        assertEquals(userId, savedTask.getUser().getId());

        assertFalse(savedTask.isCompleted());
        assertNull(savedTask.getCompletedAt());
        assertEquals(0, savedTask.getCheerCount());
        assertEquals(0, savedTask.getTotalSubTaskCount());
        assertEquals(0, savedTask.getProgressPercentage());
        assertTrue(savedTask.canCheer());
    }
    /** 管理者による編集画面の取得 */
    @Test
    void getEditTaskFormTest() throws Exception {
        Task task = createTestTask();
        Long taskId = task.getId();

        entityManager.flush();
        entityManager.clear();

        Task savedTask = taskService.getTask(taskId);

        // 編集画面へのアクセス
        var result = mockMvc.perform(
                        get("/admin/tasks/{id}/edit", taskId)
                                .with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("tasks/form"))
                .andExpect(model().attributeExists("taskForm"))
                .andExpect(model().attribute("taskId", taskId))
                .andExpect(model().attribute("editMode", true))
                .andReturn();

        // Modelから編集フォームを取得
        var modelAndView = result.getModelAndView();

        assertNotNull(modelAndView);

        TaskForm taskForm = assertInstanceOf(
                TaskForm.class,
                modelAndView.getModel().get("taskForm")
        );

        // 編集フォームの初期値を確認
        assertEquals(savedTask.getTaskName(), taskForm.getTaskName());
        assertEquals(savedTask.getPriority(), taskForm.getPriority());
        assertEquals(savedTask.getDescription(), taskForm.getDescription());

        assertEquals(
                savedTask.getDeadline().toLocalDate(),
                taskForm.getDeadlineDate()
        );

        assertEquals(
                savedTask.getDeadline().toLocalTime(),
                taskForm.getDeadlineTime()
        );
    }
    /** 管理者による親タスクの編集 */
    @Test
    void updateTaskTest() throws Exception {
        Task task = createTestTask();
        Long taskId = task.getId();
        Long userId = task.getUser().getId();

        // 更新前に応援を1回行う
        taskService.cheerTask(taskId);

        entityManager.flush();
        entityManager.clear();

        long countBefore = taskRepository.count();

        LocalDate deadlineDate = LocalDate.now().plusDays(20);
        LocalTime deadlineTime = LocalTime.of(20, 30);

        // 編集リクエスト
        mockMvc.perform(post("/admin/tasks/{id}/edit", taskId)
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf())
                        .param("taskName", "更新後のタスク")
                        .param("priority", "L")
                        .param("deadlineDate", deadlineDate.toString())
                        .param("deadlineTime", deadlineTime.toString())
                        .param("description", "更新後の説明"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/tasks/" + taskId));

        entityManager.flush();
        entityManager.clear();

        // DBへの更新結果を確認
        Task updatedTask = taskService.getTask(taskId);

        assertEquals(countBefore, taskRepository.count());
        assertEquals(taskId, updatedTask.getId());
        assertEquals(userId, updatedTask.getUser().getId());

        assertEquals("更新後のタスク", updatedTask.getTaskName());
        assertEquals(Priority.L, updatedTask.getPriority());
        assertEquals("更新後の説明", updatedTask.getDescription());

        assertEquals(
                LocalDateTime.of(deadlineDate, deadlineTime),
                updatedTask.getDeadline()
        );

        // 編集対象外の情報が維持されていることを確認
        assertEquals(1, updatedTask.getCheerCount());
        assertFalse(updatedTask.isCompleted());
        assertNull(updatedTask.getCompletedAt());
        assertEquals(0, updatedTask.getProgressPercentage());
        assertTrue(updatedTask.canCheer());
    }
    /** 管理者による親タスクの削除 */
    @Test
    void deleteTaskTest() throws Exception {
        Task task = createTestTask();
        Task otherTask = createTestTask();

        Long taskId = task.getId();
        Long otherTaskId = otherTask.getId();

        // 削除対象の小タスクを追加
        taskService.addSubTask(taskId, "削除対象の小タスク1");
        taskService.addSubTask(taskId, "削除対象の小タスク2");

        // 削除対象外の小タスクを追加
        taskService.addSubTask(otherTaskId, "削除対象外の小タスク");

        entityManager.flush();
        entityManager.clear();

        Task savedTask = taskService.getTask(taskId);
        Task savedOtherTask = taskService.getTask(otherTaskId);

        Long subTaskId1 = savedTask.getSubTasks().getFirst().getId();
        Long subTaskId2 = savedTask.getSubTasks().getLast().getId();
        Long otherSubTaskId = savedOtherTask.getSubTasks().getFirst().getId();

        long taskCountBefore = taskRepository.count();
        long subTaskCountBefore = subTaskRepository.count();

        // 削除リクエスト
        mockMvc.perform(post("/admin/tasks/{id}/delete", taskId)
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/tasks"));

        entityManager.flush();
        entityManager.clear();

        // 削除対象の確認
        assertFalse(taskRepository.existsById(taskId));
        assertFalse(subTaskRepository.existsById(subTaskId1));
        assertFalse(subTaskRepository.existsById(subTaskId2));

        // 削除後の登録件数を確認
        assertEquals(taskCountBefore - 1, taskRepository.count());
        assertEquals(subTaskCountBefore - 2, subTaskRepository.count());

        // 削除対象外のデータが維持されていることを確認
        assertTrue(taskRepository.existsById(otherTaskId));
        assertTrue(subTaskRepository.existsById(otherSubTaskId));

        Task remainingTask = taskService.getTask(otherTaskId);

        assertEquals(1, remainingTask.getTotalSubTaskCount());
        assertEquals(
                "削除対象外の小タスク",
                remainingTask.getSubTasks().getFirst().getTaskName()
        );
    }
    /** 管理者による親タスクの完了状態変更 */
    @Test
    void updateTaskStatusTest() throws Exception {
        Task task = createTestTask();
        Long taskId = task.getId();

        // 応援数を1にする
        taskService.cheerTask(taskId);

        entityManager.flush();
        entityManager.clear();

        // 完了リクエスト
        mockMvc.perform(patch("/admin/tasks/{id}/status", taskId)
                    .with(user("admin").roles("ADMIN"))
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {"completed": true}
                            """))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(taskId))
                .andExpect(jsonPath("$.completed").value(true))
                .andExpect(jsonPath("$.progressPercentage").value(100))
                .andExpect(jsonPath("$.progressLevel").value(5))
                .andExpect(jsonPath("$.canCheer").value(false))
                .andExpect(jsonPath("$.cheerCount").value(1));

        entityManager.flush();
        entityManager.clear();

        // 完了後のDB確認
        Task completedTask = taskService.getTask(taskId);

        assertTrue(completedTask.isCompleted());
        assertNotNull(completedTask.getCompletedAt());
        assertEquals(100, completedTask.getProgressPercentage());
        assertEquals(5, completedTask.getProgressLevel());
        assertEquals(1, completedTask.getCheerCount());
        assertEquals(0, completedTask.getTotalSubTaskCount());
        assertFalse(completedTask.canCheer());

        // 未完了に戻すリクエスト
        mockMvc.perform(patch("/admin/tasks/{id}/status", taskId)
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"completed": false}
                            """))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(taskId))
                .andExpect(jsonPath("$.completed").value(false))
                .andExpect(jsonPath("$.progressPercentage").value(0))
                .andExpect(jsonPath("$.progressLevel").value(0))
                .andExpect(jsonPath("$.canCheer").value(true))
                .andExpect(jsonPath("$.cheerCount").value(1));

        entityManager.flush();
        entityManager.clear();

        // 未完了に戻した後のDB確認
        Task reopenedTask = taskService.getTask(taskId);

        assertFalse(reopenedTask.isCompleted());
        assertNull(reopenedTask.getCompletedAt());
        assertEquals(0, reopenedTask.getProgressPercentage());
        assertEquals(0, reopenedTask.getProgressLevel());
        assertEquals(1, reopenedTask.getCheerCount());
        assertEquals(0, reopenedTask.getTotalSubTaskCount());
        assertTrue(reopenedTask.canCheer());
    }
}
