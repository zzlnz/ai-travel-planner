# 课程作业任务账本

目标：连接本机 MySQL，启动后端，完成一个可演示的旅游行程规划业务闭环。

## 已完成

- [x] 删除旧企业级规则与 `docs/PROJECT_RULES.md`
- [x] 移除 Redis、Redisson、Docker、Nginx
- [x] 保留 Spring Boot 3.5 + MyBatis-Plus + LangChain4j 1.20 + DeepSeek + 高德 API
- [x] 确认本机 MySQL 3306 可连接，使用 root 账号并自动创建数据库

## 本轮功能

- [x] 简单注册、登录、当前用户接口
- [x] POI 查询、新增、修改、删除
- [x] 行程保存、查看、修改、删除
- [x] 简单下单、模拟支付、取消订单
- [x] AI 多日行程规划：本地 POI + 高德天气 + 高德路线 + Java 算总价
- [x] AI 局部修改指定一天
- [x] 后端启动并完成接口冒烟验证

## 不做

- 单元测试、安全护栏、评测脚本
- Redis、Redisson、Docker、Nginx
- 版本回滚、HITL、2-Opt、超时关单
- 真实支付、真实 OTA、小程序、微服务

## 验证说明

- 后端已用本机 Java 17 + MySQL 成功启动。
- 登录、POI、行程、订单接口已全部实际调用通过。
- AI 两个接口已实现并能明确提示缺少密钥；真实 DeepSeek/高德调用需填写 `.env` 后验证。
