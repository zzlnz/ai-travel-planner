# 个性化旅游行程规划助手：极简课程作业规则

## 目标

做一个打开电脑就能启动、能演示完整业务闭环的课程作业后端。优先保证“能跑、能看、能讲”，不追求企业级扩展。

## 技术栈

- Java 17 + Spring Boot 3.5.x
- MyBatis-Plus + 本机 MySQL
- LangChain4j 1.20.x + DeepSeek
- 高德 Web 服务 API：天气与驾车路线
- JSON REST 接口，不做前端、不做流式输出

## 固定边界

- 不做审批流程、单元测试、安全护栏、评测脚本。
- 不使用 Redis、Redisson、Docker、Nginx、Sa-Token。
- 不做版本回滚、HITL、2-Opt、超时关单、并发防超卖。
- 不新增微服务、消息队列、向量数据库、真实支付或 OTA 接口。
- 数据库只保留用户、POI、行程、行程明细、订单五张表。

## 本地运行

1. 把 `.env.example` 复制为 `.env`。
2. 只填写 `DEEPSEEK_API_KEY` 和 `AMAP_WEB_SERVICE_KEY`。
3. 确认本机 MySQL 已启动；默认账号为 root，数据库自动创建。
4. 在 `backend` 目录执行 `mvn spring-boot:run`。
5. 浏览器打开 `http://localhost:8080/api/health` 显示 `UP` 即启动成功。

## 协作纪律

- 直接实现并运行，不再先提交计划等待确认。
- 每次对话结束固定执行：`git add -A`、`git commit -m "写清楚本次改动"`、`git push`。
- 仓库已经关联远程，不再执行 `git init` 或 `git remote add`。
