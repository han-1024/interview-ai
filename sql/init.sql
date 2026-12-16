CREATE DATABASE IF NOT EXISTS `interview_ai` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `interview_ai`;

-- 1. 用户表
CREATE TABLE IF NOT EXISTS `sys_user` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `username` VARCHAR(64) NOT NULL COMMENT '登录账号',
    `password_hash` VARCHAR(128) NOT NULL COMMENT '密码摘要(BCrypt)',
    `nickname` VARCHAR(64) NOT NULL COMMENT '昵称',
    `role` VARCHAR(32) NOT NULL DEFAULT 'USER' COMMENT '角色: USER / ADMIN',
    `daily_ai_quota` INT NOT NULL DEFAULT 5 COMMENT '每日免费AI模拟面试次数上限',
    `target_job` VARCHAR(64) DEFAULT 'Java后端实习生' COMMENT '目标岗位',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `is_deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除: 0-未删 1-已删',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- 2. 题库分类表
CREATE TABLE IF NOT EXISTS `question_bank` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `title` VARCHAR(128) NOT NULL COMMENT '题库名称',
    `category` VARCHAR(64) NOT NULL COMMENT '技术方向(Java/MySQL/Redis/JUC/AI)',
    `description` VARCHAR(512) DEFAULT NULL COMMENT '题库简介',
    `question_count` INT NOT NULL DEFAULT 0 COMMENT '题目数量',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `is_deleted` TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_category` (`category`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='题库分类表';

-- 3. 面试题目表（同时作为 v2.0 RAG 知识库标准答案源）
CREATE TABLE IF NOT EXISTS `question` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `bank_id` BIGINT NOT NULL COMMENT '所属题库ID',
    `title` VARCHAR(256) NOT NULL COMMENT '面试题干',
    `content` TEXT COMMENT '题目背景或追问提示',
    `standard_answer` MEDIUMTEXT NOT NULL COMMENT '标准参考解析（v2.0 切片向量化的数据源）',
    `difficulty` TINYINT NOT NULL DEFAULT 2 COMMENT '难度: 1-简单 2-中等 3-困难',
    `tags` VARCHAR(256) DEFAULT NULL COMMENT '标签(逗号分隔, 如: 缓存击穿,分布式锁)',
    `view_count` BIGINT NOT NULL DEFAULT 0 COMMENT '浏览次数',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `is_deleted` TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_bank_difficulty` (`bank_id`, `difficulty`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='面试题目表';

-- 4. AI 模拟面试会话表（v1.0 配额记录 + v2.0 多轮面试 + v3.0 MQ异步评估报告）
CREATE TABLE IF NOT EXISTS `interview_session` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '会话ID',
    `user_id` BIGINT NOT NULL COMMENT '用户ID',
    `topic` VARCHAR(128) NOT NULL COMMENT '面试专场主题(如: Redis高并发专场)',
    `difficulty` TINYINT NOT NULL DEFAULT 2 COMMENT '难度等级',
    `status` VARCHAR(32) NOT NULL DEFAULT 'IN_PROGRESS' COMMENT '状态: IN_PROGRESS / EVALUATING / COMPLETED',
    `total_score` INT DEFAULT NULL COMMENT '综合得分(0-100, v2.0 Structured Output生成)',
    `evaluation_json` JSON DEFAULT NULL COMMENT '多维能力雷达与改进建议JSON(v2.0/v3.0写入)',
    `token_used` INT NOT NULL DEFAULT 0 COMMENT '累计消耗Token数(v3.0可观测统计)',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_user_time` (`user_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI模拟面试会话表';

-- 5. AI 模拟面试对话明细表（v2.0 多轮追问持久化）
CREATE TABLE IF NOT EXISTS `interview_message` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '消息ID',
    `session_id` BIGINT NOT NULL COMMENT '所属会话ID',
    `role` VARCHAR(32) NOT NULL COMMENT '角色: SYSTEM / ASSISTANT / USER',
    `content` TEXT NOT NULL COMMENT '消息内容',
    `latency_ms` INT DEFAULT NULL COMMENT '模型响应耗时毫秒(v3.0统计)',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_session_id` (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI面试对话明细表';

-- =========================
-- 初始化种子数据（方便直接启动联调）
-- =========================
INSERT INTO `question_bank` (`id`, `title`, `category`, `description`, `question_count`) VALUES
(1, 'Redis 高并发与缓存实战必问', 'Redis', '覆盖缓存穿透/击穿/雪崩、Lua原子脚本、分布式锁与持久化核心高频题', 3),
(2, 'MySQL 索引、事务与锁深水区', 'MySQL', '覆盖 B+树聚簇索引、MVCC 版本链、间隙锁与慢 SQL 调优实战', 2),
(3, 'Spring Boot 3 与现代 Java 并发', 'Java', '覆盖自动装配原理、Bean 生命周期、线程池参数与 JDK 21+ 虚拟线程', 2);

INSERT INTO `question` (`id`, `bank_id`, `title`, `content`, `standard_answer`, `difficulty`, `tags`, `view_count`) VALUES
(101, 1, '什么是缓存穿透、缓存击穿和缓存雪崩？你在项目中是如何解决的？',
 '面试官常结合高并发查询场景追问空值缓存与布隆过滤器的取舍。',
 '1. 缓存穿透：查询根本不存在的数据，请求直达DB。解决：缓存空对象（设置短TTL）或布隆过滤器拦截。\n2. 缓存击穿：单个热点Key突然过期，大量并发同时打穿到DB。解决：互斥锁（SETNX/Redisson）重建缓存，或逻辑过期异步刷新。\n3. 缓存雪崩：大量Key同一时间集体过期或Redis宕机。解决：TTL添加随机抖动值、搭建哨兵/集群高可用、配合Sentinel多级限流降级。',
 2, 'Redis,缓存三兄弟,高并发', 128),
(102, 1, '为什么要用 Redis + Lua 脚本扣减配额或秒杀库存？只用先 GET 再 DECR 会有什么问题？',
 '重点考察“检查并扣减（Check-Then-Act）”的并发竞态条件与 Redis 单线程原子执行机制。',
 '如果应用层先 GET 判断余额大于0再发 DECR，高并发下多个线程会同时读到剩余1次，导致超扣（超卖）。将“判断配额是否充足 + 扣减配额 + 设置当日过期时间”封装进同一个 Lua 脚本，Redis 会将其作为单个原子命令串行执行，中间不会插入其他客户端命令，无需加重量级锁即可实现高性能防超扣。',
 2, 'Redis,Lua,原子性,防超卖', 256),
(103, 1, 'Redisson 分布式锁的看门狗（WatchDog）机制是如何工作的？',
 '追问业务还没执行完锁过期了怎么办，以及主从切换锁丢失问题。',
 '当未显式指定 leaseTime 时，Redisson 默认加锁 30 秒，并启动后台定时任务每隔 10 秒（internalLockLeaseTime / 3）检查当前线程是否仍持有锁；若持有则通过 Lua 脚本将过期时间重置回 30 秒，防止长耗时业务未执行完锁提前释放。进程宕机时定时任务自然停止，30 秒后自动过期防死锁。',
 3, 'Redis,Redisson,分布式锁', 195),
(104, 2, 'InnoDB 为什么选择 B+ 树而不是红黑树或 Hash 作为索引结构？',
 '从磁盘 IO 次数、页大小（16KB）与范围查询三个维度回答。',
 '1. 相比红黑树：B+树是多路平衡查找树，非叶子节点只存键值和指针不存行数据，单页(16KB)可容纳上千个指针，3层即可支撑千万级数据，大幅减少磁盘随机IO次数。\n2. 相比Hash索引：B+树叶子节点通过双向链表顺序连接，天然支持范围查询（BETWEEN/>/<）与 ORDER BY 排序，而 Hash 只支持等值查询。',
 2, 'MySQL,索引,B+树', 310),
(105, 2, '可重复读（RR）隔离级别下，MySQL 是如何通过 MVCC 和锁解决幻读的？',
 '区分快照读（普通 SELECT）与当前读（SELECT ... FOR UPDATE / UPDATE）。',
 '1. 快照读场景：通过 MVCC（隐藏事务ID列 + Undo Log 版本链 + ReadView 复用第一次生成的视图）保证同一事务内多次普通 SELECT 不会读到其他事务新插入提交的行。\n2. 当前读场景：通过 Next-Key Lock（记录锁 + 间隙锁 Gap Lock）锁住索引记录及其前后的间隙，阻止其他事务在范围内插入新记录。注意若同一事务先快照读再对新行执行 UPDATE，仍可能触发特殊幻读现象。',
 3, 'MySQL,MVCC,事务隔离,幻读', 175),
(106, 3, '线程池的 7 个核心参数是什么？当提交一个新任务时执行流程是怎样的？',
 '结合业务类型（CPU密集 vs IO密集 / 大模型调用）谈参数设置。',
 '7大参数：corePoolSize、maximumPoolSize、keepAliveTime、unit、workQueue、threadFactory、handler(拒绝策略)。\n提交流程：线程数 < corePoolSize 时创建核心线程 -> 核心线程满则入阻塞队列 workQueue -> 队列满且线程数 < maximumPoolSize 时创建非核心救急线程 -> 队列和最大线程均满则触发拒绝策略（如 CallerRunsPolicy / AbortPolicy）。',
 2, 'JUC,线程池,并发编程', 420),
(107, 3, 'JDK 21+ 虚拟线程（Virtual Threads）相比传统平台线程池有什么优势？为什么特别适合 AI 应用后端？',
 '结合高并发、高延迟 IO 阻塞（如调用 DeepSeek/OpenAI 接口动辄数秒）回答。',
 '传统平台线程 1:1 绑定操作系统内核线程，栈内存约 1MB，单机几千个并发阻塞就会耗尽线程资源。虚拟线程由 JVM 调度在少量载体线程（Carrier Threads）上，内存开销仅 KB 级，遇到网络 IO 阻塞时自动卸载（Unmount）让出载体线程。AI 应用调用大模型接口往往阻塞等待 2~15 秒，启用虚拟线程可用极简的同步代码轻松支撑上万并发流式会话。注意避免在 synchronized 块内做阻塞 IO 以防早期版本的载体线程固定（Pinning）。',
 2, 'JDK21,虚拟线程,SpringAI', 215);
