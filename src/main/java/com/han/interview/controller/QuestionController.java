package com.han.interview.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.han.interview.common.Result;
import com.han.interview.model.entity.QuestionBank;
import com.han.interview.model.vo.QuestionVO;
import com.han.interview.service.QuestionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "02-面试题库与热榜模块")
@RestController
@RequestMapping("/api/question")
public class QuestionController {

    private final QuestionService questionService;

    public QuestionController(QuestionService questionService) {
        this.questionService = questionService;
    }

    @Operation(summary = "获取全部面试题库分类")
    @GetMapping("/banks")
    public Result<List<QuestionBank>> listBanks() {
        return Result.success(questionService.listBanks());
    }

    @Operation(summary = "分页检索面试题目")
    @GetMapping("/list")
    public Result<Page<QuestionVO>> pageQuestions(
            @RequestParam(required = false) Long bankId,
            @RequestParam(required = false) Integer difficulty,
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size) {
        return Result.success(questionService.pageQuestions(bankId, difficulty, current, size));
    }

    @Operation(summary = "获取题目详情与标准解析（含防穿透/Redisson防击穿/随机TTL防雪崩）")
    @GetMapping("/detail/{id}")
    public Result<QuestionVO> getQuestionDetail(@PathVariable Long id) {
        return Result.success(questionService.getQuestionDetail(id));
    }

    @Operation(summary = "获取全站高频热题排行榜（基于 Redis ZSet）")
    @GetMapping("/hot")
    public Result<List<QuestionVO>> listHotQuestions(@RequestParam(defaultValue = "10") int topN) {
        return Result.success(questionService.listHotQuestions(topN));
    }
}
