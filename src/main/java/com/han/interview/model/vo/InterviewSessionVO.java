package com.han.interview.model.vo;

public record InterviewSessionVO(
        Long sessionId,
        String topic,
        Integer difficulty,
        String status,
        long remainingDailyQuota,
        String welcomePrompt
) {
}
