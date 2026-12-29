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
}