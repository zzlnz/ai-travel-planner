# 项目长期约定

- 技术栈锁死：Java 21、Spring Boot 3.5.x/Jackson 2、MyBatis-Plus Boot3 Starter、MySQL 8、Redis/Redisson、Sa-Token、LangChain4j 1.20.x、Vue 3/Element Plus、高德 JS API 2.0。禁止 Spring AI 系、Boot 4、Jackson 3。
- 严格 7 表与 6 个原子 @Tool；具体名单及红线以根目录 `AGENTS.md`、`docs/PROJECT_RULES.md` 为准。
- 高德天气/路径/POI 响应不落 MySQL、不跨请求缓存 Redis；本地 POI 只用精选 3 城约 120 条种子 SQL。
- 所有行程由 Java 五重校验；userId 仅来自 Sa-Token；预订先草稿、人工确认后独立 REST 扣库存；ReAct 最多 8 轮；SSE 180 秒超时与 15 秒心跳。
- 每次开工先读 `docs/TASKS.md`，先出计划等用户确认；核心算法先 JUnit；每片独立验收/commit，更新账本并输出 3 行答辩说明。
- 每次对话结束固定执行 `git add -A` → `git commit -m "<清晰描述>"` → `git push`；仓库已关联远程，禁止重复 init/remote add。
- 当前进度 0/16，下一切片为最小 AI 技术探针。
- 2026-12-11 初始化后已用临时便携版 Temurin JDK 21 成功打包后端；本机仍无 Docker/容器运行时，Compose 与 MySQL SQL 实跑待环境补齐。
