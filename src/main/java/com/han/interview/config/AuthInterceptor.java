package com.han.interview.config;

import com.han.interview.common.ErrorCode;
import com.han.interview.common.RedisConstants;
import com.han.interview.common.UserContext;
import com.han.interview.common.exception.BusinessException;
import com.han.interview.util.JwtUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 登录态校验拦截器：从 Authorization: Bearer <token> 解析用户身份写入 ThreadLocal
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtils jwtUtils;
    private final StringRedisTemplate stringRedisTemplate;

    public AuthInterceptor(JwtUtils jwtUtils,StringRedisTemplate stringRedisTemplate) {
        this.jwtUtils = jwtUtils;
        this.stringRedisTemplate = stringRedisTemplate;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String authHeader = request.getHeader("Authorization");
        if (!StringUtils.hasText(authHeader) || !authHeader.startsWith("Bearer ")) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        String token = authHeader.substring(7).trim();
        // 检查 token 是否在黑名单中
        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(RedisConstants.JWT_BLACKLIST_KEY + token))){
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "登录凭证已被注销");
        }
        try {
            Long userId = jwtUtils.parseUserId(token);
            UserContext.setUserId(userId);
            return true;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "登录凭证无效或已过期");
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        // 必须在请求结束时清理 ThreadLocal，防止线程池复用导致内存泄漏或串号
        UserContext.clear();
    }
}
