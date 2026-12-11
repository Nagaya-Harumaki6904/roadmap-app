package com.liptodon6904.roadmap_app.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubTaskRequest(
        @NotBlank(message = "小タスク名を入れてください")
        @Size(max = 200, message = "小タスク名は200文字以内で入力してください")
        String taskName
) {
}
