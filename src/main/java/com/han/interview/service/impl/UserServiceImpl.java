package com.han.interview.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.han.interview.common.ErrorCode;
import com.han.interview.common.RedisConstants;
import com.han.interview.common.exception.BusinessException;
import com.han.interview.mapper.UserMapper;
import com.han.interview.model.dto.LoginRequest;
import com.han.interview.model.dto.RegisterRequest;
import com.han.interview.model.entity.User;
import com.han.interview.model.vo.LoginVO;
import com.han.interview.model.vo.SignSummaryVO;
import com.han.interview.service.UserService;
import com.han.interview.util.JwtUtils;
import org.springframework.data.redis.connection.BitFieldSubCommands;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class UserServiceImpl implements UserService {

    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("yyyyMM");

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final StringRedisTemplate stringRedisTemplate;

    public UserServiceImpl(
            UserMapper userMapper,
            PasswordEncoder passwordEncoder,
            JwtUtils jwtUtils,
            StringRedisTemplate stringRedisTemplate) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtils = jwtUtils;
        this.stringRedisTemplate = stringRedisTemplate;
    }

    @Override
    public Long register(RegisterRequest request) {
        Long count = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, request.username()));
        if (count != null && count > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该账号已被注册");
        }
        User user = new User();
        user.setUsername(request.username());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setNickname(request.nickname());
        user.setRole("USER");
        user.setDailyAiQuota(5);
        user.setTargetJob(StringUtils.hasText(request.targetJob()) ? request.targetJob() : "Java后端实习生");
        userMapper.insert(user);
        return user.getId();
    }

    @Override
    public LoginVO login(LoginRequest request) {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, request.username()));
        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "账号或密码错误");
        }
        String token = jwtUtils.generateToken(user.getId(), user.getUsername());
        return new LoginVO(user.getId(), user.getUsername(), user.getNickname(), token);
    }

    @Override
    public User getCurrentUser(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return user;
    }

    @Override
    public SignSummaryVO signToday(Long userId) {
        LocalDate today = LocalDate.now();
        String yearMonth = today.format(MONTH_FMT);
        String key = RedisConstants.USER_SIGN_KEY + userId + ":" + yearMonth;
        int offset = today.getDayOfMonth() - 1;

        stringRedisTemplate.opsForValue().setBit(key, offset, true);
        return getSignSummary(userId);
    }

    @Override
    public SignSummaryVO getSignSummary(Long userId) {
        LocalDate today = LocalDate.now();
        String yearMonth = today.format(MONTH_FMT);
        String key = RedisConstants.USER_SIGN_KEY + userId + ":" + yearMonth;
        int dayOfMonth = today.getDayOfMonth();

        Boolean signedToday = stringRedisTemplate.opsForValue().getBit(key, dayOfMonth - 1);

        // 使用 BITFIELD 一次性取出本月第 1 天到今天的所有签到比特位，通过位运算统计连续刷题打卡天数
        List<Long> result = stringRedisTemplate.opsForValue().bitField(
                key,
                BitFieldSubCommands.create()
                        .get(BitFieldSubCommands.BitFieldType.unsigned(dayOfMonth)).valueAt(0)
        );
        int streak = 0;
        if (result != null && !result.isEmpty() && result.get(0) != null) {
            long bits = result.get(0);
            while ((bits & 1L) == 1L) {
                streak++;
                bits >>>= 1;
            }
        }
        return new SignSummaryVO(yearMonth, streak, Boolean.TRUE.equals(signedToday));
    }

    @Override
    public void logout(String token) {
        if(!StringUtils.hasText(token)){
            return;
        }
        long remainingSeconds = jwtUtils.getRemainingSeconds(token);
        if (remainingSeconds>0){
            stringRedisTemplate.opsForValue().set(
                    RedisConstants.JWT_BLACKLIST_KEY+token,
                    "1",
                    remainingSeconds,
                    TimeUnit.SECONDS
            );
        }

    }
}
