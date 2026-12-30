package com.liptodon6904.roadmap_app.service;

import com.liptodon6904.roadmap_app.entity.Priority;
import com.liptodon6904.roadmap_app.entity.Role;
import com.liptodon6904.roadmap_app.entity.Task;
import com.liptodon6904.roadmap_app.entity.User;
import com.liptodon6904.roadmap_app.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class TaskConcurrencyTest {

    @Autowired
    private TaskService taskService;
    @Autowired
    private UserRepository userRepository;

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

    /** 複数の応援処理の同時実行 */
    @Test
    void concurrentCheerTaskTest() throws Exception {
        User admin = createTestUser();
        try {
            Task task = taskService.createTask(
                    admin.getId(),
                    "同時応援テスト",
                    Priority.H,
                    LocalDateTime.now().plusDays(10),
                    "複数スレッドによる応援処理の確認"
            );

            Long taskId = task.getId();

            try {
                int threadCount = 10;

                ExecutorService executor =
                        Executors.newFixedThreadPool(threadCount);

                CountDownLatch readyLatch =
                        new CountDownLatch(threadCount);

                CountDownLatch startLatch =
                        new CountDownLatch(1);

                List<Future<?>> futures = new ArrayList<>();

                try {
                    // 操作前の応援数を確認
                    assertEquals(0, taskService
                            .getTaskDetailDto(taskId).cheerCount());

                    // 10件の応援処理を準備
                    for (int i = 0; i < threadCount; i++) {
                        futures.add(executor.submit(() -> {
                            readyLatch.countDown();

                            if (!startLatch.await(
                                    10, TimeUnit.SECONDS)) {
                                throw new IllegalStateException(
                                        "開始待機タイムアウト");
                            }

                            taskService.cheerTask(taskId);

                            return null;
                        }));
                    }

                    // 全スレッドの準備完了を待つ
                    assertTrue(readyLatch.await(
                            10, TimeUnit.SECONDS));

                    // 全スレッドの待機を解除
                    startLatch.countDown();

                    // 全応援処理の終了を待つ
                    for (Future<?> future : futures) {
                        future.get(30, TimeUnit.SECONDS);
                    }

                    // データベースから最新状態を取得
                    var savedTask =
                            taskService.getTaskDetailDto(taskId);

                    assertEquals(taskId, savedTask.id());
                    assertEquals(threadCount,
                            savedTask.cheerCount());

                    assertFalse(savedTask.completed());
                    assertFalse(savedTask.expired());
                    assertTrue(savedTask.canCheer());
                    assertEquals(0,
                            savedTask.progressPercentage());
                    assertEquals(0,
                            savedTask.totalSubTaskCount());

                } finally {
                    startLatch.countDown();
                    executor.shutdownNow();

                    assertTrue(executor.awaitTermination(
                            30, TimeUnit.SECONDS));
                }

            } finally {
                taskService.deleteTask(taskId);
            }

        } finally {
            userRepository.deleteById(admin.getId());
        }
    }
}