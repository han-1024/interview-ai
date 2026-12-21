package com.han.interview.controller;

import com.han.interview.common.Result;
import com.han.interview.common.UserContext;
import com.han.interview.model.dto.LoginRequest;
import com.han.interview.model.dto.RegisterRequest;
import com.han.interview.model.entity.User;
import com.han.interview.model.vo.LoginVO;
import com.han.interview.model.vo.SignSummaryVO;
import com.han.interview.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

@Tag(name = "01-用户与刷题打卡模块")
@RestController
@RequestMapping("/api/user")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }



    @Operation(summary = "用户注册")
    @PostMapping("/register")
    public Result<Long> register(@Valid @RequestBody RegisterRequest request) {
        return Result.success(userService.register(request));
    }

    @Operation(summary = "账号登录（返回 Bearer Token）")
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginRequest request) {
        return Result.success(userService.login(request));
    }

    @Operation(summary = "用户登出（jwt加入redis黑名单）")
    @PostMapping("/logout")
    public Result<Void> logout(@RequestHeader(value = "Authorization", required = false) String authorization){
        if (StringUtils.hasText(authorization) && authorization.startsWith("Bearer ")){
            String token = authorization.substring(7).trim();
            userService.logout(token);
        }

        return Result.success();
    }

    @Operation(summary = "获取当前登录用户信息")
    @GetMapping("/me")
    public Result<User> me() {
        User user = userService.getCurrentUser(UserContext.getUserId());
        user.setPasswordHash(null);
        return Result.success(user);
    }

    @Operation(summary = "今日刷题签到打卡（基于 Redis BitMap）")
    @PostMapping("/sign")
    public Result<SignSummaryVO> signToday() {
        return Result.success(userService.signToday(UserContext.getUserId()));
    }

    @Operation(summary = "查询本月连续刷题打卡统计（Redis BITFIELD 位运算）")
    @GetMapping("/sign/summary")
    public Result<SignSummaryVO> getSignSummary() {
        return Result.success(userService.getSignSummary(UserContext.getUserId()));
    }
}
