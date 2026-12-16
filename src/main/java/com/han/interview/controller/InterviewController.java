package com.han.interview.controller;

import com.han.interview.common.ErrorCode;
import com.han.interview.common.Result;
import com.han.interview.common.UserContext;
import com.han.interview.common.exception.BusinessException;
import com.han.interview.mapper.InterviewSessionMapper;
import com.han.interview.model.dto.StartInterviewRequest;
import com.han.interview.model.entity.InterviewSession;
import com.han.interview.model.entity.User;
import com.han.interview.model.vo.InterviewSessionVO;
import com.han.interview.service.QuotaService;
import com.han.interview.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;

@Tag(name = "03-AI 模拟面试模块（v1.0 配额管控 + v2.0 流式对话预留）")
@RestController
@RequestMapping("/api/interview")
public class InterviewController {

    private final UserService userService;
    private final QuotaService quotaService;
    private final InterviewSessionMapper sessionMapper;

    public InterviewController(
            UserService userService,
            QuotaService quotaService,
            InterviewSessionMapper sessionMapper) {
        this.userService = userService;
        this.quotaService = quotaService;
        this.sessionMapper = sessionMapper;
    }

    @Operation(summary = "发起一场 AI 模拟面试（执行 Redis+Lua 防刷限流与免费额度扣减）")
    @PostMapping("/start")
    public Result<InterviewSessionVO> startInterview(@Valid @RequestBody StartInterviewRequest request) {
        Long userId = UserContext.getUserId();
        User user = userService.getCurrentUser(userId);
        int maxQuota = user.getDailyAiQuota() == null ? 5 : user.getDailyAiQuota();

        // 原子校验防刷窗口并扣减今日额度
        long remaining = quotaService.checkAndDeductQuota(userId, maxQuota);

        int difficulty = request.difficulty() == null ? 2 : request.difficulty();
        InterviewSession session = new InterviewSession();
        session.setUserId(userId);
        session.setTopic(request.topic());
        session.setDifficulty(difficulty);
        session.setStatus("IN_PROGRESS");
        session.setTokenUsed(0);
        sessionMapper.insert(session);

        String welcomePrompt = "你好，" + user.getNickname() + "！欢迎进入【" + request.topic()
                + "】模拟面试。请先做一分钟简短自我介绍，或直接聊聊你最近在项目中用 Redis 解决过的核心问题。";

        return Result.success(new InterviewSessionVO(
                session.getId(),
                session.getTopic(),
                difficulty,
                session.getStatus(),
                remaining,
                welcomePrompt
        ));
    }

    /**
     * SSE 打字机流式问答接口（v1.0 内置虚拟线程流式演示；寒假 v2.0 学完 Spring AI 后直接替换为 ChatClient 流）
     */
    @Operation(summary = "AI 面试官 SSE 流式追问接口（提前熟悉 Server-Sent Events 流式输出）")
    @GetMapping(value = "/{sessionId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamChat(
            @PathVariable Long sessionId,
            @RequestParam String answer) {
        Long userId = UserContext.getUserId();
        InterviewSession session = sessionMapper.selectById(sessionId);
        if (session == null || !session.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "面试会话不存在或无权访问");
        }

        SseEmitter emitter = new SseEmitter(120_000L);

        // 利用 JDK 21+ 虚拟线程异步推送流式分片（v2.0 接入 Spring AI 后替换为 chatClient.prompt().stream().content()）
        Thread.startVirtualThread(() -> {
            try {
                String[] mockTokens = {
                        "收到你的回答！",
                        "你提到了核心概念，",
                        "那我继续追问一下：",
                        "在高并发场景下，如果锁的业务执行时间超过了过期时间，",
                        "或者 Redis 主节点刚加锁成功就宕机还没同步给从节点，你会怎么权衡处理？",
                        "（提示：v2.0 接入 Spring AI + DeepSeek 后此处将由真实大模型结合题库 RAG 实时追问）"
                };
                for (String chunk : mockTokens) {
                    emitter.send(SseEmitter.event().name("message").data(chunk));
                    Thread.sleep(180);
                }
                emitter.send(SseEmitter.event().name("done").data("[DONE]"));
                emitter.complete();
            } catch (IOException | InterruptedException e) {
                emitter.completeWithError(e);
            }
        });

        return emitter;
    }
}
