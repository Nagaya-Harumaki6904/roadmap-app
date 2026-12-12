package com.liptodon6904.roadmap_app.dto;

import jakarta.validation.constraints.NotNull;

public record TaskStatusRequest(
        @NotNull(message = "完了状態を指定してください")
        Boolean completed
) {
}
