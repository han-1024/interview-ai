package com.han.interview.service.impl;

import com.han.interview.common.ErrorCode;
import com.han.interview.common.RedisConstants;
import com.han.interview.common.exception.BusinessException;
import com.han.interview.service.QuotaService;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 基于 Redis + Lua 脚本的原子配额与防刷限流服务（将黑马点评秒杀防超卖思想迁移至 AI Token 成本防线）
 */
@Service
public class QuotaServiceImpl implements QuotaService {

    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DefaultRedisScript<Long> QUOTA_LUA_SCRIPT;

    static {
        QUOTA_LUA_SCRIPT = new DefaultRedisScript<>();
        QUOTA_LUA_SCRIPT.setLocation(new ClassPathResource("lua/quota_deduct.lua"));
        QUOTA_LUA_SCRIPT.setResultType(Long.class);
    }

    private final StringRedisTemplate stringRedisTemplate;

    public QuotaServiceImpl(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    @Override
    public long checkAndDeductQuota(Long userId, int maxQuota) {
        String today = LocalDate.now().format(DAY_FMT);
        String rateKey = RedisConstants.INTERVIEW_RATE_LIMIT_KEY + userId;
        String quotaKey = RedisConstants.INTERVIEW_DAILY_QUOTA_KEY + today + ":uid:" + userId;

        // 计算距离次日零点的精确剩余秒数，确保每日零点配额自动重置
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime nextMidnight = LocalDate.now().plusDays(1).atStartOfDay();
        long secondsUntilMidnight = Math.max(60L, Duration.between(now, nextMidnight).getSeconds());

        Long result = stringRedisTemplate.execute(
                QUOTA_LUA_SCRIPT,
                List.of(rateKey, quotaKey),
                String.valueOf(RedisConstants.INTERVIEW_RATE_WINDOW_SECONDS),
                String.valueOf(maxQuota),
                String.valueOf(secondsUntilMidnight)
        );

        if (result == null) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "配额校验脚本执行异常");
        }
        if (result == -1L) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "发起模拟面试过于频繁，请 5 秒后再试");
        }
        if (result == -2L) {
            throw new BusinessException(ErrorCode.QUOTA_EXHAUSTED);
        }
        return result;
    }
}
