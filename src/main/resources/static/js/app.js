const SECOND = 1000;
const MINUTE = SECOND * 60;
const HOUR = MINUTE * 60;
const DAY = HOUR * 24;

// 締切までの残り時間を更新
function updateRemainingTimes() {
    const now = Date.now();
    const remainingTimes = document.querySelectorAll(".remaining-time");

    remainingTimes.forEach(element => {
        const card = element.closest(
            ".task-card, .task-detail"
        );
        // 完了済みタスクは更新しない
        if (
            element.hidden ||
            card?.dataset.completed === "true"
        ) {
            return;
        }
        const deadline = new Date(
            element.dataset.deadline + "+09:00"
        ).getTime();
        const remaining = deadline - now;

        if (!Number.isFinite(deadline)) {
            element.textContent = "日時未設定";
            element.classList.remove("urgent");
            return;
        }

        element.classList.toggle(
            "urgent",
            remaining <= DAY * 7
        );

        // 期限切れ
        if (remaining <= 0) {
            element.textContent = "期限切れ";
            if (card) {
                card.dataset.expired = "true";
                const button = card.querySelector(".cheer-button");
                if (button) {
                    button.disabled = true;
                    button.dataset.canCheer = "false";
                    const image = button.querySelector(".cheer-image");
                    if (image && button.dataset.sadImage) {
                        image.src = button.dataset.sadImage;
                    }
                }
            }
            return;
        }

        // 残り24時間以上
        if (remaining >= DAY) {
            element.textContent =`あと${Math.ceil(remaining / DAY)}日`;
            return;
        }
        // 残り24時間未満
        element.textContent =`あと${formatCountdown(remaining)}`;
    });
}

function formatCountdown(remaining) {
    const totalSeconds = Math.ceil(remaining / SECOND);
    const hours = Math.floor(totalSeconds / 3600);
    const minutes = Math.floor(
        (totalSeconds % 3600) / 60
    );
    const seconds = totalSeconds % 60;

    return `${padZero(hours)}:${padZero(minutes)}:${padZero(seconds)}`;
}

function padZero(value) {
    return String(value).padStart(2, "0");
}
const BIRD_COLORS = [
    "blue",
    "lavender",
    "gray",
    "mint"
];
// 応援処理中の状態を管理
let cheerRequestInProgress = false;
const COLOR_CHANGE_DURATION = 300;

async function changeBirdColor(image) {
    const button = image.closest(".cheer-button");
    if (
        !button ||
        button.dataset.canCheer !== "true"
    ) {
        return;
    }

    // 現在の画像ファイル名を取得
    const currentColor = image.src
        .split("/")
        .pop()
        .replace(".png", "");

    // 現在の色を抽選対象から除外
    const availableColors = BIRD_COLORS.filter(
        color => color !== currentColor
    );

    // ランダムに色を選択
    const randomIndex = Math.floor(
        Math.random() * availableColors.length
    );

    const nextColor = availableColors[randomIndex];

    // 現在の画像と同じディレクトリを使用
    const nextSrc = new URL(
        `${nextColor}.png`,
        image.src
    ).href;

    // 新しい画像を事前に読み込む
    const nextImage = new Image();
    nextImage.src = nextSrc;

    try {
        await nextImage.decode();
    } catch (error) {
        console.error("画像の読み込みに失敗しました", error);
        return;
    }
    // 画像読み込み中に応援不可になった場合
    if (button.dataset.canCheer !== "true") {
        return;
    }
    // フェードアウト
    image.classList.add("changing");

    await new Promise(resolve =>
        setTimeout(resolve, COLOR_CHANGE_DURATION)
    );

    // 応援可能な場合のみ画像を切り替える
    if (button.dataset.canCheer === "true") {
        image.src = nextSrc;
    }
    // フェードイン
        image.classList.remove("changing");
}

const cheerButtons = document.querySelectorAll(".cheer-button");
cheerButtons.forEach(button => {
    button.addEventListener("click", () => {
        cheerTask(button);
    });
});

async function cheerTask(button) {
    // 応援できない場合は処理しない
    if (
        cheerRequestInProgress ||
        button.disabled ||
        button.dataset.canCheer !== "true"
    ) {
        return;
    }
    const cheerCount = button.querySelector(".cheer-count");
    const cheerImage = button.querySelector(".cheer-image");
    const cheerUrl = button.dataset.cheerUrl;

    // 通信中の連続操作を防止
    cheerRequestInProgress = true;
    button.disabled = true;
    synchronizeOperationState();

    try {
        // 応援APIへPOSTリクエスト
        const csrfToken = document.querySelector(
            'meta[name="_csrf"]'
        ).content;

        const csrfHeader = document.querySelector(
            'meta[name="_csrf_header"]'
        ).content;

        const response = await fetch(cheerUrl, {
            method: "POST",
            headers: {
                "Accept": "application/json",
                [csrfHeader]: csrfToken
            }
        });

        // 応援不可
        if (response.status === 409) {
            button.dataset.canCheer = "false";
            alert("このタスクには応援できません。");
            return;
        }

        // その他の通信エラー
        if (!response.ok) {
            throw new Error(
                `HTTP Error: ${response.status}`
            );
        }

        // JSONレスポンスを取得
        const data = await response.json();

        // 応援数を更新
        cheerCount.textContent = data.cheerCount;

        // ハートと+1のエフェクトを表示
        showCheerEffect(button);

        // はるまきの色を変更
        await changeBirdColor(cheerImage);

    } catch (error) {
        console.error("応援処理に失敗しました", error);
        alert(
            "応援結果を確認できませんでした。" +
            "ページを再読み込みして確認してください。"
        );
    } finally {
        cheerRequestInProgress = false;
        // 応援可能な場合のみボタンを再有効化
        button.disabled = button.dataset.canCheer !== "true";
        synchronizeOperationState();
    }
}

function showCheerEffect(button) {
    const effects = [
        {
            text: "+1",
            className: "cheer-plus"
        },
        {
            text: "♥",
            className: "cheer-heart-left"
        }
    ];

    effects.forEach(effect => {

        // エフェクト用の要素を生成
        const element = document.createElement("span");

        element.classList.add(
            "cheer-effect",
            effect.className
        );
        element.textContent = effect.text;
        element.setAttribute("aria-hidden", "true");

        // 応援ボタン内に追加
        button.appendChild(element);

        // アニメーション終了後に削除
        element.addEventListener(
            "animationend",
            () => element.remove(),
            { once: true }
        );

        // アニメーションが無効な場合も削除
        setTimeout(() => element.remove(), 1000);
    });
}
// 応援ボタンと小タスクの操作状態を同期
function synchronizeOperationState() {

    const detail =
        document.querySelector(".task-detail");

    if (!detail) {
        return;
    }

    const button =
        detail.querySelector(".cheer-button");

    const subTaskBusy =
        typeof subTaskRequestInProgress !== "undefined"
        && subTaskRequestInProgress;

    const subTaskEditing =
        typeof editingSubTaskId !== "undefined"
        && editingSubTaskId !== null;
    // 親タスクの手動完了ボタン
    const statusButton =
        document.getElementById("task-status-button");

    if (statusButton) {

        statusButton.disabled =
            cheerRequestInProgress
            || subTaskBusy
            || subTaskEditing;
    }

    if (button) {

        button.disabled =
            button.dataset.canCheer !== "true"
            || cheerRequestInProgress
            || subTaskBusy
            || subTaskEditing;
    }

    const panel =
        document.getElementById("subtask-panel");

    if (!panel) {
        return;
    }

    const isAdmin =
        panel.dataset.isAdmin === "true";

    panel.querySelectorAll("input, button")
        .forEach(control => {

            const isEditControl =
                control.closest(".subtask-edit-form")
                !== null;

            control.disabled =
                !isAdmin
                || cheerRequestInProgress
                || subTaskBusy
                || (subTaskEditing && !isEditControl);
        });
}

updateRemainingTimes();
setInterval(updateRemainingTimes, SECOND);