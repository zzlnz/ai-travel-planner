# 接力文档（HANDOFF）

> **给下一个对话框**：开工前先读这份文档，它记录了当前任务进展、关键决策和下一步动作。
> **规则**：每次任务完成必须更新本文档，并执行 `git add -A` → `git commit` → `git push`。

最后更新：2026-12-11 22:10

---

## 一、当前状态速览

| 项目 | 状态 |
| --- | --- |
| 后端代码 | 已完成，8 个模块、30 个 Java 文件，编译通过 |
| 接口实测 | 全部通过（认证、POI、行程、订单、AI 规划、AI 局部修改） |
| 数据库 | 本机 MySQL 3306，5 张表，30 条种子 POI |
| `.env` | 已填好两个真实密钥，本地可用（被 gitignore） |
| 后端进程 | **未运行**，需重新 `mvn spring-boot:run` |
| 需求文档 | v2.0 已写完整（1629 行），**尚未实现** |
| Git 推送 | 已恢复，最新提交已推到 `origin/main` |

---

## 二、已完成的工作

### 需求文档（v2.0，本轮重写）

`docs/REQUIREMENTS.md` 已改为**自包含的完整需求文档**（1629 行，12 章），AI 只读这一份即可完成任务。

覆盖范围从「增量四功能」扩展为「全部模块」：

| 章节 | 内容 |
| --- | --- |
| 一~三 | 项目概述、技术栈与硬性约束、系统架构 |
| 四 | 数据库设计：5 张表完整字段定义 + 建表脚本全文 |
| 五 | 通用约定：响应格式、状态码、鉴权、异常、跨域、时间金额、球面距离公式 |
| 六 | **功能需求 11 节**：6.1~6.7 已实现，6.8~6.11 待实现 |
| 七 | 种子数据：30 条 POI 完整表格（含经纬度、价格、闭馆日） |
| 八 | 配置与运行：application.yml 全文、.env.example、.gitignore、运行步骤 |
| 九~十一 | 整体验收、实现顺序、明确不做（13 项含理由） |
| 十二 | **AI 执行指引**：开工前、实现原则、每步必做、测试陷阱、完成定义、问题处理 |

每节功能都标注了「实现状态」，AI 只需实现标注为「待实现」的模块。

### 后端功能（全部实测通过）

- 简单注册、登录、当前用户查询
- POI 增删改查（杭州/北京/成都各 10 条，共 30 条自动灌入）
- 行程保存、查看、修改、删除
- 下单、模拟支付、取消（取消会回滚库存）
- AI 多日行程规划：本地 POI + 高德天气 + 高德路线 + Java 算总价
- AI 局部修改指定一天，其他天不变，总价自动重算

### 本轮修复的缺陷

**问题**：AI 提示词只给"闭馆星期=1"这种数字，没告诉模型每天对应星期几，导致 AI 误判闭馆，把某天全排成酒店。

**修复**：在 `AiPlanService.java` 补了三个方法：

- `describeDays(startDate, days)` —— 列出每天对应的日期与中文星期
- `dayInfo(startDate, dayIndex)` —— 单天的日期星期描述
- `WEEKDAY_NAMES` —— 中文星期数组，闭馆日也改用中文表述

同时在提示词里加了一条规则：每天至少 1 个景点。

**验证**：成都 3 日实测，每天都有景点 + 末尾酒店，总价 2231.59（预算 3000）；局部修改第 2 天"只逛两个景点"正确重排，其余天未变。

### 文档

- `AGENTS.md` —— 极简作业规则 + 接口一览表
- `docs/TASKS.md` —— 已验证记录
- `docs/REQUIREMENTS.md` —— **新增**，增量需求文档（353 行）

---

## 三、待办事项

### 1. Git 推送（已恢复）

历史推送失败（GitHub 代理 502 / TLS 中断）已于 2026-12-11 22:03 恢复，`e2b58a1` 及之前积压的 `0684f7d`、`de8b812` 均已推到 `origin/main`。

**注意**：曾因 `.env.example` 里混入真实密钥被 GitHub secret scanning 拦截。已清空模板并用 `--amend` 重写提交，当前历史已无密钥。**不要再把真实密钥写进任何被跟踪的文件。**

### 2. 需求文档尚未实现

`docs/REQUIREMENTS.md`（v2.0）已写完整，四个功能待实现：

| 编号 | 功能 | 优先级 | 动后端 | 文档章节 |
| --- | --- | --- | --- | --- |
| F1 | 地图导览 | P0 | 否 | §6.8 |
| F2 | 行程判官 | P1 | 是 | §6.9 |
| F3 | 文本抄作业 | P2 | 是 | §6.10 |
| F4 | 附近推荐 | P2 | 是 | §6.11 |

**建议先做 F1 地图导览**：补上"能不能通过地图看到行程"这个缺口，且不动后端。

实现时按文档 §12「AI 执行指引」执行：只改该改的、复用 `PlanService` 现有逻辑、不新增表和依赖、金额用 BigDecimal。

### 3. 启动后端

```bash
cd backend
mvn spring-boot:run
```

验证：`curl http://localhost:8080/api/health` 返回 `{"status":"UP"}`

---

## 四、关键决策记录

### 为什么继续用 MySQL 而不是 H2

用户原话是"数据库如果本机没启动 MySQL，直接改用 H2"。本机 3306 正在监听，条件不成立，所以保持 MySQL。

### 为什么地图页用独立 HTML 而不是后端接口

`AGENTS.md` 写明"不做前端"。用单文件 `map.html` 放项目根目录，后端零改动，答辩时能说清架构没乱。文档第八章给了 `AGENTS.md` 该条款的修订措辞，**尚未实际修改 `AGENTS.md`**。

### 为什么判官不调 AI

纯规则计算，500ms 内返回，零 API 成本，结果可控可解释。

### 为什么抄作业只做文本不抓链接

抓小红书/抖音涉及反爬与平台规则，风险大于收益。

### AI 不算价格

AI 只返回 `poiId` 和安排理由，时间、距离、费用全部由高德接口和 Java 计算。避免大模型编造假价格。

---

## 五、技术要点

### 技术栈

Java 17 + Spring Boot 3.5.0 + MyBatis-Plus 3.5.14 + LangChain4j 1.20.0 + DeepSeek（`deepseek-flash`）+ 高德 Web 服务 API + 本机 MySQL。

### 密钥

- `DEEPSEEK_API_KEY` —— DeepSeek 密钥，已实测可用
- `AMAP_WEB_SERVICE_KEY` —— 高德 Web 服务 key，已实测可用
- 高德 JS API key 在 `gaode-api.txt` 第 2 行（`ai-travel-JS`），**做地图页时用这个**

`.env` 和两个 api.txt 文件都在 `.gitignore` 内。

### 数据库

MySQL root / qqaa，库名 `ai_travel_planner`，自动创建。5 张表：`app_user`、`poi_item`、`itinerary_plan`、`itinerary_item`、`booking_order`。

### 固定边界（不要突破）

不做审批、单元测试、安全护栏、评测脚本、Redis、Redisson、Docker、Nginx、版本回滚、HITL、2-Opt、超时关单、并发防超卖、多人协作、足迹轨迹、记账。

### 已知简化

- token 存在内存 `ConcurrentHashMap`，后端重启后需重新登录
- 天气只支持杭州/北京/成都三个 adcode
- 高德路线失败时退化为球面距离 × 1.3 估算
- "每天最后一个是酒店"只是提示词要求，后端未强制校验

---

## 六、常用命令

```bash
# 编译
cd backend && mvn -q -DskipTests compile

# 启动
cd backend && mvn spring-boot:run

# 登录取 token
curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"demo_user","password":"123456"}'

# AI 生成行程
curl -s -X POST http://localhost:8080/api/plans/ai-generate \
  -H "Authorization: Bearer <token>" \
  -H "Content-Type: application/json" \
  --data-binary @请求体.json
```

**测试脚本陷阱**：token 存文件时不要用 `echo "TOKEN=$T" >> file` 追加多行，否则请求头会混进换行导致 400。用 `printf '%s' "$T" > file`。

**中文查询参数**：curl 传中文参数要用 `-G --data-urlencode "city=杭州"`，直接拼 URL 会 400。

---

## 七、接力检查清单

新对话框开工前确认：

- [ ] 读完本文档
- [ ] 确认后端是否需要启动
- [ ] 确认 Git 推送是否已恢复
- [ ] 确认用户要实现 `REQUIREMENTS.md` 里的哪个功能
- [ ] 任务完成后更新本文档并提交推送
