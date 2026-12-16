package com.han.interview.model.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record StartInterviewRequest(
        @NotBlank(message = "面试专场主题不能为空（例如：Redis高并发专场）")
        String topic,

        @Min(value = 1, message = "难度范围为 1~3")
        @Max(value = 3, message = "难度范围为 1~3")
        Integer difficulty
) {
}
