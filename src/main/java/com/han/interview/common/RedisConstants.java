package com.han.interview.common;

/**
 * Redis Key 命名规范常量池（统一业务前缀，便于运维排查与内存分析）
 */
public final class RedisConstants {

    private RedisConstants() {
    }

    /** 题目详情缓存: interview:question:detail:{id} */
    public static final String QUESTION_DETAIL_KEY = "interview:question:detail:";
    public static final long QUESTION_DETAIL_TTL_MINUTES = 30L;
    /** 空值缓存短 TTL（防缓存穿透） */
    public static final long CACHE_NULL_TTL_MINUTES = 2L;
    public static final String CACHE_NULL_VALUE = "__NULL__";

    /** 热点题目重建互斥锁: interview:lock:question:{id} */
    public static final String LOCK_QUESTION_KEY = "interview:lock:question:";

    /** 全站高频热题排行榜 ZSet */
    public static final String HOT_QUESTION_ZSET_KEY = "interview:question:hot:rank";

    /** 用户月度刷题签到 BitMap: interview:sign:{uid}:{yyyyMM} */
    public static final String USER_SIGN_KEY = "interview:sign:";

    /** AI 模拟面试发起短期防刷锁: interview:rate:uid:{uid} */
    public static final String INTERVIEW_RATE_LIMIT_KEY = "interview:rate:uid:";
    public static final long INTERVIEW_RATE_WINDOW_SECONDS = 5L;

    /** 用户每日 AI 面试已用配额: interview:quota:{yyyyMMdd}:uid:{uid} */
    public static final String INTERVIEW_DAILY_QUOTA_KEY = "interview:quota:";

    public static final String JWT_BLACKLIST_KEY = "interview:jwt:blacklist:";


    public static final String QUESTION_FAVORITE_KEY = "interview:question:favorite:uid:";
}
