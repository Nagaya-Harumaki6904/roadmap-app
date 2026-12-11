"use strict";
function initializeSubTasks() {
    const form = document.getElementById("subtask-add-form");
    if (!form) {
        return;
    }
    form.addEventListener("submit", addSubTask);
}

initializeSubTasks();

async function addSubTask(event) {

    event.preventDefault();

    const form = event.currentTarget;
    const input = document.getElementById("subtask-name");
    const button = form.querySelector("button[type='submit']");
    const error = document.getElementById("subtask-error");

    const taskName = input.value.trim();

    error.hidden = true;
    error.textContent = "";

    if (!taskName || taskName.length > 200) {

        error.textContent =
            "小タスク名は1〜200文字で入力してください。";

        error.hidden = false;
        return;
    }

    // 二重送信防止
    button.disabled = true;
    input.disabled = true;

    try {

        const csrfToken =
            document.querySelector('meta[name="_csrf"]').content;

        const csrfHeader =
            document.querySelector('meta[name="_csrf_header"]').content;

        const response = await fetch(form.action, {

            method: "POST",

            headers: {
                "Content-Type": "application/json",
                "Accept": "application/json",
                [csrfHeader]: csrfToken
            },

            body: JSON.stringify({
                taskName: taskName
            })
        });

        if (!response.ok || response.redirected) {
            throw new Error("小タスクの追加に失敗しました。");
        }

        const task = await response.json();

        // 親タスクの完了・期限切れ状態が変化した場合
        const detail = document.querySelector(".task-detail");

        if (
            detail.dataset.completed !== String(task.completed) ||
            detail.dataset.expired !== String(task.expired)
        ) {
            window.location.reload();
            return;
        }

        // 画面の更新
        renderSubTasks(task.subTasks);
        updateTaskProgress(task);

        // 入力欄の初期化
        input.value = "";

    } catch (e) {

        console.error(e);

        error.textContent =
            "小タスクの追加結果を確認できませんでした。"
            + "再操作の前に画面を更新してください。";

        error.hidden = false;

    } finally {

        button.disabled = false;
        input.disabled = false;
        input.focus();
    }
}
function updateTaskProgress(task) {

    const progressValue =
        document.querySelector(".detail-progress-value");

    const progressBar =
        document.querySelector(".progress-bar");

    const segments =
        progressBar.querySelectorAll(".progress-segment");

    const summary =
        document.querySelector(".progress-summary");

    // 進捗率
    progressValue.textContent =
        `${task.progressPercentage}%`;

    // アクセシビリティ用の属性
    progressBar.setAttribute(
        "aria-valuenow",
        task.progressPercentage
    );

    // 進捗グラフ
    segments.forEach((segment, index) => {

        segment.classList.toggle(
            "filled",
            index < task.progressLevel
        );
    });

    // 完了数 / 全小タスク数
    summary.textContent =
        `${task.completedSubTaskCount} / `
        + `${task.totalSubTaskCount} タスク完了`;

    summary.hidden = task.totalSubTaskCount === 0;
}