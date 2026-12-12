"use strict";
let subTaskRequestInProgress = false;

function initializeSubTasks() {
    const panel = document.getElementById("subtask-panel");
    const form = document.getElementById("subtask-add-form");
    const list = document.getElementById("subtask-list");

    if (!panel || panel.dataset.isAdmin !== "true") {
        return;
    }
    if (form) {
        form.addEventListener("submit", addSubTask);
    }
    if (list) {
        list.addEventListener("change", changeSubTaskStatus);
    }
}

async function addSubTask(event) {
    event.preventDefault();
    if (subTaskRequestInProgress) {
        return;
    }
    const form = event.currentTarget;
    const input = document.getElementById("subtask-name");
    const taskName = input.value.trim();
    showSubTaskError();
    if (!taskName || taskName.length > 200) {
        showSubTaskError(
            "小タスク名は1〜200文字で入力してください。"
        );
        return;
    }

    setSubTaskBusy(true);

    try {
        const task = await requestSubTask(
            form.action,
            "POST",
            { taskName: taskName }
        );
        input.value = "";
        applyTaskUpdate(task);

    } catch (e) {
        console.error(e);
        showSubTaskError(
            "小タスクの追加結果を確認できませんでした。"
            + "再操作の前に画面を更新してください。"
        );
    } finally {
        setSubTaskBusy(false);
        input.focus();
    }
}

// 小タスク一覧の再描画
function renderSubTasks(subTasks) {
    const panel = document.getElementById("subtask-panel");
    const isAdmin = panel.dataset.isAdmin === "true";
    const list = document.getElementById("subtask-list");
    const empty = document.getElementById("subtask-empty");

    // 現在の一覧を初期化
    list.replaceChildren();
    empty.hidden = subTasks.length !== 0;
    
    subTasks.forEach(subTask => {
        const row = document.createElement("div");
        row.className = "subtask-row";
        row.dataset.subtaskId = subTask.id;
        if (subTask.completed) {
            row.classList.add("is-completed");
        }
        const label = document.createElement("label");
        label.className = "subtask-label";
        const checkbox = document.createElement("input");

        checkbox.type = "checkbox";
        checkbox.className = "subtask-checkbox";
        checkbox.checked = subTask.completed;
        checkbox.disabled =
            !isAdmin || subTaskRequestInProgress;

        const name = document.createElement("span");

        name.textContent = subTask.taskName;

        label.append(checkbox, name);
        row.append(label);
        list.append(row);
    });
}
function updateTaskProgress(task) {
    const progressValue = document.querySelector(".detail-progress-value");
    const progressBar = document.querySelector(".progress-bar");
    const segments = progressBar.querySelectorAll(".progress-segment");
    const summary = document.querySelector(".progress-summary");

    // 進捗率
    progressValue.textContent = `${task.progressPercentage}%`;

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

// 非同期通信の共通関数
async function requestSubTask(url, method, body) {
    const csrfToken = document.querySelector('meta[name="_csrf"]').content;
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]').content;
    const headers = {
        "Accept": "application/json",
        [csrfHeader]: csrfToken
    };
    const options = {
        method: method,
        headers: headers
    };
    if (body !== undefined) {
        headers["Content-Type"] = "application/json";
        options.body = JSON.stringify(body);
    }
    const response = await fetch(url, options);

    if (!response.ok || response.redirected) {
        throw new Error(
            `リクエストに失敗しました: ${response.status}`
        );
    }
    return await response.json();
}

// 操作制御・エラー表示の共通関数
function setSubTaskBusy(busy) {
    subTaskRequestInProgress = busy;
    const panel = document.getElementById("subtask-panel");
    const isAdmin = panel.dataset.isAdmin === "true";
    const controls = panel.querySelectorAll("input, button");
    controls.forEach(control => {
        control.disabled = busy || !isAdmin;
    });
}

function showSubTaskError(message = "") {
    const error = document.getElementById("subtask-error");
    error.textContent = message;
    error.hidden = !message;
}

//画面更新処理の共通化
function applyTaskUpdate(task) {
    const detail =
        document.querySelector(".task-detail");
    if (
        detail.dataset.completed !== String(task.completed) ||
        detail.dataset.expired !== String(task.expired)
    ) {
        window.location.reload();
        return;
    }

    renderSubTasks(task.subTasks);
    updateTaskProgress(task);
}

async function changeSubTaskStatus(event) {
    const checkbox = event.target;
    if (!checkbox.matches(".subtask-checkbox")) {
        return;
    }
    const panel = document.getElementById("subtask-panel");
    if (
        panel.dataset.isAdmin !== "true" ||
        subTaskRequestInProgress
    ) {
        checkbox.checked = !checkbox.checked;
        return;
    }
    const row = checkbox.closest(".subtask-row");
    const form = document.getElementById("subtask-add-form");
    const subTaskId = row.dataset.subtaskId;
    const completed = checkbox.checked;
    const url = `${form.action}/${subTaskId}/status`;
    showSubTaskError();
    setSubTaskBusy(true);

    try {
        const task = await requestSubTask(
            url,
            "PATCH",
            { completed: completed }
        );

        applyTaskUpdate(task);
    } catch (e) {
        console.error(e);
        // 通信前のチェック状態に戻す
        checkbox.checked = !completed;
        showSubTaskError(
            "完了状態の更新結果を確認できませんでした。"
            + "再操作の前に画面を更新してください。"
        );
    } finally {
        setSubTaskBusy(false);
    }
}

initializeSubTasks();