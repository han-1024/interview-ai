package com.han.interview.model.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;


public record QuestionSaveRequest (
    @NotNull(message = "所属题库ID不能为空")
    Long bankId,
    @NotBlank(message = "题目标题不能为空")
    String title,

    String content,
    @NotBlank(message = "标准答案不能为空")
    String standardAnswer,

    @Min(value = 1,message = "难度范围 1～3")
    @Max(value = 3,message = "难度范围 1～3")
    Integer difficulty,

    String tags

){

}
