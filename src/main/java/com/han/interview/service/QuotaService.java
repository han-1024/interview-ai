package com.han.interview.service;

public interface QuotaService {

    /**
     * 原子校验接口防刷限流并扣减当日 AI 模拟面试免费额度
     *
     * @param userId   用户ID
     * @param maxQuota 当日额度上限
     * @return 扣减后今日剩余可用次数
     */
    long checkAndDeductQuota(Long userId, int maxQuota);
}
