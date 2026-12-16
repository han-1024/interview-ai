package com.han.interview.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "账号不能为空")
        @Size(min = 3, max = 32, message = "账号长度需在 3~32 位之间")
        String username,

        @NotBlank(message = "密码不能为空")
        @Size(min = 6, max = 32, message = "密码长度需在 6~32 位之间")
        String password,

        @NotBlank(message = "昵称不能为空")
        String nickname,

        String targetJob
) {
}
