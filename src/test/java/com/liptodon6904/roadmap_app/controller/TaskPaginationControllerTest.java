package com.liptodon6904.roadmap_app.controller;

import com.liptodon6904.roadmap_app.entity.Task;
import com.liptodon6904.roadmap_app.entity.User;
import com.liptodon6904.roadmap_app.entity.Role;
import com.liptodon6904.roadmap_app.entity.Priority;
import com.liptodon6904.roadmap_app.repository.UserRepository;
import com.liptodon6904.roadmap_app.service.TaskService;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Page;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class TaskPaginationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TaskService taskService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    // テスト用ユーザーの作成
    private User createTestUser() {
        User user = new User(
                "test_" + UUID.randomUUID(),
                null,
                "dummy-password-hash",
                Role.ADMIN
        );

        return userRepository.save(user);
    }

    // ページネーション用テストデータの作成
    private void createPaginationTasks() {
        Long userId = createTestUser().getId();
        LocalDateTime now = LocalDateTime.now();

        for (int i = 1; i <= 6; i++) {

            // 進行中
            taskService.createTask(
                    userId,
                    "進行中-" + i,
                    Priority.H,
                    now.plusDays(i),
                    "ページネーションテスト"
            );

            // 期限切れ
            taskService.createTask(
                    userId,
                    "期限切れ-" + i,
                    Priority.M,
                    now.minusDays(i),
                    "ページネーションテスト"
            );

            // 完了済み
            Task completedTask = taskService.createTask(
                    userId,
                    "完了済み-" + i,
                    Priority.L,
                    now.plusDays(i),
                    "ページネーションテスト"
            );

            taskService.updateTaskStatus(
                    completedTask.getId(), true
            );
        }

        entityManager.flush();
        entityManager.clear();
    }

    // ページ情報の共通検証
    private void assertPage(
            MvcResult result,
            String attributeName,
            int expectedIndex,
            long expectedTotalElements,
            int expectedNumberOfElements
    ) {
        assertNotNull(result.getModelAndView());

        Object attribute = result.getModelAndView()
                .getModel()
                .get(attributeName);

        Page<?> page = assertInstanceOf(
                Page.class, attribute
        );

        assertEquals(expectedIndex, page.getNumber());
        assertEquals(5, page.getSize());
        assertEquals(
                expectedTotalElements,
                page.getTotalElements()
        );
        assertEquals(
                expectedNumberOfElements,
                page.getNumberOfElements()
        );
    }

    // 1. ページ番号未指定
    @Test
    void defaultPageTest() throws Exception {
        createPaginationTasks();

        MvcResult result = mockMvc.perform(get("/tasks"))
                .andExpect(status().isOk())
                .andExpect(view().name("tasks/list"))
                .andReturn();

        assertPage(result, "activeTaskPage", 0, 6L, 5);
        assertPage(result, "expiredTaskPage", 0, 6L, 5);
        assertPage(result, "completedTaskPage", 0, 6L, 5);
    }

    // 2. 0・負数のページ番号
    @Test
    void negativePageTest() throws Exception {
        createPaginationTasks();

        MvcResult result = mockMvc.perform(
                        get("/tasks")
                                .param("activePage", "0")
                                .param("expiredPage", "-1")
                                .param("completedPage", "-10")
                )
                .andExpect(status().isOk())
                .andReturn();

        assertPage(result, "activeTaskPage", 0, 6L, 5);
        assertPage(result, "expiredTaskPage", 0, 6L, 5);
        assertPage(result, "completedTaskPage", 0, 6L, 5);
    }

    // 3. 総ページ数を超える指定
    @Test
    void outOfRangePageTest() throws Exception {
        createPaginationTasks();

        MvcResult result = mockMvc.perform(
                        get("/tasks")
                                .param("activePage", "100")
                                .param("expiredPage", "100")
                                .param("completedPage", "100")
                )
                .andExpect(status().isOk())
                .andReturn();

        assertPage(result, "activeTaskPage", 1, 6L, 1);
        assertPage(result, "expiredTaskPage", 1, 6L, 1);
        assertPage(result, "completedTaskPage", 1, 6L, 1);
    }

    // 4. 非常に大きなページ番号
    @Test
    void maximumPageNumberTest() throws Exception {
        createPaginationTasks();

        String maxPage = String.valueOf(Integer.MAX_VALUE);

        MvcResult result = mockMvc.perform(
                        get("/tasks")
                                .param("activePage", maxPage)
                                .param("expiredPage", maxPage)
                                .param("completedPage", maxPage)
                )
                .andExpect(status().isOk())
                .andReturn();

        assertPage(result, "activeTaskPage", 1, 6L, 1);
        assertPage(result, "expiredTaskPage", 1, 6L, 1);
        assertPage(result, "completedTaskPage", 1, 6L, 1);
    }

    // 5. 数字以外のページ番号
    @Test
    void invalidPageNumberTest() throws Exception {
        mockMvc.perform(
                        get("/tasks")
                                .param("activePage", "abc")
                )
                .andExpect(status().isBadRequest());
    }

    // 6. 各区分のページ番号の独立性・展開指定
    @Test
    void independentPageTest() throws Exception {
        createPaginationTasks();

        MvcResult result = mockMvc.perform(
                        get("/tasks")
                                .param("activePage", "2")
                                .param("expiredPage", "1")
                                .param("completedPage", "2")
                                .param("openGroup", "completed")
                )
                .andExpect(status().isOk())
                .andExpect(
                        model().attribute("openGroup", "completed")
                )
                .andReturn();

        assertPage(result, "activeTaskPage", 1, 6L, 1);
        assertPage(result, "expiredTaskPage", 0, 6L, 5);
        assertPage(result, "completedTaskPage", 1, 6L, 1);
    }

    // 7. タスク0件の場合
    @Test
    void emptyPageTest() throws Exception {
        MvcResult result = mockMvc.perform(
                        get("/tasks")
                                .param("activePage", "10")
                                .param("expiredPage", "10")
                                .param("completedPage", "10")
                )
                .andExpect(status().isOk())
                .andReturn();

        assertPage(result, "activeTaskPage", 0, 0L, 0);
        assertPage(result, "expiredTaskPage", 0, 0L, 0);
        assertPage(result, "completedTaskPage", 0, 0L, 0);
    }
}