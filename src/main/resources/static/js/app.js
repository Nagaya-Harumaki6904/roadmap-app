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
初期表示・定期更新
======================================== */

updateRemainingTimes();

setInterval(updateRemainingTimes, SECOND);