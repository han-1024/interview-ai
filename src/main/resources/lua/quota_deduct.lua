-- Redis + Lua 原子执行：接口防刷限流 + 每日免费 AI 模拟面试配额扣减
-- KEYS[1]: 接口短期防刷限流 Key, 例如 interview:rate:uid:1001
-- KEYS[2]: 用户当日已用配额 Key, 例如 interview:quota:20261204:uid:1001
-- ARGV[1]: 短期防刷窗口秒数 (例如 10 秒内最多发起 1 次创建会话)
-- ARGV[2]: 每日最大免费次数上限 (例如 5 次)
-- ARGV[3]: 当日配额 Key 剩余过期秒数 (例如 86400)
-- 返回值:
--   -1: 触发高频防刷限流（操作太频繁）
--   -2: 今日免费 AI 模拟面试额度已用尽
--  >=0: 扣减成功，返回今日剩余可用次数

-- 1. 短期防刷检查（防止连点或脚本恶意并发刷爆大模型 Token）
if redis.call('EXISTS', KEYS[1]) == 1 then
    return -1
end

-- 2. 读取今日已使用次数
local used = tonumber(redis.call('GET', KEYS[2]) or '0')
local maxQuota = tonumber(ARGV[2])

if used >= maxQuota then
    return -2
end

-- 3. 原子写入防刷锁 & 递增今日已用次数
redis.call('SET', KEYS[1], '1', 'EX', tonumber(ARGV[1]))
local currentUsed = redis.call('INCR', KEYS[2])
if currentUsed == 1 then
    redis.call('EXPIRE', KEYS[2], tonumber(ARGV[3]))
end

return maxQuota - currentUsed
