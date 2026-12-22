package com.han.interview.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.han.interview.common.Result;
import com.han.interview.common.UserContext;
import com.han.interview.model.dto.QuestionSaveRequest;
import com.han.interview.model.entity.QuestionBank;
import com.han.interview.model.vo.QuestionVO;
import com.han.interview.service.QuestionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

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

    //新增面试题
    @Operation(summary = "新增面试题")
    @PostMapping("/admin/add")
    public Result<Long> addQuestionRequest( @Valid @RequestBody QuestionSaveRequest request) {
        return Result.success(questionService.addQuestionRequest(UserContext.getUserId(),request));
    }
    //修改面试题目
    @Operation(summary = "修改面试题目")
    @PutMapping("/admin/update/{id}")
    public Result<Void> updateQuestionRequest(@PathVariable Long id,@Valid @RequestBody QuestionSaveRequest request){
       questionService.updateQuestionRequest(UserContext.getUserId(),id,request);
       return Result.success();
    }


    //一键收藏 / 取消收藏题目
    @Operation(summary = "一键收藏 / 取消收藏题目")
    @PostMapping("/favorite/{questionId}")
    public Result<Boolean> toggleFavorite(@PathVariable long questionId){
        return Result.success(questionService.toggleFavorite(UserContext.getUserId(), questionId));
    }

    @Operation(summary = "检查题目是否已收藏")
    @GetMapping("/favorite/check/{questionId}")
    public Result<Boolean> checkFavorite(@PathVariable long questionId){
        return Result.success(questionService.checkFavorite(UserContext.getUserId(), questionId));

    }

    @Operation(summary = "我的收藏")
    @GetMapping("/favorite/my")
    public Result<List<QuestionVO>> listMyFavorites() {
        return Result.success(questionService.listMyFavorites(UserContext.getUserId()));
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
