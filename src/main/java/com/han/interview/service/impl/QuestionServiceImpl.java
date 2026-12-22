package com.han.interview.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.han.interview.common.ErrorCode;
import com.han.interview.common.RedisConstants;
import com.han.interview.common.exception.BusinessException;
import com.han.interview.mapper.QuestionBankMapper;
import com.han.interview.mapper.QuestionMapper;
import com.han.interview.mapper.UserMapper;
import com.han.interview.model.dto.QuestionSaveRequest;
import com.han.interview.model.entity.Question;
import com.han.interview.model.entity.QuestionBank;
import com.han.interview.model.entity.User;
import com.han.interview.model.vo.QuestionVO;
import com.han.interview.service.QuestionService;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class QuestionServiceImpl implements QuestionService {

    private final QuestionBankMapper questionBankMapper;
    private final QuestionMapper questionMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final RedissonClient redissonClient;
    private final ObjectMapper objectMapper;
    private final UserMapper userMapper;


    public QuestionServiceImpl(
            QuestionBankMapper questionBankMapper,
            QuestionMapper questionMapper,
            StringRedisTemplate stringRedisTemplate,
            RedissonClient redissonClient,
            ObjectMapper objectMapper,
            UserMapper userMapper) {
        this.questionBankMapper = questionBankMapper;
        this.questionMapper = questionMapper;
        this.stringRedisTemplate = stringRedisTemplate;
        this.redissonClient = redissonClient;
        this.objectMapper = objectMapper;
        this.userMapper = userMapper;

    }

    @Override
    public List<QuestionBank> listBanks() {
        return questionBankMapper.selectList(new LambdaQueryWrapper<QuestionBank>()
                .orderByAsc(QuestionBank::getId));
    }

    @Override
    public Page<QuestionVO> pageQuestions(Long bankId, Integer difficulty, long current, long size) {
        Page<Question> page = questionMapper.selectPage(
                new Page<>(current, Math.min(size, 50)),
                new LambdaQueryWrapper<Question>()
                        .eq(bankId != null, Question::getBankId, bankId)
                        .eq(difficulty != null, Question::getDifficulty, difficulty)
                        .orderByDesc(Question::getViewCount)
        );
        Page<QuestionVO> voPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        voPage.setRecords(page.getRecords().stream().map(QuestionVO::fromEntity).toList());
        return voPage;
    }

    /**
     * 题目详情查询：落地缓存穿透（空值短TTL）+ 缓存击穿（Redisson 分布式锁双检）+ 缓存雪崩（随机TTL抖动）+ ZSet 热度自增
     */
    @Override
    public QuestionVO getQuestionDetail(Long questionId) {
        String cacheKey = RedisConstants.QUESTION_DETAIL_KEY + questionId;
        String cached = stringRedisTemplate.opsForValue().get(cacheKey);

        if (StringUtils.hasText(cached)) {
            if (RedisConstants.CACHE_NULL_VALUE.equals(cached)) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "题目不存在");
            }
            incrementHotScore(questionId);
            return deserializeQuestion(cached);
        }

        // 缓存未命中，使用 Redisson 互斥锁防止热点题目过期瞬间大量请求击穿 MySQL
        RLock lock = redissonClient.getLock(RedisConstants.LOCK_QUESTION_KEY + questionId);
        lock.lock();
        try {
            // Double-Check 双重检查
            String secondCheck = stringRedisTemplate.opsForValue().get(cacheKey);
            if (StringUtils.hasText(secondCheck)) {
                if (RedisConstants.CACHE_NULL_VALUE.equals(secondCheck)) {
                    throw new BusinessException(ErrorCode.NOT_FOUND, "题目不存在");
                }
                incrementHotScore(questionId);
                return deserializeQuestion(secondCheck);
            }

            Question question = questionMapper.selectById(questionId);
            if (question == null) {
                // 缓存空值，防止恶意遍历不存在的 ID 穿透数据库
                stringRedisTemplate.opsForValue().set(
                        cacheKey,
                        RedisConstants.CACHE_NULL_VALUE,
                        RedisConstants.CACHE_NULL_TTL_MINUTES,
                        TimeUnit.MINUTES
                );
                throw new BusinessException(ErrorCode.NOT_FOUND, "题目不存在");
            }

            QuestionVO vo = QuestionVO.fromEntity(question);
            // 基础过期时间 + 1~5 分钟随机抖动，防止大批题目同时失效引发缓存雪崩
            long ttlWithJitter = RedisConstants.QUESTION_DETAIL_TTL_MINUTES + ThreadLocalRandom.current().nextInt(1, 6);
            stringRedisTemplate.opsForValue().set(cacheKey, serializeQuestion(vo), ttlWithJitter, TimeUnit.MINUTES);

            incrementHotScore(questionId);
            return vo;
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    @Override
    public List<QuestionVO> listHotQuestions(int topN) {
        int limit = Math.min(Math.max(topN, 1), 20);
        Set<String> topIds = stringRedisTemplate.opsForZSet()
                .reverseRange(RedisConstants.HOT_QUESTION_ZSET_KEY, 0, limit - 1);
        if (topIds == null || topIds.isEmpty()) {
            // 冷启动兜底：从数据库按浏览量降序取前 N 条并预热到 ZSet
            List<Question> fallback = questionMapper.selectList(new LambdaQueryWrapper<Question>()
                    .orderByDesc(Question::getViewCount)
                    .last("LIMIT " + limit));
            for (Question q : fallback) {
                stringRedisTemplate.opsForZSet().add(
                        RedisConstants.HOT_QUESTION_ZSET_KEY,
                        String.valueOf(q.getId()),
                        q.getViewCount() == null ? 1.0 : q.getViewCount().doubleValue()
                );
            }
            return fallback.stream().map(QuestionVO::fromEntity).toList();
        }

        List<Long> ids = topIds.stream().map(Long::valueOf).toList();
        Map<Long, Question> questionMap = questionMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Question::getId, Function.identity()));

        // 严格保持 Redis ZSet 热度倒序排列返回
        List<QuestionVO> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            Question q = questionMap.get(id);
            if (q != null) {
                ordered.add(QuestionVO.fromEntity(q));
            }
        }
        return Collections.unmodifiableList(ordered);
    }

    @Override
    public boolean toggleFavorite(long userid,long questionId) {
        //根据ID查询题目
        Question question = questionMapper.selectById(questionId);
       if (question == null) {
           throw new BusinessException(ErrorCode.NOT_FOUND,"题目不存在");
       }
       String key=RedisConstants.QUESTION_FAVORITE_KEY+userid;
       String member=String.valueOf(questionId);
        Long add = stringRedisTemplate.opsForSet().add(key,member);
       if (add!=null && add>0){
              //已经收藏过了，取消收
               return true;
       }
       stringRedisTemplate.opsForSet().remove(key,member);
       return false;


    }

    @Override
    public Boolean checkFavorite(Long userId, long questionId) {
        String key=RedisConstants.QUESTION_FAVORITE_KEY+userId;
        String member=String.valueOf(questionId);
        Boolean isIn = stringRedisTemplate.opsForSet().isMember(key, member);
       return Boolean.TRUE.equals(isIn);
    }

    @Override
    public List<QuestionVO> listMyFavorites(Long userId) {
        String key=RedisConstants.QUESTION_FAVORITE_KEY+userId;
        Set<String> members = stringRedisTemplate.opsForSet().members(key);
        if (members == null || members.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> ids = members.stream()
                .map(Long::valueOf)
                .toList();

        return questionMapper.selectBatchIds(ids).stream()
                .map(QuestionVO::fromEntity)
                .toList();
    }

    @Override
    public Long addQuestionRequest(long userId,QuestionSaveRequest request) {
        checkAdmin(userId);
        if(questionBankMapper.selectById(request.bankId())==null){
            throw new BusinessException(ErrorCode.NOT_FOUND,"题库不存在");
        }
        Question question=new Question();
        question.setBankId(request.bankId());
        question.setTitle(request.title());
        question.setContent(request.content());
        question.setStandardAnswer(request.standardAnswer());
        question.setDifficulty(request.difficulty()==null?2:request.difficulty());
        question.setTags(request.tags());
        question.setViewCount(0L);
        questionMapper.insert(question);

        return question.getId();
    }

    @Override
    public void updateQuestionRequest(Long userId,Long id, QuestionSaveRequest request) {
        checkAdmin(userId);
        Question question = questionMapper.selectById(id);
        if (question == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "题目不存在");
        }
        question.setBankId(request.bankId());
        question.setTitle(request.title());
        question.setContent(request.content());
        question.setStandardAnswer(request.standardAnswer());
        if (request.difficulty()!=null) {
            question.setDifficulty( request.difficulty());
        }
        question.setTags(request.tags());
        questionMapper.updateById(question);
        //主动删除缓存
         stringRedisTemplate.delete(RedisConstants.QUESTION_DETAIL_KEY+id);

    }

    private void checkAdmin(long userId) {
        User user = userMapper.selectById(userId);
        if (user == null || !"ADMIN".equals(user.getRole()) ) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权限操作");
        }
    }

    private void incrementHotScore(Long questionId) {
        stringRedisTemplate.opsForZSet().incrementScore(
                RedisConstants.HOT_QUESTION_ZSET_KEY,
                String.valueOf(questionId),
                1.0
        );
    }

    private String serializeQuestion(QuestionVO vo) {
        try {
            return objectMapper.writeValueAsString(vo);
        } catch (JsonProcessingException e) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "题目缓存序列化失败");
        }
    }

    private QuestionVO deserializeQuestion(String json) {
        try {
            return objectMapper.readValue(json, QuestionVO.class);
        } catch (JsonProcessingException e) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "题目缓存反序列化失败");
        }
    }
}
