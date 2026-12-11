# 个性化旅游行程规划助手：项目宪法

本文件是所有编码 Agent 的常驻约束。详细规范见 `docs/PROJECT_RULES.md`，进度只认 `docs/TASKS.md`。

## 开工前必读

1. 阅读本文件、`docs/PROJECT_RULES.md` 和 `docs/TASKS.md`。
2. 找到当前唯一未完成的 Slice，核对历史方案；历史方案与本文件冲突时，以本文件为准。
3. 先输出实施计划，列出新建/修改文件、测试方法和回滚点，等待用户明确确认后才能改代码。

## 锁定技术栈

- Java 21 + Spring Boot 3.5.x + Jackson 2 + MyBatis-Plus `mybatis-plus-spring-boot3-starter`。
- MySQL 8 + Redis + Redisson + Sa-Token，单体前后端分离。
- LangChain4j 1.20.x；严禁 Spring AI、Spring AI Alibaba、Spring Boot 4、Jackson 3。
- Vue 3 + Element Plus + 高德地图 JS API 2.0；安全密钥只经 Nginx `/_AMapService/` 代理使用。
- 全部模型走 OpenAI 兼容协议，模型 ID、BaseURL、API Key 必须由环境变量注入。

## 范围冻结

- 只允许 7 表：`sys_user`、`poi_item`、`itinerary_plan`、`itinerary_item`、`itinerary_revision`、`booking_order`、`agent_trace_log`。
- 只允许 6 个 `@Tool`：`queryWeatherForecast`、`searchVerifiedPois`、`calculateTransitMatrix`、`verifyItineraryConstraints`、`patchItineraryItems`、`createDraftBooking`。
- 不做真实支付、真实 OTA/GDS、社区评论、微服务/K8s、重型向量数据库、多智能体或小程序。

## 八条硬红线

1. 高德天气、路径、POI 响应严禁落 MySQL 或跨请求写 Redis；只允许请求内内存去重和 QPS≤3 限流。本地 POI 只来自种子 SQL。
2. 行程节点必须锚定 `poi_item.id`；存在性、BigDecimal 预算、闭馆/营业时间、跨日去重及交通缓冲、2-Opt 顺路检查全部由 Java 确定性校验。
3. `userId` 严禁成为模型工具参数，只能从 Sa-Token 登录态获取；所有写操作校验资源归属。
4. `createDraftBooking` 只生成草稿令牌，严禁扣库存；用户确认后由独立 REST 接口执行后续操作。
5. ReAct 配置 `.maxToolCallingRoundTrips(8)`、幻觉工具名拦截和严格结构化输出；DeepSeek 开启 `.returnThinking(true)`、`.sendThinking(true)`；工具结果必须裁剪。
6. SSE 使用 TokenStream 回调；`SseEmitter` 超时≥180 秒、15 秒心跳，后端与 Nginx 均关闭缓冲。
7. 扣库存必须用原子条件 SQL；15 分钟关单使用 Redisson `RDelayedQueue` + 状态守卫 + 低频定时对账，关单和返库存同事务。
8. 落实四层安全护栏与三级透明降级；`generation_mode` 只能如实记录 `AI_REACT`、`RULE_FALLBACK`、`MANUAL`。

## 施工与验收纪律

- 一次只做一个垂直切片，不跨切片顺手实现未来功能，不擅自扩表、加工具或升级依赖。
- 校验器、Patch、乐观锁、订单并发等核心逻辑先写并跑通 JUnit，再接 Controller 或前端。
- 遇到真实报错先定位根因，不通过换框架、加冗余依赖或吞异常绕过。
- 每片完成必须独立运行验收、更新 `docs/TASKS.md`、记录 commit，并输出 3 行答辩原理说明。
- 未经验收不得勾选任务；失败、降级和未完成项必须明确报告。
- 每次对话结束固定执行三步：`git add -A` → `git commit -m "<清晰描述本次改动>"` → `git push`。仓库已关联远程，禁止重复 `git init` 或 `git remote add`。
