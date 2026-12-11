# 个性化旅游行程规划助手：完整需求文档

版本：v2.0　　日期：2026-12-11　　定位：课程作业（极简可演示）

> **本文档是唯一需求来源。** AI 只需读这一份文档即可完成任务，不依赖其他文件。
> 文档包含全部模块：已实现的（§6.1~§6.7）和待实现的（§6.8~§6.11）。
> 每节标注了「实现状态」，AI 应只实现标注为「待实现」的模块，已实现模块仅作上下文参考。

---

## 目录

- [一、项目概述](#一项目概述)
- [二、技术栈与硬性约束](#二技术栈与硬性约束)
- [三、系统架构与模块划分](#三系统架构与模块划分)
- [四、数据库设计](#四数据库设计)
- [五、通用约定](#五通用约定)
- [六、功能需求](#六功能需求)
  - [6.1 健康检查](#61-健康检查)
  - [6.2 认证模块](#62-认证模块)
  - [6.3 POI 模块](#63-poi-模块)
  - [6.4 行程模块](#64-行程模块)
  - [6.5 AI 行程规划](#65-ai-行程规划)
  - [6.6 AI 局部修改](#66-ai-局部修改)
  - [6.7 订单模块](#67-订单模块)
  - [6.8 地图导览](#68-地图导览)
  - [6.9 行程判官](#69-行程判官)
  - [6.10 文本抄作业](#610-文本抄作业)
  - [6.11 附近推荐](#611-附近推荐)
- [七、种子数据](#七种子数据)
- [八、配置与运行](#八配置与运行)
- [九、整体验收](#九整体验收)
- [十、实现顺序](#十实现顺序)
- [十一、明确不做](#十一明确不做)
- [十二、AI 执行指引](#十二ai-执行指引)

---

## 一、项目概述

### 1.1 定位

一个打开电脑就能启动、能演示完整业务闭环的课程作业后端。用户输入城市、日期、天数、人数、预算和偏好，系统自动排出每天去哪、几点去、怎么走、花多少钱的行程单。

### 1.2 业务闭环

```
登录 → 挑城市 → AI 生成行程 → 一句话改某天 → 保存 → 对景点下单 → 支付
```

### 1.3 核心设计原则

| 原则 | 说明 |
| --- | --- |
| AI 不算数字 | AI 只负责「选哪些点、什么顺序」。时间、距离、费用全部由高德接口和 Java 代码计算，避免大模型编造假数据 |
| 规则优先 | 能用代码规则算的，不用大模型 |
| 零配置启动 | 数据库自动建表、自动灌种子数据，用户只需填两个密钥 |
| 不破边界 | 不新增数据表，不引入新中间件 |

### 1.4 优先级定义

| 级别 | 含义 |
| --- | --- |
| P0 | 必做，缺了无法演示 |
| P1 | 强烈建议，补齐核心体验 |
| P2 | 锦上添花，时间充裕再做 |

---

## 二、技术栈与硬性约束

### 2.1 技术栈

| 组件 | 版本 | 说明 |
| --- | --- | --- |
| JDK | 17 | 不使用 21 |
| Spring Boot | 3.5.x | 当前 3.5.0 |
| MyBatis-Plus | 3.5.x | 当前 3.5.14，starter 用 `mybatis-plus-spring-boot3-starter` |
| LangChain4j | 1.20.x | `langchain4j` + `langchain4j-open-ai` |
| 大模型 | DeepSeek | 通过 OpenAI 兼容协议，模型 `deepseek-flash` |
| 数据库 | 本机 MySQL | 5 张表，自动创建 |
| 外部 API | 高德 Web 服务 | 天气、驾车路线 |
| 接口风格 | JSON REST | 不做流式输出 |

### 2.2 硬性约束（不得突破）

- **不做**审批流程、单元测试、安全护栏、评测脚本
- **不使用** Redis、Redisson、Docker、Nginx、Sa-Token
- **不做**版本回滚、HITL、2-Opt、超时关单、并发防超卖
- **不新增**微服务、消息队列、向量数据库、真实支付、OTA 接口
- **数据库固定 5 张表**，不得新增表或字段
- **不引入**前端构建工具（Node.js、Webpack、Vite 等）

### 2.3 依赖清单

```xml
<dependencies>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-web</artifactId>
    </dependency>
    <dependency>
        <groupId>com.baomidou</groupId>
        <artifactId>mybatis-plus-spring-boot3-starter</artifactId>
        <version>3.5.14</version>
    </dependency>
    <dependency>
        <groupId>com.mysql</groupId>
        <artifactId>mysql-connector-j</artifactId>
        <scope>runtime</scope>
    </dependency>
    <dependency>
        <groupId>dev.langchain4j</groupId>
        <artifactId>langchain4j</artifactId>
        <version>1.20.0</version>
    </dependency>
    <dependency>
        <groupId>dev.langchain4j</groupId>
        <artifactId>langchain4j-open-ai</artifactId>
        <version>1.20.0</version>
    </dependency>
</dependencies>
```

### 2.4 包结构

```
com.travelplanner
├── TravelPlannerApplication.java
├── common/          ApiException、AuthContext、AuthInterceptor、
│                    GlobalExceptionHandler、HealthController
├── config/          WebConfig
├── auth/            AuthController、AuthService、UserEntity、UserMapper
├── poi/             PoiController、PoiService、PoiEntity、PoiMapper、DataInitializer
├── plan/            PlanController、PlanService、PlanModels、
│                    PlanEntity、PlanItemEntity、PlanMapper、PlanItemMapper
├── order/           OrderController、OrderService、OrderEntity、OrderMapper
└── ai/              AiPlanService、AmapService、DeepSeekClient
```

新增模块按同样风格放置，例如判官放 `plan/PlanChecker.java`，附近推荐放 `poi/NearbyService.java`。

---

## 三、系统架构与模块划分

### 3.1 请求链路

```
HTTP 请求
  → AuthInterceptor（校验 token，写入 AuthContext；白名单除外）
  → Controller（参数接收，不写业务逻辑）
  → Service（业务逻辑、校验、计算）
  → Mapper（MyBatis-Plus）
  → MySQL
```

异常统一由 `GlobalExceptionHandler` 捕获并转成标准错误响应。

### 3.2 模块职责

| 模块 | 职责 | 状态 |
| --- | --- | --- |
| common | 异常、鉴权上下文、拦截器、全局异常处理 | 已实现 |
| auth | 注册、登录、token 管理 | 已实现 |
| poi | POI 增删改查、种子数据、附近推荐 | 部分实现 |
| plan | 行程 CRUD、时间排布、总价计算、判官 | 部分实现 |
| order | 下单、支付、取消、库存回滚 | 已实现 |
| ai | DeepSeek 调用、高德天气、高德路线、AI 规划与局部修改 | 已实现 |

### 3.3 外部依赖

| 外部服务 | 用途 | 失败降级策略 |
| --- | --- | --- |
| DeepSeek | 选点排序、抽取地点名 | 不降级，直接报错提示 |
| 高德天气 | 未来 4 天预报 | 无该城市 adcode 时返回「暂无该城市天气数据」 |
| 高德驾车路线 | 相邻两站车程与里程 | 降级为球面距离 × 1.3 估算 |

---

## 四、数据库设计

### 4.1 通用规则

- 字符集 `utf8mb4`，引擎 InnoDB
- 主键 `BIGINT AUTO_INCREMENT`
- 时间字段用 `TIMESTAMP`，默认 `CURRENT_TIMESTAMP`
- 金额用 `DECIMAL`，不用 `FLOAT`/`DOUBLE`
- 建表脚本 `src/main/resources/schema.sql`，全部使用 `CREATE TABLE IF NOT EXISTS`
- 应用启动时自动执行建表

### 4.2 app_user（用户表）

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO_INCREMENT | |
| username | VARCHAR(64) | NOT NULL, UNIQUE | 用户名 |
| password_hash | VARCHAR(160) | NOT NULL | 加盐哈希，格式 `saltHex$sha256Hex` |
| created_at | TIMESTAMP | NOT NULL, DEFAULT CURRENT_TIMESTAMP | |

### 4.3 poi_item（景点酒店表）

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO_INCREMENT | |
| city | VARCHAR(32) | NOT NULL | 城市名，如「杭州」 |
| name | VARCHAR(128) | NOT NULL | 名称 |
| category | VARCHAR(16) | NOT NULL | `ATTRACTION` 景点 / `HOTEL` 酒店 |
| district | VARCHAR(64) | NOT NULL | 行政区 |
| lng | DECIMAL(10,6) | NOT NULL | 经度 |
| lat | DECIMAL(9,6) | NOT NULL | 纬度 |
| price | DECIMAL(10,2) | NOT NULL, DEFAULT 0.00 | 门票单价或每晚房价 |
| duration_min | INT | NOT NULL, DEFAULT 120 | 建议游玩时长（分钟） |
| indoor | BOOLEAN | NOT NULL, DEFAULT FALSE | 是否室内 |
| closed_weekday | INT | NULL | 闭馆星期，1=周一 … 7=周日，NULL 表示不闭馆 |
| stock | INT | NOT NULL, DEFAULT 100 | 库存 |
| created_at | TIMESTAMP | NOT NULL, DEFAULT CURRENT_TIMESTAMP | |

索引：`idx_poi_city_category (city, category)`

### 4.4 itinerary_plan（行程主表）

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO_INCREMENT | |
| user_id | BIGINT | NOT NULL, FK → app_user.id | 归属用户 |
| title | VARCHAR(128) | NOT NULL | 行程标题 |
| city | VARCHAR(32) | NOT NULL | 城市 |
| start_date | DATE | NOT NULL | 出发日期 |
| days | INT | NOT NULL | 天数 |
| traveler_count | INT | NOT NULL | 出行人数 |
| budget | DECIMAL(12,2) | NOT NULL | 预算 |
| total_cost | DECIMAL(12,2) | NOT NULL, DEFAULT 0.00 | 总价（由明细汇总） |
| preference | VARCHAR(500) | NULL | 偏好描述 |
| created_at | TIMESTAMP | NOT NULL, DEFAULT CURRENT_TIMESTAMP | |
| updated_at | TIMESTAMP | NOT NULL, DEFAULT CURRENT_TIMESTAMP | |

索引：`idx_plan_user (user_id)`

### 4.5 itinerary_item（行程明细表）

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO_INCREMENT | |
| plan_id | BIGINT | NOT NULL, FK → itinerary_plan.id ON DELETE CASCADE | |
| day_index | INT | NOT NULL | 第几天，从 1 开始 |
| sort_order | INT | NOT NULL | 当天第几站，从 1 开始 |
| poi_id | BIGINT | NOT NULL, FK → poi_item.id | |
| start_time | TIME | NOT NULL | 开始时间 |
| end_time | TIME | NOT NULL | 结束时间 |
| transit_min | INT | NOT NULL, DEFAULT 0 | 到本站的车程（分钟） |
| transit_km | DECIMAL(10,2) | NOT NULL, DEFAULT 0.00 | 到本站的里程 |
| transit_cost | DECIMAL(10,2) | NOT NULL, DEFAULT 0.00 | 到本站的打车费 |
| item_cost | DECIMAL(10,2) | NOT NULL, DEFAULT 0.00 | 本站本身花费 |
| note | VARCHAR(500) | NULL | 安排理由 |

索引：`idx_item_plan_day (plan_id, day_index, sort_order)`

### 4.6 booking_order（订单表）

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO_INCREMENT | |
| order_no | VARCHAR(64) | NOT NULL, UNIQUE | 订单号，UUID 去横线 |
| user_id | BIGINT | NOT NULL, FK → app_user.id | |
| poi_id | BIGINT | NOT NULL, FK → poi_item.id | |
| qty | INT | NOT NULL | 数量 |
| visit_date | DATE | NOT NULL | 游玩日期 |
| unit_price | DECIMAL(10,2) | NOT NULL | 下单时单价快照 |
| total_amount | DECIMAL(12,2) | NOT NULL | 总金额 |
| status | VARCHAR(20) | NOT NULL | `PENDING` / `PAID` / `CANCELLED` |
| created_at | TIMESTAMP | NOT NULL, DEFAULT CURRENT_TIMESTAMP | |

索引：`idx_order_user (user_id)`

### 4.7 建表脚本

`src/main/resources/schema.sql` 内容：

```sql
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS app_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(64) NOT NULL UNIQUE,
    password_hash VARCHAR(160) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS poi_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    city VARCHAR(32) NOT NULL,
    name VARCHAR(128) NOT NULL,
    category VARCHAR(16) NOT NULL,
    district VARCHAR(64) NOT NULL,
    lng DECIMAL(10, 6) NOT NULL,
    lat DECIMAL(9, 6) NOT NULL,
    price DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    duration_min INT NOT NULL DEFAULT 120,
    indoor BOOLEAN NOT NULL DEFAULT FALSE,
    closed_weekday INT NULL,
    stock INT NOT NULL DEFAULT 100,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_poi_city_category (city, category)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS itinerary_plan (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(128) NOT NULL,
    city VARCHAR(32) NOT NULL,
    start_date DATE NOT NULL,
    days INT NOT NULL,
    traveler_count INT NOT NULL,
    budget DECIMAL(12, 2) NOT NULL,
    total_cost DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    preference VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_plan_user (user_id),
    CONSTRAINT fk_plan_user FOREIGN KEY (user_id) REFERENCES app_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS itinerary_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    plan_id BIGINT NOT NULL,
    day_index INT NOT NULL,
    sort_order INT NOT NULL,
    poi_id BIGINT NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    transit_min INT NOT NULL DEFAULT 0,
    transit_km DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    transit_cost DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    item_cost DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    note VARCHAR(500),
    INDEX idx_item_plan_day (plan_id, day_index, sort_order),
    CONSTRAINT fk_item_plan FOREIGN KEY (plan_id) REFERENCES itinerary_plan (id) ON DELETE CASCADE,
    CONSTRAINT fk_item_poi FOREIGN KEY (poi_id) REFERENCES poi_item (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS booking_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    poi_id BIGINT NOT NULL,
    qty INT NOT NULL,
    visit_date DATE NOT NULL,
    unit_price DECIMAL(10, 2) NOT NULL,
    total_amount DECIMAL(12, 2) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_order_user (user_id),
    CONSTRAINT fk_order_user FOREIGN KEY (user_id) REFERENCES app_user (id),
    CONSTRAINT fk_order_poi FOREIGN KEY (poi_id) REFERENCES poi_item (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
```

---

## 五、通用约定

### 5.1 响应格式

**成功**：直接返回业务数据，不包统一信封。

```json
{ "id": 1, "name": "西湖景区" }
```

列表返回数组：

```json
[ { "id": 1 }, { "id": 2 } ]
```

删除等无返回值的操作：

```json
{ "success": true, "message": "删除成功" }
```

**失败**：统一格式，由 `GlobalExceptionHandler` 产出。

```json
{ "success": false, "message": "用户名已存在" }
```

### 5.2 状态码

| 状态码 | 场景 |
| --- | --- |
| 200 | 成功 |
| 400 | 参数错误、业务校验失败 |
| 401 | 未登录或 token 失效 |
| 404 | 资源不存在或不属于当前用户 |
| 500 | 内部错误，含 AI 返回异常 |
| 502 | 外部 API 调用失败 |

### 5.3 鉴权

- 除白名单外，所有 `/api/**` 请求必须带请求头 `Authorization: Bearer <token>`
- 白名单：`/api/auth/register`、`/api/auth/login`、`/api/health`
- token 由登录/注册接口返回，存在内存 `ConcurrentHashMap<String, Long>` 中
- 拦截器校验后把 userId 写入 `AuthContext`（ThreadLocal），请求结束后清理
- **后端重启后 token 全部失效**，需重新登录。这是作业级简化，不做持久化

### 5.4 异常处理

自定义 `ApiException`，构造参数为 `(int status, String message)`。

`GlobalExceptionHandler` 用 `@RestControllerAdvice` 处理两类异常：

| 异常类型 | 处理 |
| --- | --- |
| `ApiException` | 按 `status` 返回对应 HTTP 状态码 |
| `Exception` | 返回 500，message 取异常信息 |

### 5.5 跨域

`WebConfig` 对 `/api/**` 开启 CORS：

- `allowedOriginPatterns("*")`
- `allowedMethods`：GET、POST、PUT、DELETE、OPTIONS
- `allowedHeaders("*")`

### 5.6 时间与金额

- 时区 `Asia/Shanghai`（Jackson 配置）
- 时间字段 JSON 格式：`LocalDate` → `2026-12-19`，`LocalTime` → `09:00:00`，`LocalDateTime` → `2026-12-11T21:33:48`
- 金额统一 `BigDecimal`，保留两位小数，四舍五入 `RoundingMode.HALF_UP`
- 禁止使用 `double` 参与金额运算

### 5.7 距离计算（球面距离）

当需要本地计算两点距离时（高德降级、附近推荐）：

```
R = 6371.0 km
a = sin²(Δlat/2) + cos(lat1) × cos(lat2) × sin²(Δlng/2)
distance = 2 × R × asin(√a)
```

全部角度需先转弧度。

---

## 六、功能需求

### 6.1 健康检查

**实现状态：已实现**

| 项 | 内容 |
| --- | --- |
| 路径 | `GET /api/health` |
| 鉴权 | 无需 |
| 响应 | `{"status":"UP"}` |

**验收**：服务启动后访问该接口返回 200 且 status 为 `UP`。

---

### 6.2 认证模块

**实现状态：已实现**

#### 6.2.1 注册

```
POST /api/auth/register
```

请求体：

```json
{ "username": "demo_user", "password": "123456" }
```

响应：

```json
{ "token": "f185f44e-9eed-440a-a7d0-23a06ea6647d", "userId": 2, "username": "demo_user" }
```

规则：

| 项 | 规则 |
| --- | --- |
| 用户名长度 | 3~20 位，去首尾空格后判断 |
| 用户名唯一 | 已存在返回 400「用户名已存在」 |
| 密码长度 | 至少 4 位 |
| 密码存储 | 不存明文 |

**密码哈希算法**：

```
salt = 16 字节随机数 → 十六进制字符串 saltHex
hash = SHA-256(saltHex + password) → 十六进制字符串
password_hash = saltHex + "$" + hash
```

校验时按 `$` 分割，取第一段作 salt 重新计算，用 `MessageDigest.isEqual` 比对。

#### 6.2.2 登录

```
POST /api/auth/login
```

请求体同注册。用户名不存在或密码不匹配，统一返回 401「用户名或密码错误」。

#### 6.2.3 当前用户

```
GET /api/auth/me
Authorization: Bearer <token>
```

响应：

```json
{ "id": 2, "username": "demo_user" }
```

用户不存在返回 404。

#### 6.2.4 token 生成

`UUID.randomUUID().toString()`，写入内存 Map，key 为 token，value 为 userId。

**验收**：注册后能登录；错误密码返回 401；带 token 访问 `/api/auth/me` 返回正确用户；不带 token 访问受保护接口返回 401。

---

### 6.3 POI 模块

**实现状态：已实现**

#### 6.3.1 列表查询

```
GET /api/pois?city=杭州&category=ATTRACTION&keyword=西湖
Authorization: Bearer <token>
```

| 参数 | 必填 | 说明 |
| --- | --- | --- |
| city | 否 | 城市精确匹配 |
| category | 否 | `ATTRACTION` 或 `HOTEL`，转大写后匹配 |
| keyword | 否 | 名称模糊匹配（LIKE） |

全部参数可省略。排序：`city ASC, category ASC, id ASC`。

#### 6.3.2 详情

```
GET /api/pois/{id}
```

不存在返回 404「POI不存在」。

#### 6.3.3 新增

```
POST /api/pois
```

请求体：

```json
{
  "city": "杭州",
  "name": "测试景点",
  "category": "ATTRACTION",
  "district": "西湖区",
  "lng": 120.15,
  "lat": 30.25,
  "price": 20,
  "durationMin": 90,
  "indoor": false,
  "closedWeekday": null,
  "stock": 50
}
```

校验与默认值：

| 字段 | 规则 |
| --- | --- |
| city、name | 必填，去首尾空格 |
| category | 必填，只能是 `ATTRACTION` 或 `HOTEL`（转大写），否则 400 |
| lng、lat | 必填，否则 400「经纬度不能为空」 |
| price | 必填且 ≥ 0，否则 400「价格不能为负数」 |
| durationMin | 缺失或 ≤ 0 时默认 120 |
| indoor | 缺失时默认 false |
| stock | 缺失或 < 0 时默认 100 |
| district | 缺失时默认「未知区域」 |
| id | 强制置空，由数据库生成 |

#### 6.3.4 修改

```
PUT /api/pois/{id}
```

先校验存在，再执行与新增相同的校验，然后按 id 更新。返回更新后的完整对象。

#### 6.3.5 删除

```
DELETE /api/pois/{id}
```

先校验存在。删除时若该 POI 已被行程明细或订单引用，数据库外键会抛 `DataIntegrityViolationException`，需捕获并转成 400「该POI已被行程或订单使用，不能删除」。

**验收**：三个城市各能查到 10 条数据；增删改查全部正常；删除被引用的 POI 返回 400 而非 500。

---

### 6.4 行程模块

**实现状态：已实现**

#### 6.4.1 保存行程

```
POST /api/plans
Authorization: Bearer <token>
```

请求体：

```json
{
  "title": "杭州两日游",
  "city": "杭州",
  "startDate": "2026-12-19",
  "days": 2,
  "travelerCount": 2,
  "budget": 2000,
  "preference": "轻松",
  "items": [
    { "dayIndex": 1, "poiId": 1, "transitMin": 0, "note": "上午游西湖" },
    { "dayIndex": 1, "poiId": 7, "transitMin": 20, "transitKm": 3.5, "transitCost": 15, "note": "雷峰塔" },
    { "dayIndex": 1, "poiId": 9, "transitMin": 15, "note": "入住" },
    { "dayIndex": 2, "poiId": 2, "note": "灵隐寺" },
    { "dayIndex": 2, "poiId": 9, "note": "续住" }
  ]
}
```

**主表校验**：

| 字段 | 规则 |
| --- | --- |
| city、startDate | 必填 |
| days | 1~7，否则 400「行程天数需为1到7天」 |
| travelerCount | 1~20，否则 400「出行人数需为1到20人」 |
| budget | ≥ 0，否则 400「预算不能为负数」 |
| city | 该城市必须已有 POI 数据，否则 400「该城市暂无POI数据」 |
| title | 缺失时默认 `{city}行程` |

**明细校验**（逐条）：

| 项 | 规则 |
| --- | --- |
| items 非空 | 否则 400「行程至少需要一个POI」 |
| dayIndex | 必填，1 ≤ dayIndex ≤ days，否则 400 |
| poiId | 必须属于该城市且存在，否则 400 |
| 景点不重复 | 同一景点在整个行程中只能出现一次，否则 400「同一景点不能重复安排」 |
| 闭馆冲突 | 景点当天闭馆则 400「{名称}当天闭馆」 |
| transitMin | 缺失按 0，负数按 0 |
| transitKm、transitCost | 缺失或负数按 0.00，保留两位小数 |

**排序**：先按 `dayIndex` 升序，同天内保持用户传入的相对顺序。

**时间排布**（同天内依次计算）：

```
当天第一站：startTime = 09:00
之后每站：  startTime = 上一站 endTime + transitMin + 15 分钟缓冲
          endTime   = startTime + poi.durationMin
当天第一站的 transitMin、transitKm、transitCost 强制为 0
```

**单项花费**：

```
景点：itemCost = poi.price × travelerCount
酒店：itemCost = poi.price × ceil(travelerCount / 2)    // 两人一间
```

**总价**：

```
totalCost = Σ (itemCost + transitCost)，保留两位小数
```

#### 6.4.2 行程列表

```
GET /api/plans
```

只返回当前用户的行程，按 id 降序。

#### 6.4.3 行程详情

```
GET /api/plans/{id}
```

响应结构：

```json
{
  "plan": { "id": 4, "userId": 2, "title": "...", "totalCost": 2231.59, "...": "..." },
  "items": [
    {
      "item": { "id": 16, "planId": 4, "dayIndex": 1, "sortOrder": 1, "poiId": 5,
                "startTime": "09:00:00", "endTime": "11:00:00",
                "transitMin": 0, "transitKm": 0.00, "transitCost": 0.00,
                "itemCost": 0.00, "note": "..." },
      "poi": { "id": 5, "name": "浙江省博物馆之江馆", "lng": 120.109, "lat": 30.196, "...": "..." }
    }
  ]
}
```

明细按 `day_index ASC, sort_order ASC` 排序。行程不存在或不属于当前用户返回 404。

#### 6.4.4 修改行程

```
PUT /api/plans/{id}
```

请求体同保存。执行流程：

1. 校验行程存在且属于当前用户
2. 更新主表字段
3. 删除该行程全部旧明细
4. 按新 items 重新校验、排时间、算花费、插入
5. 重算总价，更新 `updated_at`
6. 返回最新详情

#### 6.4.5 删除行程

```
DELETE /api/plans/{id}
```

先删明细再删主表（外键已配 CASCADE，显式删除更稳妥）。

**验收**：保存后能查到；明细时间连续且首站为 09:00；总价等于各项之和；修改后旧明细被完全替换；删除后查不到；不能访问他人行程。

---

### 6.5 AI 行程规划

**实现状态：已实现**

#### 6.5.1 接口

```
POST /api/plans/ai-generate
Authorization: Bearer <token>
```

请求体：

```json
{
  "city": "成都",
  "startDate": "2026-12-19",
  "days": 3,
  "travelerCount": 2,
  "budget": 3000,
  "preference": "喜欢历史人文和美食"
}
```

| 字段 | 规则 |
| --- | --- |
| city、startDate | 必填 |
| days | 1~5，否则 400「AI规划天数需为1到5天」 |
| travelerCount | 1~20 |
| budget | ≥ 0 |

响应与 `GET /api/plans/{id}` 相同（返回 `PlanView`）。

#### 6.5.2 处理流程

```
1. 查询该城市全部 POI
   └─ 为空则 400「该城市暂无POI数据」

2. 调用高德天气接口，获取未来 4 天预报

3. 拼装提示词（见 6.5.3）

4. 调用 DeepSeek，要求只输出 JSON

5. 解析 JSON

6. 校验 AI 返回结果（见 6.5.4）

7. 逐站排时间、算车程、算花费
   └─ 相邻两站调用高德驾车路线

8. 写入主表与明细表，计算总价

9. 返回完整行程
```

#### 6.5.3 提示词要求

提示词必须包含以下信息，缺一不可：

| 内容 | 说明 |
| --- | --- |
| 城市、开始日期、天数、人数、预算、偏好 | 用户输入 |
| **每天对应的日期与星期** | 如「第1天=2026-12-19(周六)；第2天=2026-12-20(周日)」 |
| 天气 | 高德返回的 4 天预报文本 |
| 可选 POI 清单 | 每条含 id、名称、类别、行政区、价格、时长、是否室内、**闭馆星期（中文）** |
| 规则 | 见下 |
| 输出格式示例 | 见下 |

**规则要求**：

- 每天安排 2~5 个 POI
- **每天至少 1 个景点**
- 每天最后一个 POI 选择酒店
- 景点不能跨天重复
- 闭馆日不要安排
- 尽量顺路并控制预算

**输出格式**：

```json
{"title":"行程标题","days":[{"dayIndex":1,"stops":[{"poiId":1,"note":"安排理由"}]}]}
```

> **重要**：提示词必须明确写出每天是星期几，且闭馆日用中文星期表述。
> 早期版本只给数字「闭馆星期=1」而不给星期映射，导致模型误判闭馆、把某天全排成酒店。

#### 6.5.4 AI 返回结果校验

| 校验 | 失败处理 |
| --- | --- |
| `days` 是数组且长度等于请求天数 | 500「AI返回的天数不正确」 |
| 每天 stops 数量为 1~6 | 500「AI返回的每日POI数量需为1到6个」 |
| 每个 poiId 在本地库中存在 | 500「AI返回了无效poiId：{id}」 |
| 景点未跨天重复 | 500「AI重复安排了景点：{名称}」 |
| 景点当天未闭馆 | 500「AI安排了闭馆景点：{名称}」 |

#### 6.5.5 高德天气

```
GET https://restapi.amap.com/v3/weather/weatherInfo
  ?key={AMAP_WEB_SERVICE_KEY}
  &city={adcode}
  &extensions=all
  &output=JSON
```

城市 adcode 映射：

| 城市 | adcode |
| --- | --- |
| 杭州 | 330100 |
| 北京 | 110000 |
| 成都 | 510100 |

拼接文本格式（最多 4 天）：

```
{date} 白天{dayweather} {daytemp}℃，夜间{nightweather} {nighttemp}℃；
```

无该城市 adcode 时返回「暂无该城市天气数据」，不报错。

响应 `status` 不为 `1` 时抛 502「高德天气查询失败」。

#### 6.5.6 高德驾车路线

```
GET https://restapi.amap.com/v3/direction/driving
  ?key={AMAP_WEB_SERVICE_KEY}
  &origin={lng1},{lat1}
  &destination={lng2},{lat2}
  &extensions=base
  &strategy=0
```

取值：

```
km      = distance / 1000.0
minutes = max(1, ceil(duration / 60.0))
```

**降级**：接口异常或无路径时，按 §5.7 球面距离计算，`roadKm = 直线距离 × 1.3`，`minutes = max(1, ceil(roadKm / 40 × 60))`。

**打车费**（两种情况都用）：

```
transitCost = max(8.00, km × 0.8)，保留两位小数
```

**调用频率**：每次高德调用前 `Thread.sleep(350)`，避免触发限流。

#### 6.5.7 DeepSeek 调用

```java
OpenAiChatModel.builder()
    .apiKey(apiKey)
    .baseUrl("https://api.deepseek.com")
    .modelName("deepseek-flash")
    .temperature(0.2)
    .responseFormat(ResponseFormat.JSON)
    .timeout(Duration.ofSeconds(120))
    .build();
```

未配置密钥时抛 400「请先在.env填写DEEPSEEK_API_KEY」。

返回值需清理 Markdown 代码围栏（以 ``` 开头时去掉首尾围栏）再解析 JSON。

**验收**：输入成都 3 日行程，返回的行程每天都含景点、末尾为酒店，总价不超过预算；提示词含每天星期信息；闭馆日判断正确。

---

### 6.6 AI 局部修改

**实现状态：已实现**

#### 6.6.1 接口

```
POST /api/plans/{id}/modify-day
Authorization: Bearer <token>
```

请求体：

```json
{ "dayIndex": 2, "message": "第2天想改成轻松一点，只逛两个景点，早点回酒店休息" }
```

| 字段 | 规则 |
| --- | --- |
| dayIndex | 必填，1 ≤ dayIndex ≤ plan.days，否则 400 |
| message | 必填，否则 400「dayIndex和修改要求不能为空」 |

#### 6.6.2 处理流程

```
1. 校验行程归属与 dayIndex 范围

2. 查询该城市全部 POI

3. 计算黑名单：其他天（dayIndex 之外的）已安排的景点 id 集合

4. 调高德天气

5. 拼装提示词：
   - 城市、该天日期与星期、人数、预算、天气
   - 用户要求 message
   - 该天当前安排（poiId:名称 列表）
   - 全部可选 POI
   - 规则：只输出这一天；2~5 个 POI；至少 1 个景点；最后一个是酒店；
           不能用其他天已安排的景点；闭馆日不要安排

6. 调用 DeepSeek，解析返回
   期望格式：{"dayIndex":2,"stops":[{"poiId":1,"note":"修改理由"}]}

7. 按 6.5.4 同样的规则校验（黑名单参与重复判断）

8. 删除该天旧明细，插入新明细

9. 重算总价，更新 updated_at

10. 返回完整行程
```

#### 6.6.3 关键约束

- **只影响指定的这一天**，其他天的明细不得改动
- 重算总价要基于全部明细（不只是这一天）
- 酒店允许跨天重复（同一酒店连住），景点不允许

**验收**：修改第 2 天后，第 1、3 天明细 id 与内容完全未变；第 2 天按要求重排；总价已更新。

---

### 6.7 订单模块

**实现状态：已实现**

#### 6.7.1 下单

```
POST /api/orders
Authorization: Bearer <token>
```

请求体：

```json
{ "poiId": 2, "qty": 2, "visitDate": "2026-12-20" }
```

规则：

| 项 | 规则 |
| --- | --- |
| poiId、visitDate | 必填，否则 400 |
| qty | 必填且 > 0，否则 400「数量必须大于0」 |
| 库存 | `poi.stock >= qty`，否则 400「库存不足」 |

处理：

```
1. 校验
2. poi.stock -= qty，更新 POI
3. orderNo = UUID 去横线
4. unitPrice = poi.price（下单时快照）
5. totalAmount = unitPrice × qty
6. status = "PENDING"
7. 插入订单
```

#### 6.7.2 订单列表

```
GET /api/orders
```

只返回当前用户订单，按 id 降序。

#### 6.7.3 支付

```
POST /api/orders/{id}/pay
```

状态必须为 `PENDING`，否则 400「只有待支付订单可以支付」。成功后 status 变 `PAID`。模拟支付，不接真实支付渠道。

#### 6.7.4 取消

```
POST /api/orders/{id}/cancel
```

- 已 `CANCELLED` 则 400「订单已经取消」
- 否则 `poi.stock += order.qty` 回滚库存，status 变 `CANCELLED`
- 已支付订单也允许取消（不做退款状态机）

#### 6.7.5 归属校验

订单不存在或不属于当前用户返回 404「订单不存在」。

**验收**：下单后库存减少；支付后状态为 PAID；重复支付返回 400；取消后库存恢复；不能操作他人订单。

---

### 6.8 地图导览

**实现状态：待实现　优先级：P0**

#### 6.8.1 需求描述

提供独立 HTML 页面，读取指定行程，在高德地图上按天展示路线，让用户直观看到每天去了哪、怎么走、花多少钱。

#### 6.8.2 交付形式

单个文件 `map.html`，置于项目根目录。

- **不进入后端代码**，不引入前端构建工具，双击即可打开
- 高德 JS API key 与安全密钥取自 `gaode-api.txt`，直接写在页面内
- 该文件**不提交仓库**（加入 `.gitignore`），或提交时用占位符

#### 6.8.3 数据来源

复用现有接口，**不新增后端接口**。

```
GET /api/plans/{id}
Authorization: Bearer <token>
```

页面需支持登录取 token，或允许用户手动粘贴 token。

#### 6.8.4 功能点

| 编号 | 功能点 | 说明 |
| --- | --- | --- |
| F1-1 | 行程加载 | 输入行程 ID 或从列表中选择，加载数据 |
| F1-2 | 按天分色 | 每天一种颜色，标记与连线同色 |
| F1-3 | 顺序标注 | 标记上显示当天第几站 |
| F1-4 | 路线连线 | 相邻两站用折线连接 |
| F1-5 | 详情弹窗 | 点击标记显示名称、起止时间、门票或房费、车程 |
| F1-6 | 日程列表 | 左侧按天列出行程，点击某天地图聚焦当天 |
| F1-7 | 总价展示 | 顶部显示标题、总价、预算、是否超支 |

#### 6.8.5 验收标准

- 能加载任意已保存行程并正确渲染全部标记点
- 每天颜色区分明确，标记序号与明细 `sortOrder` 一致
- 点击任意标记显示该站完整信息
- 切换天数时地图视野正确缩放
- **后端无任何代码改动**

#### 6.8.6 边界

- 不做真实导航、实时路况
- 不做拖拽调整顺序（涉及回写后端）
- 仅支持高德底图

---

### 6.9 行程判官

**实现状态：待实现　优先级：P1**

#### 6.9.1 需求描述

对已生成的行程做规则体检，返回问题清单。**纯 Java 规则计算，不调用大模型。**

#### 6.9.2 接口

```
POST /api/plans/{id}/check
Authorization: Bearer <token>
```

无需请求体。

响应：

```json
{
  "planId": 4,
  "passed": false,
  "score": 72,
  "issues": [
    {
      "dayIndex": 2,
      "type": "DETOUR",
      "level": "WARN",
      "message": "第2天第2站武侯祠绕路：它离第1站和第3站都更近",
      "suggestion": "建议把武侯祠调整到第1站或第3站"
    }
  ]
}
```

| 字段 | 含义 |
| --- | --- |
| planId | 行程 id |
| passed | 是否全部检查通过（issues 为空时为 true） |
| score | 健康分，初始 100，每条 WARN 扣 8，每条 ERROR 扣 15，下限 0 |
| issues | 问题清单，按 dayIndex 升序 |
| dayIndex | 问题所在天；行程级问题（如超预算）填 null |
| level | `WARN` 提示 / `ERROR` 严重 |

#### 6.9.3 检查规则

| 编号 | type | 触发条件 | 级别 |
| --- | --- | --- | --- |
| F2-1 | `DETOUR` | 某站到前后两站的距离都大于前后两站之间的距离 | WARN |
| F2-2 | `LONG_TRANSIT` | 单日累计 `transitMin` 超过 120 | WARN |
| F2-3 | `OVER_BUDGET` | `totalCost > budget` | ERROR |
| F2-4 | `CLOSED_DAY` | 安排的景点当天闭馆 | ERROR |
| F2-5 | `TOO_DENSE` | 单日超过 5 个点，或最晚 `endTime` 晚于 21:00 | WARN |
| F2-6 | `NO_HOTEL` | 当天最后一个点不是酒店 | WARN |

**DETOUR 判定细节**：设第 i-1、i、i+1 站分别为 A、B、C。若 `dist(A,B) > dist(A,C)` 且 `dist(B,C) > dist(A,C)`，说明 B 是绕路点。距离用 §5.7 球面距离按 POI 经纬度计算。

#### 6.9.4 验收标准

- 正常行程返回 `passed: true`、`issues` 为空数组、`score: 100`
- 故意构造的问题行程能准确报出对应 type
- 不调用 DeepSeek，无额外 API 费用
- 响应时间 500ms 内

#### 6.9.5 边界

- **只做检查，不自动修改行程**。修改仍由局部修改接口或手动保存完成
- 不做跨天连贯性检查
- 不接入真实客流、实时路况

---

### 6.10 文本抄作业

**实现状态：待实现　优先级：P2**

#### 6.10.1 需求描述

用户粘贴一段攻略文字，系统抽取其中的地点名，与本地 POI 库匹配，勾选后生成行程。

**不做链接抓取**（小红书、抖音等），理由：涉及反爬与平台规则，超出课程作业范围。

#### 6.10.2 接口一：解析文本

```
POST /api/plans/parse-text
Authorization: Bearer <token>
```

请求体：

```json
{
  "city": "成都",
  "text": "第一天去杜甫草堂和宽窄巷子，第二天逛武侯祠，晚上住春熙路附近..."
}
```

响应：

```json
{
  "matched": [
    { "poiId": 22, "name": "杜甫草堂", "category": "ATTRACTION", "price": 50.00, "matchedBy": "杜甫草堂" },
    { "poiId": 24, "name": "宽窄巷子", "category": "ATTRACTION", "price": 0.00, "matchedBy": "宽窄巷子" }
  ],
  "unmatched": ["春熙路"],
  "message": "识别出 3 个地点，其中 2 个在本地库中，1 个未收录"
}
```

| 字段 | 含义 |
| --- | --- |
| matched | 库内匹配成功的 POI |
| matchedBy | 文本中被识别出的原始名称 |
| unmatched | 识别出但库内没有的名称 |
| message | 人话总结 |

#### 6.10.3 接口二：勾选并生成

```
POST /api/plans/from-pois
Authorization: Bearer <token>
```

请求体：

```json
{
  "city": "成都",
  "startDate": "2026-12-19",
  "days": 2,
  "travelerCount": 2,
  "budget": 2000,
  "poiIds": [22, 24, 23]
}
```

响应与 `POST /api/plans` 一致，返回完整行程视图。

#### 6.10.4 处理流程

```
1. 调用 DeepSeek 从 text 中抽取地点名称，输出 JSON 字符串数组

2. 与该城市 POI 库匹配，按以下优先级：
   a. 名称完全相同
   b. POI 名称包含抽取名
   c. 抽取名包含 POI 名称
   命中即停止，命中者进 matched，其余进 unmatched

3. 用户勾选 poiIds 后，按「贪心最近邻」排序：
   - 起点取距离城市中心最近或用户指定的第一个点
   - 每次取距离当前位置最近的未选点
   - 分天：按排序结果均分到 days 天

4. 校验闭馆日、景点跨天不重复（同 6.4.1 规则）

5. 计算时间与总价（同 6.4.1 逻辑），落库
```

#### 6.10.5 验收标准

- 含 3 个以上地点的攻略文字能正确识别出库内地点
- 库内不存在的地点出现在 `unmatched`，不被静默丢弃
- 生成的行程能通过 §6.9 判官检查
- 排序结果的总车程不劣于用户输入顺序

#### 6.10.6 边界

- 不做链接抓取、不做图片识别
- 抽取不准时不做多轮追问，直接返回由用户勾选
- 排序用贪心最近邻，**不做 2-Opt**（违反硬性约束）
- 不支持跨城市

---

### 6.11 附近推荐

**实现状态：待实现　优先级：P2**

#### 6.11.1 需求描述

给定某个 POI，从本地库找出距离近、尚未被当前行程使用的 POI，按距离排序返回，供用户补充行程。

#### 6.11.2 接口

```
GET /api/pois/nearby?poiId=23&radiusKm=3&excludePlanId=4
Authorization: Bearer <token>
```

| 参数 | 必填 | 说明 |
| --- | --- | --- |
| poiId | 是 | 基准点，不存在返回 404 |
| radiusKm | 否 | 搜索半径，默认 3，上限 10，超出按 10 |
| excludePlanId | 否 | 排除该行程中已安排的 POI |

响应：

```json
[
  {
    "poi": { "id": 25, "name": "锦里古街", "category": "ATTRACTION", "price": 0.00, "durationMin": 120 },
    "distanceKm": 0.42,
    "walkMinutes": 6,
    "driveMinutes": 2
  }
]
```

#### 6.11.3 计算规则

- 距离用 §5.7 球面距离，**不调用高德接口**
- 步行时间按 4.5 km/h 估算，驾车时间按 30 km/h 估算，向上取整
- 结果按距离升序，最多 10 条
- 当天闭馆的 POI 排在后面（闭馆日取当前日期，可扩展为指定日期参数）

#### 6.11.4 验收标准

- 返回结果距离均小于 `radiusKm`
- 已安排在该行程中的 POI 不出现
- 不调用高德 API，响应 200ms 内

#### 6.11.5 边界

- 距离为直线距离，不等于实际步行距离
- 仅查本地库，不接高德周边搜索

---

## 七、种子数据

启动时检查 `poi_item` 表，为空则灌入以下 30 条（杭州、北京、成都各 10 条）。

实现方式：`ApplicationRunner`，在 `run` 方法中先 `selectCount`，大于 0 则直接返回。

| id | 城市 | 名称 | 类别 | 行政区 | 经度 | 纬度 | 价格 | 时长 | 室内 | 闭馆 | 库存 |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 | 杭州 | 西湖景区 | ATTRACTION | 西湖区 | 120.148000 | 30.259000 | 0 | 180 | 否 | - | 100 |
| 2 | 杭州 | 灵隐寺 | ATTRACTION | 西湖区 | 120.101400 | 30.240800 | 45 | 120 | 否 | - | 100 |
| 3 | 杭州 | 西溪国家湿地公园 | ATTRACTION | 西湖区 | 120.070000 | 30.269000 | 80 | 180 | 否 | - | 100 |
| 4 | 杭州 | 宋城 | ATTRACTION | 西湖区 | 120.105000 | 30.197000 | 300 | 180 | 否 | - | 100 |
| 5 | 杭州 | 浙江省博物馆之江馆 | ATTRACTION | 西湖区 | 120.109000 | 30.196000 | 0 | 120 | 是 | 周一 | 100 |
| 6 | 杭州 | 中国茶叶博物馆 | ATTRACTION | 西湖区 | 120.119000 | 30.229000 | 0 | 90 | 是 | 周一 | 100 |
| 7 | 杭州 | 雷峰塔 | ATTRACTION | 西湖区 | 120.148000 | 30.231000 | 40 | 90 | 否 | - | 100 |
| 8 | 杭州 | 河坊街 | ATTRACTION | 上城区 | 120.170000 | 30.240000 | 0 | 120 | 否 | - | 100 |
| 9 | 杭州 | 杭州西湖国宾馆 | HOTEL | 西湖区 | 120.139000 | 30.236000 | 680 | 60 | 是 | - | 20 |
| 10 | 杭州 | 杭州君悦酒店 | HOTEL | 上城区 | 120.164000 | 30.252000 | 900 | 60 | 是 | - | 20 |
| 11 | 北京 | 故宫博物院 | ATTRACTION | 东城区 | 116.397000 | 39.916000 | 60 | 240 | 否 | 周一 | 100 |
| 12 | 北京 | 天坛公园 | ATTRACTION | 东城区 | 116.410000 | 39.882000 | 34 | 180 | 否 | - | 100 |
| 13 | 北京 | 颐和园 | ATTRACTION | 海淀区 | 116.275000 | 39.999000 | 30 | 240 | 否 | - | 100 |
| 14 | 北京 | 八达岭长城 | ATTRACTION | 延庆区 | 116.017000 | 40.356000 | 40 | 240 | 否 | - | 100 |
| 15 | 北京 | 中国国家博物馆 | ATTRACTION | 东城区 | 116.401000 | 39.905000 | 0 | 180 | 是 | 周一 | 100 |
| 16 | 北京 | 恭王府 | ATTRACTION | 西城区 | 116.386000 | 39.937000 | 40 | 120 | 否 | 周一 | 100 |
| 17 | 北京 | 什刹海 | ATTRACTION | 西城区 | 116.385000 | 39.940000 | 0 | 120 | 否 | - | 100 |
| 18 | 北京 | 国家体育场鸟巢 | ATTRACTION | 朝阳区 | 116.391000 | 39.993000 | 50 | 120 | 否 | - | 100 |
| 19 | 北京 | 北京饭店 | HOTEL | 东城区 | 116.409000 | 39.909000 | 980 | 60 | 是 | - | 20 |
| 20 | 北京 | 北京王府井希尔顿酒店 | HOTEL | 东城区 | 116.411000 | 39.915000 | 1100 | 60 | 是 | - | 20 |
| 21 | 成都 | 成都大熊猫繁育研究基地 | ATTRACTION | 成华区 | 104.145000 | 30.738000 | 55 | 240 | 否 | - | 100 |
| 22 | 成都 | 杜甫草堂 | ATTRACTION | 青羊区 | 104.028000 | 30.659000 | 50 | 120 | 否 | - | 100 |
| 23 | 成都 | 武侯祠 | ATTRACTION | 武侯区 | 104.047000 | 30.645000 | 50 | 120 | 否 | - | 100 |
| 24 | 成都 | 宽窄巷子 | ATTRACTION | 青羊区 | 104.053000 | 30.669000 | 0 | 120 | 否 | - | 100 |
| 25 | 成都 | 锦里古街 | ATTRACTION | 武侯区 | 104.048000 | 30.644000 | 0 | 120 | 否 | - | 100 |
| 26 | 成都 | 成都博物馆 | ATTRACTION | 青羊区 | 104.064000 | 30.657000 | 0 | 150 | 是 | 周一 | 100 |
| 27 | 成都 | 金沙遗址博物馆 | ATTRACTION | 青羊区 | 104.012000 | 30.681000 | 70 | 150 | 是 | 周一 | 100 |
| 28 | 成都 | 人民公园 | ATTRACTION | 青羊区 | 104.057000 | 30.657000 | 0 | 120 | 否 | - | 100 |
| 29 | 成都 | 成都总府皇冠假日酒店 | HOTEL | 锦江区 | 104.081000 | 30.656000 | 620 | 60 | 是 | - | 20 |
| 30 | 成都 | 成都博舍酒店 | HOTEL | 锦江区 | 104.079000 | 30.652000 | 1280 | 60 | 是 | - | 20 |

「闭馆」列的「周一」对应 `closed_weekday = 1`，「-」对应 `NULL`。

---

## 八、配置与运行

### 8.1 application.yml

```yaml
server:
  port: ${SERVER_PORT:8080}

spring:
  application:
    name: ai-travel-planner-backend
  config:
    import:
      - optional:file:../.env[.properties]
      - optional:file:./.env[.properties]
  datasource:
    driver-class-name: com.mysql.cj.jdbc.Driver
    url: jdbc:mysql://${MYSQL_HOST:localhost}:${MYSQL_PORT:3306}/${MYSQL_DATABASE:ai_travel_planner}?createDatabaseIfNotExist=true&useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false
    username: ${MYSQL_USERNAME:root}
    password: ${MYSQL_PASSWORD:qqaa}
  sql:
    init:
      mode: always
      schema-locations: classpath:schema.sql
  jackson:
    time-zone: Asia/Shanghai

mybatis-plus:
  configuration:
    map-underscore-to-camel-case: true
  global-config:
    banner: false
    db-config:
      id-type: auto

app:
  deepseek:
    api-key: ${DEEPSEEK_API_KEY:}
    base-url: ${DEEPSEEK_BASE_URL:https://api.deepseek.com}
    model-id: ${DEEPSEEK_MODEL_ID:deepseek-flash}
  amap:
    key: ${AMAP_WEB_SERVICE_KEY:}
    base-url: ${AMAP_BASE_URL:https://restapi.amap.com}

logging:
  level:
    root: info
```

> `spring.config.import` 同时配置 `../.env` 和 `./.env`，这样在项目根目录或 `backend` 目录启动都能读到密钥。

### 8.2 .env.example

```
DEEPSEEK_API_KEY=
AMAP_WEB_SERVICE_KEY=
```

**只这两行，且值必须留空。** 真实密钥只写进 `.env`（已被 gitignore），绝不写进 `.env.example` 或任何被跟踪的文件。

### 8.3 .gitignore 必备项

```
.env
.env.local
.env.*.local
deepseek-api.txt
gaode-api.txt
map.html
backend/target/
.workbuddy/
```

### 8.4 运行步骤

```
1. 复制 .env.example 为 .env
2. 填入两个密钥
3. 确认本机 MySQL 已启动（默认 root / qqaa）
4. cd backend && mvn spring-boot:run
5. 浏览器打开 http://localhost:8080/api/health 显示 UP 即成功
```

### 8.5 测试账号

演示前先注册：

```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"demo_user","password":"123456"}'
```

---

## 九、整体验收

全部完成后，应能演示以下完整流程：

```
1. 登录系统
2. 粘贴一段攻略文字，系统识别出地点并提示哪些未收录        [F3]
3. 勾选地点，生成行程                                      [F3]
4. 打开地图页，查看每天路线、每站时间与花费                [F1]
5. 运行行程判官，查看问题清单与健康分                      [F2]
6. 用一句话修改有问题的那一天                              [6.6]
7. 重新运行判官，问题消失                                  [F2]
8. 对行程中的景点下单并支付                                [6.7]
```

**最低验收线**（仅 P0 与已实现模块）：

```
1. 后端启动，/api/health 返回 UP
2. 注册、登录成功
3. POI 增删改查正常，三个城市各 10 条
4. AI 生成 3 日行程，每天有景点、末尾是酒店、总价在预算内
5. 一句话修改某天，其他天不变
6. 地图页能加载该行程并正确显示
7. 下单、支付、取消全流程通
```

**验收注意**：

- 用真实密钥实测，AI 接口必须真正调通，不能只验证「缺少密钥」的提示
- 提示词必须含每天星期信息，闭馆判断必须正确
- 高德路线调用失败时应降级而非报错

---

## 十、实现顺序

```
第 1 步：6.1~6.7 后端核心（已完成）
    ↓
第 2 步：6.8 地图导览（F1，P0，无后端依赖）
    ↓
第 3 步：6.9 行程判官（F2，P1）
    ↓
第 4 步：6.10 文本抄作业（F3，P2）
    ↓
第 5 步：6.11 附近推荐（F4，P2，可与第 4 步并行）
```

**建议先完成第 2 步并验证效果，再决定是否推进 3~5 步。**

每完成一步应：
1. 实测通过该节的验收标准
2. 更新 `docs/HANDOFF.md` 接力文档
3. `git add -A` → `git commit` → `git push`

---

## 十一、明确不做

| 功能 | 不做的原因 |
| --- | --- |
| 链接抓取解析（小红书/抖音） | 涉及反爬与平台规则，风险高于收益 |
| 多人协作编辑 | 需实时同步与权限体系，超出作业范围 |
| 足迹星图、轨迹记录 | 依赖 GPS，属行中记录，与行前规划定位不符 |
| 旅行记账 | 需新增数据表，破坏五表结构 |
| 拖拽调整顺序 | 需前端写回后端，超出 F1 边界 |
| 2-Opt 及路径优化算法 | 硬性约束明确排除 |
| 真实客流、实时路况 | 需付费数据源 |
| 单元测试、评测脚本 | 硬性约束明确排除 |
| 审批流程、HITL、版本回滚 | 硬性约束明确排除 |
| 超时关单、并发防超卖 | 硬性约束明确排除 |
| 真实支付、OTA 接口 | 硬性约束明确排除 |
| 前端构建工具（Node/Vite） | 硬性约束明确排除 |
| token 持久化 | 作业级简化，内存存储即可 |

---

## 十二、AI 执行指引

### 12.1 开工前

1. 读完本文档全文
2. 读 `docs/HANDOFF.md` 了解当前进度与待办
3. 确认后端是否能启动、Git 推送是否正常
4. 确认本次要实现哪个模块（优先 §6.8~§6.11 中标注「待实现」的）

### 12.2 实现原则

| 原则 | 说明 |
| --- | --- |
| 只改该改的 | 实现某模块时不动其他模块的代码 |
| 复用现有逻辑 | 时间排布、花费计算、校验规则应复用 `PlanService` 的方法，不重复实现 |
| 不新增表和字段 | 五表结构固定 |
| 不引入新依赖 | 依赖清单见 §2.3 |
| 金额用 BigDecimal | 禁止 `double` 参与金额运算 |
| 异常用 ApiException | 统一由 `GlobalExceptionHandler` 转换 |
| 业务逻辑放 Service | Controller 只做参数接收 |
| 密钥不写进被跟踪文件 | 只写 `.env` |

### 12.3 每步必做

1. 实现代码
2. 编译：`cd backend && mvn -q -DskipTests compile`
3. 启动并实测该节的验收标准
4. 更新 `docs/HANDOFF.md`
5. 提交推送：`git add -A` → `git commit -m "写清楚改动"` → `git push`

### 12.4 测试脚本陷阱

| 陷阱 | 正确做法 |
| --- | --- |
| token 存文件时用 `echo "TOKEN=$T" >> file` 追加多行，请求头会混进换行导致 400 | 用 `printf '%s' "$T" > file` |
| curl 直接拼中文参数导致 400 | 用 `-G --data-urlencode "city=杭州"` |
| 中文 JSON 请求体编码异常 | 写入文件后用 `--data-binary @file.json` |

### 12.5 完成定义

一个模块算完成，必须同时满足：

- [ ] 代码编译通过
- [ ] 后端能成功启动
- [ ] 该节所有验收标准实测通过
- [ ] 未违反 §2.2 硬性约束
- [ ] `docs/HANDOFF.md` 已更新
- [ ] 代码已提交

### 12.6 遇到问题时的处理

| 情况 | 处理 |
| --- | --- |
| DeepSeek 返回格式不对 | 检查是否设置了 `responseFormat(JSON)`；清理 Markdown 围栏后再解析 |
| AI 误判闭馆 | 检查提示词是否包含每天星期信息和中文闭馆表述 |
| 高德接口失败 | 走降级逻辑，不抛异常 |
| Git 推送被 secret scanning 拦截 | 说明有密钥混进了被跟踪文件，需清空并重写提交 |
| 不确定要不要做某功能 | 查 §11「明确不做」，仍不确定则询问用户 |
