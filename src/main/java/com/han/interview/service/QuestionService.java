package com.han.interview.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.han.interview.model.entity.QuestionBank;
import com.han.interview.model.vo.QuestionVO;

import java.util.List;

public interface QuestionService {

    List<QuestionBank> listBanks();

    Page<QuestionVO> pageQuestions(Long bankId, Integer difficulty, long current, long size);

    QuestionVO getQuestionDetail(Long questionId);

    List<QuestionVO> listHotQuestions(int topN);

    boolean toggleFavorite(long userId, long questionId);

    Boolean checkFavorite(Long userId, long questionId);

    List<QuestionVO> listMyFavorites(Long userId);
}
