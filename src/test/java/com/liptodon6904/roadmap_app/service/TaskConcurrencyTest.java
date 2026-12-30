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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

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
    @Autowired
    private PlatformTransactionManager transactionManager;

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
    /** 応援処理と親タスク編集の競合 */
    @Test
    void concurrentCheerAndUpdateTaskTest() throws Exception {
        User admin = createTestUser();

        try {
            Task task = taskService.createTask(
                    admin.getId(),
                    "編集前のタスク",
                    Priority.H,
                    LocalDateTime.now().plusDays(10),
                    "編集前の説明"
            );

            Long taskId = task.getId();

            try {
                ExecutorService executor =
                        Executors.newFixedThreadPool(2);

                CountDownLatch taskLoadedLatch =
                        new CountDownLatch(1);

                CountDownLatch cheerCompletedLatch =
                        new CountDownLatch(1);

                TransactionTemplate transactionTemplate =
                        new TransactionTemplate(transactionManager);

                LocalDateTime newDeadline =
                        LocalDateTime.now().plusDays(20)
                                .withNano(0);

                try {
                    // 編集処理
                    Future<?> updateFuture = executor.submit(() ->
                            transactionTemplate.executeWithoutResult(status -> {

                        Task loadedTask =
                                taskService.getTask(taskId);
                        assertEquals(0,
                                loadedTask.getCheerCount());

                        // 編集対象の取得完了を通知
                        taskLoadedLatch.countDown();

                        try {
                            // 応援処理の完了を待つ
                            assertTrue(cheerCompletedLatch.await(
                                    30, TimeUnit.SECONDS));

                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            throw new IllegalStateException(e);
                        }

                        // 親タスクを編集
                        taskService.updateTask(
                                taskId,
                                "編集後のタスク",
                                Priority.L,
                                newDeadline,
                                "編集後の説明"
                        );
                    }));

                    // 応援処理
                    Future<?> cheerFuture = executor.submit(() -> {

                        assertTrue(taskLoadedLatch.await(
                                30, TimeUnit.SECONDS));

                        taskService.cheerTask(taskId);

                        // 応援処理のコミット完了を通知
                        cheerCompletedLatch.countDown();

                        return null;
                    });

                    // 両方の処理の終了を待つ
                    cheerFuture.get(40, TimeUnit.SECONDS);
                    updateFuture.get(40, TimeUnit.SECONDS);

                    // 最新のデータを取得
                    var savedTask =
                            taskService.getTaskDetailDto(taskId);

                    // 編集内容の確認
                    assertEquals(taskId, savedTask.id());
                    assertEquals("編集後のタスク",
                            savedTask.taskName());
                    assertEquals(Priority.L, savedTask.priority());
                    assertEquals(newDeadline, savedTask.deadline());
                    assertEquals("編集後の説明",
                            savedTask.description());

                    // 応援数が失われていないことを確認
                    assertEquals(1, savedTask.cheerCount());

                    // その他の状態維持
                    assertFalse(savedTask.completed());
                    assertFalse(savedTask.expired());
                    assertTrue(savedTask.canCheer());
                    assertEquals(0, savedTask.progressPercentage());
                    assertEquals(0, savedTask.totalSubTaskCount());

                } finally {
                    taskLoadedLatch.countDown();
                    cheerCompletedLatch.countDown();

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
    /** 応援処理と完了状態変更の競合 */
    @Test
    void concurrentCheerAndCompleteTaskTest() throws Exception {
        User admin = createTestUser();
        try {
            Task task = taskService.createTask(
                    admin.getId(),
                    "同時完了テスト",
                    Priority.H,
                    LocalDateTime.now().plusDays(10),
                    "応援処理と完了処理の競合確認"
            );

            Long taskId = task.getId();

            try {
                ExecutorService executor =
                        Executors.newFixedThreadPool(2);

                CountDownLatch taskLoadedLatch =
                        new CountDownLatch(1);

                CountDownLatch cheerCompletedLatch =
                        new CountDownLatch(1);

                TransactionTemplate transactionTemplate =
                        new TransactionTemplate(transactionManager);

                try {
                    // 親タスクの完了処理
                    Future<?> completeFuture = executor.submit(() -> {
                        transactionTemplate.executeWithoutResult(status -> {

                            Task loadedTask =
                                    taskService.getTask(taskId);

                            assertFalse(loadedTask.isCompleted());
                            assertEquals(0, loadedTask.getCheerCount());

                            // タスクの取得完了を通知
                            taskLoadedLatch.countDown();

                            try {
                                // 応援処理の完了を待つ
                                assertTrue(cheerCompletedLatch.await(
                                        30, TimeUnit.SECONDS));

                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                                throw new IllegalStateException(e);
                            }

                            // 親タスクを完了状態に変更
                            taskService.updateTaskStatus(taskId, true);
                        });
                    });

                    // 応援処理
                    Future<?> cheerFuture = executor.submit(() -> {

                        assertTrue(taskLoadedLatch.await(
                                30, TimeUnit.SECONDS));

                        taskService.cheerTask(taskId);

                        // 応援処理のコミット完了を通知
                        cheerCompletedLatch.countDown();

                        return null;
                    });

                    // 両方の処理の終了を待つ
                    cheerFuture.get(40, TimeUnit.SECONDS);
                    completeFuture.get(40, TimeUnit.SECONDS);

                    // 完了状態と応援数の確認
                    var savedTask =
                            taskService.getTaskDetailDto(taskId);

                    assertEquals(taskId, savedTask.id());
                    assertTrue(savedTask.completed());
                    assertFalse(savedTask.expired());
                    assertFalse(savedTask.canCheer());
                    assertEquals(1, savedTask.cheerCount());
                    assertEquals(100, savedTask.progressPercentage());
                    assertEquals(5, savedTask.progressLevel());
                    assertEquals(0, savedTask.totalSubTaskCount());

                    // 完了日時の確認
                    assertNotNull(taskService.getTask(taskId)
                            .getCompletedAt());

                    // 完了後の応援が拒否されることを確認
                    assertThrows(
                            IllegalStateException.class,
                            () -> taskService.cheerTask(taskId)
                    );

                    // 拒否後も状態が維持されていることを確認
                    var unchangedTask =
                            taskService.getTaskDetailDto(taskId);

                    assertTrue(unchangedTask.completed());
                    assertFalse(unchangedTask.canCheer());
                    assertEquals(1, unchangedTask.cheerCount());
                    assertEquals(100,
                            unchangedTask.progressPercentage());
                    assertEquals(5, unchangedTask.progressLevel());

                } finally {
                    taskLoadedLatch.countDown();
                    cheerCompletedLatch.countDown();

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
    /** 完了処理が先行する場合の応援処理との競合 */
    @Test
    void concurrentCompleteAndCheerTaskTest() throws Exception {
        User admin = createTestUser();

        try {
            Task task = taskService.createTask(
                    admin.getId(),
                    "完了先行テスト",
                    Priority.H,
                    LocalDateTime.now().plusDays(10),
                    "完了処理が先行する場合の競合確認"
            );

            Long taskId = task.getId();

            try {
                // 既存の応援数を用意
                taskService.cheerTask(taskId);

                ExecutorService executor =
                        Executors.newFixedThreadPool(2);

                CountDownLatch taskLoadedLatch =
                        new CountDownLatch(1);

                CountDownLatch taskCompletedLatch =
                        new CountDownLatch(1);

                TransactionTemplate transactionTemplate =
                        new TransactionTemplate(transactionManager);

                try {
                    // 閲覧者側の応援処理
                    Future<?> cheerFuture = executor.submit(() -> {

                        assertThrows(
                                IllegalStateException.class,
                                () -> transactionTemplate
                                        .executeWithoutResult(status -> {

                                            Task loadedTask =
                                                    taskService.getTask(taskId);

                                            assertFalse(loadedTask.isCompleted());
                                            assertEquals(1,
                                                    loadedTask.getCheerCount());

                                            taskLoadedLatch.countDown();

                                            try {
                                                assertTrue(taskCompletedLatch.await(
                                                        30, TimeUnit.SECONDS));

                                            } catch (InterruptedException e) {
                                                Thread.currentThread().interrupt();
                                                throw new IllegalStateException(e);
                                            }

                                            // 完了後に応援を試みる
                                            taskService.cheerTask(taskId);
                                        })
                        );
                    });

                    // 管理者側の完了処理
                    Future<?> completeFuture = executor.submit(() -> {

                        assertTrue(taskLoadedLatch.await(
                                30, TimeUnit.SECONDS));

                        taskService.updateTaskStatus(taskId, true);

                        taskCompletedLatch.countDown();

                        return null;
                    });

                    // 両方の処理の終了を待つ
                    completeFuture.get(40, TimeUnit.SECONDS);
                    cheerFuture.get(40, TimeUnit.SECONDS);

                    // DBの最終状態を確認
                    var savedTask =
                            taskService.getTaskDetailDto(taskId);

                    assertEquals(taskId, savedTask.id());
                    assertTrue(savedTask.completed());
                    assertFalse(savedTask.expired());
                    assertFalse(savedTask.canCheer());
                    assertEquals(1, savedTask.cheerCount());
                    assertEquals(100, savedTask.progressPercentage());
                    assertEquals(5, savedTask.progressLevel());
                    assertEquals(0, savedTask.totalSubTaskCount());

                    assertNotNull(taskService.getTask(taskId)
                            .getCompletedAt());

                } finally {
                    taskLoadedLatch.countDown();
                    taskCompletedLatch.countDown();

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