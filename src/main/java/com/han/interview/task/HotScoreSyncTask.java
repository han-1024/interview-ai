package com.han.interview.task;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.han.interview.common.RedisConstants;
import com.han.interview.mapper.QuestionMapper;
import com.han.interview.model.entity.Question;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
public class HotScoreSyncTask {
    private static final Logger log = LoggerFactory.getLogger(HotScoreSyncTask.class);
    private final StringRedisTemplate stringRedisTemplate;
    private final QuestionMapper questionMapper;


    public HotScoreSyncTask(StringRedisTemplate stringRedisTemplate, QuestionMapper questionMapper) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.questionMapper = questionMapper;
    }

    @Scheduled(fixedRate = 30_000)
    public void syncHotScoreToDb() {
        Set<ZSetOperations.TypedTuple<String>> tuples =
                stringRedisTemplate.opsForZSet()
                        .rangeWithScores(RedisConstants.HOT_QUESTION_ZSET_KEY, 0, -1);
        if (tuples == null || tuples.isEmpty()) {
            return;
        }
        int count = 0;
        for (ZSetOperations.TypedTuple<String> tuple : tuples) {
            String idStr = tuple.getValue();
            Double score = tuple.getScore();
            if (idStr == null || score == null) {
                continue;
            }
            questionMapper.update(
                    null,
                    new LambdaUpdateWrapper<Question>()
                            .eq(Question::getId ,Long.valueOf(idStr))
                            .set(Question::getViewCount,score.longValue())
            );
            count++;
        }
        log.info("定时任务执行完毕：已将 {} 道题目的实时热度同步回 MySQL", count);

    }

}
