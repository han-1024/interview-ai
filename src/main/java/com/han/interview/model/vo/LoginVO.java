package com.han.interview.model.vo;

public record LoginVO(
        Long userId,
        String username,
        String nickname,
        String token
) {
}
