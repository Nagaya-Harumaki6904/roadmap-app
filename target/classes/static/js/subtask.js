"use strict";
// ★初期化・状態管理
let subTaskRequestInProgress = false;
let editingSubTaskId = null;
initializeSubTasks();

// ___共通処理___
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
// 小タスクの操作状態を管理
function setSubTaskBusy(busy) {
    subTaskRequestInProgress = busy;
    synchronizeOperationState();
}

function showSubTaskError(message = "") {
    const error = document.getElementById("subtask-error");
    error.textContent = message;
    error.hidden = !message;
}

//画面更新処理の共通化
// タスク情報を画面に反映
function applyTaskUpdate(task) {

    updateTaskStatus(task);
    renderSubTasks(task.subTasks);
    updateTaskProgress(task);
    updateTaskDeadline(task);
    updateCheerStatus(task);
    updateManualTaskStatus(task);
}
// ___共通処理ここまで___

// ___小タスク操作___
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
// 小タスクのクリックイベント
function handleSubTaskClick(event) {

    if (
        subTaskRequestInProgress ||
        editingSubTaskId !== null
    ) {
        return;
    }

    const editButton =
        event.target.closest(".subtask-edit-button");

    const deleteButton =
        event.target.closest(".subtask-delete-button");

    // 編集ボタン
    if (editButton) {

        const row =
            editButton.closest(".subtask-row");

        startSubTaskEdit(row);

        return;
    }

    // 削除ボタン
    if (deleteButton) {

        const row =
            deleteButton.closest(".subtask-row");

        deleteSubTask(row);
    }
}

// 小タスクの編集開始
function startSubTaskEdit(row) {
    editingSubTaskId = row.dataset.subtaskId;
    showSubTaskError();
    const name = row.querySelector(".subtask-name");
    const actions = row.querySelector(".subtask-actions");
    const originalName = name.textContent;

    name.hidden = true;
    actions.hidden = true;

    const form = document.createElement("form");
    form.className = "subtask-edit-form";
    const input = document.createElement("input");

    input.type = "text";
    input.className = "subtask-edit-input";
    input.value = originalName;
    input.maxLength = 200;
    input.required = true;

    input.setAttribute(
        "aria-label",
        "小タスク名"
    );

    // 保存ボタン
    const saveButton = document.createElement("button");

    saveButton.type = "submit";
    saveButton.className = "subtask-save-button";
    saveButton.textContent = "✓";
    saveButton.title = "保存";
    
    saveButton.setAttribute("aria-label", "保存");

    // キャンセルボタン
    const cancelButton = document.createElement("button");

    cancelButton.type = "button";
    cancelButton.className = "subtask-cancel-button";
    cancelButton.textContent = "×";
    cancelButton.title = "キャンセル";

    cancelButton.setAttribute(
        "aria-label",
        "キャンセル"
    );

    form.append(input, saveButton, cancelButton);
    row.append(form);

    // 保存処理
    form.addEventListener("submit", event => {
        event.preventDefault();
        saveSubTaskEdit(row, input);
    });

    // キャンセル処理
    cancelButton.addEventListener("click", () => {
        cancelSubTaskEdit(row);
    });

    // Escキーでキャンセル
    form.addEventListener("keydown", event => {
        if (
            event.key === "Escape" &&
            !subTaskRequestInProgress
        ) {
            event.preventDefault();
            cancelSubTaskEdit(row);
        }
    });

    row.classList.add("is-editing");

    setSubTaskBusy(false);

    input.focus();
    input.select();
}

// 小タスクの編集キャンセル
function cancelSubTaskEdit(row) {
    if (subTaskRequestInProgress) {
        return;
    }
    const form = row.querySelector(".subtask-edit-form");
    const name = row.querySelector(".subtask-name");
    const actions = row.querySelector(".subtask-actions");

    form.remove();

    name.hidden = false;
    actions.hidden = false;
    row.classList.remove("is-editing");

    editingSubTaskId = null;

    showSubTaskError();
    setSubTaskBusy(false);
    actions.querySelector(".subtask-edit-button").focus();
}

// 小タスク名の保存
async function saveSubTaskEdit(row, input) {
    if (subTaskRequestInProgress) {
        return;
    }
    const taskName = input.value.trim();
    showSubTaskError();
    if (!taskName || taskName.length > 200) {
        showSubTaskError(
            "小タスク名は1〜200文字で入力してください。"
        );
        input.focus();
        return;
    }

    const originalName = row.querySelector(".subtask-name").textContent;
    
    // 変更がなければ通信しない
    if (taskName === originalName) {
        cancelSubTaskEdit(row);
        return;
    }

    const form = document.getElementById("subtask-add-form");
    const subTaskId = row.dataset.subtaskId;
    const url = `${form.action}/${subTaskId}`;
    setSubTaskBusy(true);
    
    try {
        const task = await requestSubTask(
            url,
            "PATCH",
            { taskName: taskName }
        );

        editingSubTaskId = null;

        applyTaskUpdate(task);

    } catch (e) {

        console.error(e);

        showSubTaskError(
            "小タスク名の更新結果を確認できませんでした。"
            + "再操作の前に画面を更新してください。"
        );

    } finally {

        setSubTaskBusy(false);
    }
}

// 小タスクの削除
async function deleteSubTask(row) {
    if (
        subTaskRequestInProgress ||
        editingSubTaskId !== null
    ) {
        return;
    }
    const taskName = row.querySelector(".subtask-name").textContent;
    const confirmed = window.confirm(
        `「${taskName}」を削除しますか？\n`
        + "この操作は取り消せません。"
    );
    if (!confirmed) {
        return;
    }
    const form = document.getElementById("subtask-add-form");
    const subTaskId = row.dataset.subtaskId;
    const url = `${form.action}/${subTaskId}`;
    showSubTaskError();
    setSubTaskBusy(true);

    try {
        const task = await requestSubTask(
            url,
            "DELETE"
        );
        applyTaskUpdate(task);
    } catch (e) {
        console.error(e);
        showSubTaskError(
            "小タスクの削除結果を確認できませんでした。"
            + "再操作の前に画面を更新してください。"
        );
    } finally {
        setSubTaskBusy(false);
    }
}

// 親タスクの状態を更新
function updateTaskStatus(task) {

    const detail = document.querySelector(".task-detail");
    detail.dataset.priority = task.priority;
    detail.dataset.completed = String(task.completed);
    detail.dataset.expired = String(task.expired);
}

// 締切表示を更新
function updateTaskDeadline(task) {
    const detail = document.querySelector(".task-detail");
    const remainingTime = detail.querySelector(".remaining-time");
    const completedLabel = detail.querySelector(".completed-label");

    remainingTime.dataset.deadline = task.deadline;
    remainingTime.hidden = task.completed;
    completedLabel.hidden = !task.completed;

    // カウントダウンを即時更新
    updateRemainingTimes();
}
// 応援ボタンの状態を更新
function updateCheerStatus(task) {

    const detail = document.querySelector(".task-detail");
    const button = detail.querySelector(".cheer-button");
    const image = button.querySelector(".cheer-image");
    const count = button.querySelector(".cheer-count");

    // 締切を通信中に過ぎた場合も考慮
    const expired = detail.dataset.expired === "true";
    const canCheer = task.canCheer && !expired;
    const wasCanCheer = button.dataset.canCheer === "true";

    button.dataset.canCheer = String(canCheer);
    count.textContent = task.cheerCount;

    if (task.completed) {
        image.src = button.dataset.happyImage;
    } else if (expired) {
        image.src = button.dataset.sadImage;
    } else if (!wasCanCheer) {
        image.src = button.dataset.blueImage;
    }
    synchronizeOperationState();
}

// ___小タスク操作ここまで___

// ___画面描画・実行___
// 小タスク一覧の再描画
function renderSubTasks(subTasks) {
    const panel = document.getElementById("subtask-panel");
    const isAdmin = panel.dataset.isAdmin === "true";
    const list = document.getElementById("subtask-list");
    const empty = document.getElementById("subtask-empty");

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

        name.className = "subtask-name";
        name.textContent = subTask.taskName;

        label.append(checkbox, name);
        row.append(label);

        // 管理者用の操作ボタン
        if (isAdmin) {
            const actions = document.createElement("div");
            actions.className = "subtask-actions";
            const editButton = document.createElement("button");
            editButton.type = "button";
            editButton.className = "subtask-edit-button";
            editButton.textContent = "✎";
            editButton.title = "小タスクを編集";
            editButton.setAttribute(
                "aria-label",
                "小タスクを編集"
            );

            editButton.disabled = subTaskRequestInProgress;

            // 削除ボタン
            const deleteButton = document.createElement("button");

            deleteButton.type = "button";
            deleteButton.className = "subtask-delete-button";
            deleteButton.textContent = "🗑";
            deleteButton.title = "小タスクを削除";

            deleteButton.setAttribute(
                "aria-label",
                "小タスクを削除"
            );

            deleteButton.disabled = subTaskRequestInProgress;

            actions.append(editButton, deleteButton);
            row.append(actions);
        }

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
        list.addEventListener("click", handleSubTaskClick);
    }
    const statusButton = document.getElementById("task-status-button");

    if (statusButton) {
        statusButton.addEventListener(
            "click",
            changeTaskStatus
        );
    }
}

// 親タスクの完了・再開
async function changeTaskStatus(event) {

    const button = event.currentTarget;

    if (
        button.disabled ||
        subTaskRequestInProgress ||
        cheerRequestInProgress ||
        editingSubTaskId !== null
    ) {
        return;
    }

    // 現在の完了状態を反転
    const completed =
        button.dataset.completed !== "true";

    const url = button.dataset.statusUrl;

    showSubTaskError();

    setSubTaskBusy(true);

    try {

        const task = await requestSubTask(
            url,
            "PATCH",
            {
                completed: completed
            }
        );

        applyTaskUpdate(task);

    } catch (error) {

        console.error(error);

        showSubTaskError(
            "タスクの完了状態の更新結果を確認できませんでした。" +
            "再操作の前に画面を更新してください。"
        );

    } finally {

        setSubTaskBusy(false);
    }
}
// 手動完了ボタンの表示と状態を更新
function updateManualTaskStatus(task) {

    const actions =
        document.getElementById("task-status-actions");

    const button =
        document.getElementById("task-status-button");

    if (!actions || !button) {
        return;
    }

    // 小タスクが存在する場合は非表示
    actions.hidden =
        task.totalSubTaskCount !== 0;

    button.dataset.completed =
        String(task.completed);

    button.textContent = task.completed
        ? "未完了に戻す"
        : "✓ タスクを完了する";
}
// ___画面描画・実行ここまで___