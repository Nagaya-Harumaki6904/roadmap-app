/* ========================================
時間計算用の定数
======================================== */

const SECOND = 1000;
const MINUTE = SECOND * 60;
const HOUR = MINUTE * 60;
const DAY = HOUR * 24;


/* ========================================
残り時間の表示
======================================== */

const remainingTimes =
    document.querySelectorAll(".remaining-time");

function updateRemainingTimes() {

    const now = Date.now();

    remainingTimes.forEach(element => {

        const deadline = new Date(
            element.dataset.deadline + "+09:00"
        ).getTime();

        const remaining = deadline - now;

        // 締切日時が不正な場合
        if (!Number.isFinite(deadline)) {
            element.textContent = "日時未設定";
            element.classList.remove("urgent");
            return;
        }

        // 7日以内は赤色で表示
        element.classList.toggle(
            "urgent", remaining <= DAY * 7
        );

        // 期限切れ
        if (remaining <= 0) {

            element.textContent = "期限切れ";

            const card = element.closest(".task-card, .task-detail");

            if (card) {

                card.dataset.expired = "true";

                const button =
                    card.querySelector(".cheer-button");

                if (button) {
                    button.disabled = true;
                    button.dataset.canCheer = "false";
                }
            }

            return;
        }

        // 24時間以上
        if (remaining >= DAY) {

            const days = Math.ceil(remaining / DAY);

            element.textContent = `あと${days}日`;

            return;
        }

        // 24時間未満
        element.textContent =
            `あと${formatCountdown(remaining)}`;
    });
}


/* ========================================
カウントダウンのフォーマット
======================================== */

function formatCountdown(remaining) {

    const totalSeconds = Math.ceil(remaining / SECOND);

    const hours = Math.floor(totalSeconds / 3600);

    const minutes = Math.floor(
        (totalSeconds % 3600) / 60
    );

    const seconds = totalSeconds % 60;

    return `${padZero(hours)}:${padZero(minutes)}:${padZero(seconds)}`;
}


/* ========================================
数字のゼロ埋め
======================================== */

function padZero(value) {
    return String(value).padStart(2, "0");
}

/* ========================================
   はるまきのカラーバリエーション
======================================== */

const BIRD_COLORS = [
    "blue",
    "lavender",
    "gray",
    "mint"
];

const COLOR_CHANGE_DURATION = 300;


/* ========================================
   はるまきの色変更
======================================== */

async function changeBirdColor(image) {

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

    // フェードアウト
    image.classList.add("changing");

    await new Promise(resolve =>
        setTimeout(resolve, COLOR_CHANGE_DURATION)
    );

    // 画像を切り替える
    image.src = nextSrc;

    // フェードイン
    image.classList.remove("changing");
}
/* ========================================
   応援ボタンのイベント登録
======================================== */

const cheerButtons =
    document.querySelectorAll(".cheer-button");

cheerButtons.forEach(button => {

    button.addEventListener("click", () => {
        cheerTask(button);
    });

});


/* ========================================
   応援処理
======================================== */

async function cheerTask(button) {

    // 応援できない場合は処理しない
    if (button.disabled ||
        button.dataset.canCheer !== "true") {
        return;
    }

    const cheerCount =
        button.querySelector(".cheer-count");

    const cheerImage =
        button.querySelector(".cheer-image");

    const cheerUrl = button.dataset.cheerUrl;

    // 通信中の連続クリックを防止
    button.disabled = true;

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

        // 応援可能な場合のみボタンを再有効化
        button.disabled =
            button.dataset.canCheer !== "true";
    }
}
/* ========================================
   応援エフェクトの表示
======================================== */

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

/* ========================================
初期表示・定期更新
======================================== */

updateRemainingTimes();

setInterval(updateRemainingTimes, SECOND);