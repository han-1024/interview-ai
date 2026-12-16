package com.han.interview.model.vo;

import com.han.interview.model.entity.Question;

public record QuestionVO(
        Long id,
        Long bankId,
        String title,
        String content,
        String standardAnswer,
        Integer difficulty,
        String tags,
        Long viewCount
) {
    public static QuestionVO fromEntity(Question q) {
        return new QuestionVO(
                q.getId(),
                q.getBankId(),
                q.getTitle(),
                q.getContent(),
                q.getStandardAnswer(),
                q.getDifficulty(),
                q.getTags(),
                q.getViewCount()
        );
    }
}
