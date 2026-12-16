package com.han.interview.model.vo;

public record SignSummaryVO(
        String yearMonth,
        int continuousDays,
        boolean signedToday
) {
}
