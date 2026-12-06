const remainingTimes =
    document.querySelectorAll(".remaining-time");

const SECOND = 1000;
const MINUTE = SECOND * 60;
const HOUR = MINUTE * 60;
const DAY = HOUR * 24;

function updateRemainingTimes() {
    const now = Date.now();

    remainingTimes.forEach(element => {
        const deadline = new Date(
            element.dataset.deadline + "+09:00"
        ).getTime();

        const remaining = deadline - now;

        element.classList.toggle(
            "urgent", remaining <= DAY * 7
        );

        if (remaining <= 0) {
            element.textContent = "期限切れ";
            return;
        }

        if (remaining >= DAY) {
            const days = Math.ceil(remaining / DAY);

            element.textContent = `あと${days}日`;
        } else {
            const hours = Math.floor(remaining / HOUR);
            const minutes = Math.floor(
                (remaining % HOUR) / MINUTE
            );
            const seconds = Math.floor(
                (remaining % MINUTE) / SECOND
            );

            element.textContent =
                `あと${hours}時間${minutes}分${seconds}秒`;
        }
    });
}

updateRemainingTimes();

setInterval(updateRemainingTimes, SECOND);