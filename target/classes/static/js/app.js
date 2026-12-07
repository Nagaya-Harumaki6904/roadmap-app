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
初期表示・定期更新
======================================== */

updateRemainingTimes();

setInterval(updateRemainingTimes, SECOND);