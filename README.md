# Interview-AI · AI 智能刷题与模拟面试平台

面向 **Spring Boot 3 + Redis 高并发底座 + Spring AI 工程化** 的分阶段实战项目。

---

## 一、项目目录结构

```text
interview-ai/
├── docker-compose.yml               # 一键启动 MySQL 8 + Redis 7 (+ v2.0 PgVector 向量库)
├── sql/init.sql                     # 建表脚本 + 7 道精选 Redis/MySQL/JUC/虚拟线程种子题
├── src/main/resources/
│   ├── application.yml              # 开启 JDK 虚拟线程、MyBatis-Plus 逻辑删除、Knife4j 配置
│   └── lua/quota_deduct.lua         # Redis + Lua 原子防刷限流与每日 AI 面试免费额度扣减
└── src/main/java/com/han/interview/
    ├── common/                      # Result<T>(Record)、ErrorCode、RedisConstants、全局异常处理
    ├── config/                      # JWT 登录态拦截器、MyBatis-Plus 分页插件、跨域配置
    ├── controller/                  # 用户打卡、题库热榜、AI 模拟面试(含 SSE 流式推送示例)
    ├── service/                     # 核心业务逻辑（防穿透/击穿/雪崩、BitMap、ZSet、Lua 配额）
    ├── mapper/                      # MyBatis-Plus Mapper
    └── model/                       # Entity / DTO(Record) / VO(Record)
```

---

## 二、本地 3 分钟快速跑通（v1.0）

### 1. 启动数据库与缓存
- **方式 A（使用 Docker Compose，推荐学完 3.5h Docker 后使用）**：
  ```bash
  docker compose up -d
  ```
  > 容器首次启动会自动执行 `sql/init.sql` 完成建库、建表与种子数据写入。

- **方式 B（使用你本机已装的 MySQL 与 Redis）**：
  1. 在本机 MySQL 执行 `sql/init.sql`；
  2. 确保本机 Redis 在 `6379` 端口运行；
  3. 若本机 MySQL 密码不是 `root`，启动时传入环境变量 `MYSQL_PWD=你的密码` 或修改 `application.yml`。

### 2. 启动后端服务
用 IntelliJ IDEA 打开 `interview-ai` 目录，直接运行 `InterviewAiApplication`，或在终端执行：
```bash
mvn spring-boot:run
```

### 3. 打开在线接口文档联调
浏览器访问：**http://localhost:8080/doc.html**
1. 先调用 **`02-面试题库与热榜模块`** 下的 `/api/question/banks`、`/api/question/detail/101`、`/api/question/hot`（无需登录即可体验缓存双检锁与 ZSet 热榜递增）；
2. 调用 `/api/user/register` 与 `/api/user/login` 获取 `token`；
3. 在 Knife4j 全局参数或请求头填入 `Authorization: Bearer <你的token>`，测试 `/api/user/sign`（BitMap 签到）与 `/api/interview/start`（Lua 原子扣减 AI 面试额度）。

---

## 二（附）、一键部署到 Azure 香港服务器（`ubuntu-learn` · 2C4G）

项目已内置多阶段构建 `Dockerfile` 与针对 4G 内存调优、仅回环暴露数据库的 `docker-compose.prod.yml`（服务器上甚至无需手动装 JDK 与 Maven）：

```bash
# 1. 把项目推送到你的 GitHub 私有/公开仓库后，SSH 登录到香港服务器拉取代码
git clone <你的仓库地址> interview-ai
cd interview-ai

# 2. 生成环境变量文件并修改为你自己的强密码
cp .env.example .env
nano .env

# 3. 一条命令后台编译镜像并拉起 MySQL 8 + Redis 7 + Spring Boot 后端
docker compose -f docker-compose.prod.yml up -d --build
```
- 部署完成后直接访问：`http://20.205.11.226:8080/doc.html`
- **本地 IDEA 安全直连云端 MySQL / Redis**：在 IDEA Database 面板新建连接 $\rightarrow$ 切到 `SSH/SSL` 页签勾选 **Use SSH tunnel**（填入 `20.205.11.226:22` 与你的 Ubuntu 登录密钥/密码），再回到 `General` 页签填 `Host: 127.0.0.1`、`Port: 3306` 与 `.env` 中的密码即可安全直连，无需在公网暴露 3306/6379。

---

## 三、接下来五个月的练习与扩展任务单

### 阶段 1：12 月（巩固 v1.0，自己亲手写 3 个扩展功能）
为了确保代码真正变成你自己的，建议在当前 v1.0 骨架上自己动手加以下功能：
- [ ] **题目收藏与错题本（Redis Set）**：参考黑马点评关注/点赞，用 `SADD / SREM / SISMEMBER` 实现题目收藏与取消收藏；
- [ ] **后台新增/修改题目时的缓存一致性（Cache-Aside）**：新增管理员接口修改标准答案后，先更新数据库、再删除 `interview:question:detail:{id}` 缓存；
- [ ] **刷题浏览量定时同步落库（Spring `@Scheduled`）**：把 Redis ZSet 里的实时热度定期批量写回 MySQL `question.view_count`。

### 阶段 2：寒假前 2 周（升级 v2.0 · 接入 Spring AI + RAG + MCP）
学完《Spring AI + DeepSeek》与《MCP》后：
- [ ] 取消 `pom.xml` 中 `spring-ai` 的注释，配置 DeepSeek API Key；
- [ ] 启动向量库：`docker compose --profile ai up -d`，将 `question.standard_answer` 切片写入 `PgVector`；
- [ ] 改造 `InterviewController#streamChat`：用 `ChatClient` + `QuestionAnswerAdvisor`（RAG）替换演示流，结合 Redis 存储多轮面试上下文；
- [ ] 定义 `InterviewEvaluationRecord`（JDK `record`），面试结束时让大模型输出结构化的五维能力评分写入 `interview_session.evaluation_json`。

### 阶段 3：寒假后 4 周（升级 v3.0 · 接入 RocketMQ + JUC + 压测）
学完《JUC》、《RocketMQ》与《JVM》后：
- [ ] **RocketMQ 异步解耦**：用户点击“结束面试”后立即返回，发送 MQ 消息在后台异步调用大模型生成深度复盘与错题推荐单（做好消费幂等性）；
- [ ] **CompletableFuture 并行组装**：个人主页同时并行查询“用户信息 + 本月打卡统计 + 历史面试均分 + 推荐热题”，将串行耗时压缩至最慢单接口耗时；
- [ ] **JMeter 压测对比**：用本机 JMeter 压测 `/api/question/detail/101` 与 `/api/interview/start`，验证高并发下零超扣并记录 QPS / TP99 写进简历。
