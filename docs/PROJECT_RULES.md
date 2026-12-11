# 项目实施规则

## 1. 规则优先级与目标

本文件是《个性化旅游行程规划助手》的详细实施契约。当前锁定需求 > 本文件与 `AGENTS.md` > 历史研究文档。任何变更必须由用户明确批准，不允许 Agent 自行扩大范围。

目标是交付一个传统 SSM 业务可独立运行、AI 规划可确定性验证、局部修改可回滚、预订必须人工确认、效果可量化复现的单体 Web 系统。

## 2. 技术栈冻结

| 层 | 锁定方案 |
|---|---|
| 运行时 | Java 21 |
| 后端 | Spring Boot 3.5.x、Jackson 2、Spring MVC |
| ORM | MyBatis-Plus `mybatis-plus-spring-boot3-starter` |
| 数据与中间件 | MySQL 8、Redis、Redisson |
| 认证 | Sa-Token，服务端登录态为唯一身份来源 |
| AI | LangChain4j 1.20.x，OpenAI 兼容协议 |
| 前端 | Vue 3、Element Plus、高德地图 JS API 2.0 |
| 部署 | Docker Compose + Nginx，单体内网 |

禁止引入 Spring AI、Spring AI Alibaba、Spring Boot 4、Jackson 3、Spring Cloud、K8s、Seata、Milvus、多智能体框架。不得用真实支付、OTA/GDS、社区内容或重型 RAG 替代既定范围。

## 3. 模型配置与路由

- 所有模型仅通过 OpenAI 兼容协议访问，禁止把 BaseURL、API Key 或模型 ID 写死在 Java 代码中。
- 主力复杂规划：`PLANNER_MODEL_ID` 默认建议 `deepseek-flash`；备用模型使用独立环境变量配置 `qwen-plus`。
- 轻量意图、JSON 修复和局部 Patch：`LIGHTWEIGHT_MODEL_ID` 可配置 `GLM-4.7-Flash`，备选 `qwen-flash`。
- 每套供应商使用独立的 BaseURL 与 API Key 环境变量；未配置时不得伪造 AI 成功结果。
- DeepSeek 思考模式必须开启 `.returnThinking(true)` 与 `.sendThinking(true)`，确保后续消息携带 `reasoning_content`。

## 4. 数据与工具边界

### 4.1 只允许七张表

`sys_user`、`poi_item`、`itinerary_plan`、`itinerary_item`、`itinerary_revision`、`booking_order`、`agent_trace_log`。

用户画像、偏好、版本快照、草稿订单、审计信息均存入上述既有表。任何新实体先检查能否复用现有表；不能为了图方便增加字典表、消息表、订单明细表或 Prompt 表。

### 4.2 只允许六个原子工具

| 工具 | 唯一职责 | 关键约束 |
|---|---|---|
| `queryWeatherForecast` | 查询高德天气 | 不落库、不跨请求缓存，限流，异常不影响库存链路 |
| `searchVerifiedPois` | 查询本地已核验 POI | 只查 MySQL，最多 15 条，只返回核心字段 |
| `calculateTransitMatrix` | 查询高德路径矩阵 | 请求内批量/去重/QPS≤3；WALK/TRANSIT/DRIVE 分开；高德优先用驾车，公交单独查询，禁止用公交冒充步行 |
| `verifyItineraryConstraints` | Java 五重确定性核验 | 返回 violations、总费用和优化顺序，不信任 LLM 算术 |
| `patchItineraryItems` | 对目标日程做原子局部修改 | `planId + expectedVersion + targetDay + 原子操作`，复用校验器并生成快照 |
| `createDraftBooking` | 创建待确认预订草稿 | 不扣库存，只返回短时效草稿令牌与订单摘要 |

工具必须调用受权限与事务管理的 Service，禁止拼接 SQL、直接操作 Mapper 写库或接收 `userId`。`agent_trace_log` 只记录脱敏摘要、工具名、状态、延迟和 Token 等审计元数据，不保存高德响应。

## 5. 八条工程红线实施细则

### 5.1 高德 3.5 合规

- 天气、路径、POI 外部响应仅存在于当前请求内存，禁止写 MySQL、Redis 或文件缓存。
- 只允许当前请求内去重和后端 QPS≤3 令牌桶；Redis 可用于通用业务互斥、延迟队列和限流状态，但不得用于高德结果缓存。
- 本地 `poi_item` 仅由精选 3 城约 120 条清洗种子 SQL 初始化，坐标统一 GCJ-02；禁止爬取高德 POI 建库。
- 外部路径结果只参与本次计算，行程仅持久化业务所需的时间/成本快照，不保存外部原始响应。

### 5.2 封闭世界与 Java 五重核验

1. 所有 `itinerary_item.poi_id` 必须存在且属于目标城市，禁止接受模型临时编造的 POI。
2. 使用 `BigDecimal` 计算费用，统一乘人数、多日累计和排序规则；禁止先用 `double` 汇总。
3. 校验 `closed_weekday`、`open_time_json`、`start_time/end_time` 和游览时长。
4. 同一 POI 跨日不得重复；相邻节点必须有交通时间及额外 15 分钟缓冲。
5. 使用真实路径矩阵配合 2-Opt 检查明显折返；校验器和测试夹具不得依赖模型输出正确性。

任何硬约束失败都不得静默落库。可将结构化错误回灌模型修复，超过轮次或仍不合法时失败或透明降级。

### 5.3 服务端身份与资源归属

- `@Tool` 参数不得出现 `userId`；Controller/Service 从 Sa-Token 当前登录态取得用户。
- `planId`、草稿令牌、`orderNo` 都需做归属校验；角色隔离和资源隔离均由服务端执行。
- 工具不得仅因模型声称“用户已同意”就跳过验证。

### 5.4 HITL 与订单状态机

- `createDraftBooking` 仅创建 `DRAFT` 订单/草稿和令牌摘要，不扣库存。
- 独立确认 REST 接口重新校验登录用户、POI、数量、使用日期、行程归属、草稿状态和有效期。
- 状态流转：`DRAFT → PENDING_PAY → PAID → SIM_VERIFIED`；另支持 `CANCELLED`、`REFUNDED`、`CLOSED_TIMEOUT`。
- 扣库存使用：`UPDATE poi_item SET stock_quota = stock_quota - #{qty}, version = version + 1 WHERE id = #{poiId} AND stock_quota >= #{qty}`；影响行数必须为 1。
- 15 分钟未支付使用 Redisson `RDelayedQueue` 投递 `orderNo`，消费时以 `WHERE order_no = #{orderNo} AND status = 'PENDING_PAY'` 守卫关单；关单和返还库存必须同一事务。
- 低频 `@Scheduled` 扫描过期 `PENDING_PAY` 订单兜底；已支付订单不得被延迟消息或兜底任务关闭。
- 模拟支付幂等，取消/退款不得重复返还库存。

### 5.5 ReAct 防失控与 Token 控制

- 配置 `.maxToolCallingRoundTrips(8)`，并设置幻觉工具名拦截；白名单之外的工具不得执行。
- 最终输出使用严格 JSON Schema；失败只允许受控重试，不能无限修复。
- `searchVerifiedPois` 最多 15 条，每条只含 ID、名称、分类、城市/城区、坐标、价格、营业信息、室内标识、标签和时长等必要字段。
- 多轮上下文优先传当前行程摘要与最近必要信息，禁止无限拼接历史和外部响应。
- 探针必须完成至少一次多轮 Tool Calling，验证 `reasoning_content` 自动回传且无 400。

### 5.6 SSE 流式可靠性

- 使用 TokenStream 回调推送思考摘要、工具状态、校验修复和完成事件。
- `SseEmitter` 超时不少于 180 秒，15 秒发送一次心跳；连接结束、异常和客户端断开时释放资源。
- 后端响应包含 `X-Accel-Buffering: no` 与 `Cache-Control: no-cache`。
- Nginx 对 SSE 路径设置 `proxy_buffering off`、关闭代理缓存并配置合理读取超时；不能用长轮询伪装流式输出。

### 5.7 并发与一致性

- 行程更新必须带 `expectedVersion`，通过条件更新推进 `current_version`；版本冲突返回明确错误。
- 每次成功 Patch 写入 `itinerary_revision` 的完整快照与差异，回滚同样产生新版本，不物理覆盖审计历史。
- 订单、库存和版本相关核心逻辑必须有 JUnit/集成测试，覆盖并发、重复请求、超时竞争和失败回滚。

### 5.8 四层安全与三级降级

四层护栏：

1. 角色与指令边界隔离，将用户文本、模型文本和系统指令分开。
2. 输入归一化、长度限制和 Prompt 注入预检；命中时拒绝或收紧工具权限。
3. 服务端身份、资源归属、写操作和 HITL 强制复核。
4. 输出脱敏，前端对文本/HTML/JSON 做安全转义，审计不记录密钥和敏感原文。

三级降级：

1. 主模型失败时切换备用模型，并记录真实路由。
2. 高德异常时显示“实时数据不可用”；路径可降级为 Haversine 近似并乘以 1.3–1.4 迂回系数，天气不伪造，公交无数据时提示驾车预估。
3. 全部 AI 不可用时切换 `RuleBasedGreedyPlanner`；天气未知时优先室内 POI，硬性预算、闭馆与库存校验继续生效。

`generation_mode` 必须如实记录 `AI_REACT`、`RULE_FALLBACK` 或 `MANUAL`，前端同步展示真实状态。

## 6. Vibe Coding 工作流

1. 每次只选择 `docs/TASKS.md` 的下一个未完成切片。
2. 动工前提交文件清单、实现步骤、测试与回滚计划，等待用户确认。
3. 核心算法先编写正常、边界、异常和并发测试，测试全绿后再接 UI。
4. 每片独立运行、独立验收、独立 `git commit`；不得把多个切片混成一次大提交。
5. 完成后更新 TASKS 的勾选项、验收结果和 commit，并输出恰好 3 行答辩原理说明。
6. 新发现的稳定约束可追加到踩坑记录，但不得擅自改动锁定架构和范围。
7. 每次对话结束固定执行三步：`git add -A`、`git commit -m "<清晰描述本次改动>"`、`git push`；仓库已关联远程，不再执行 `git init` 或 `git remote add`。

## 7. 最低验收标准

- 后端可编译、测试可重复执行，配置不含真实密钥。
- 无 AI 时登录、POI、手动行程、地图、预订仍可运行。
- 所有 AI 行程经过 Java 校验；所有预订经过人工确认；所有写操作经过身份与归属校验。
- SSE 经 Nginx 仍逐事件到达，高德响应无落库或跨请求缓存。
- 36 条 Golden Dataset 和三组消融实验可一键复现，失败案例和降级情况不得隐藏。
