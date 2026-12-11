-- 个性化旅游行程规划助手：MySQL 8 核心数据库契约
-- 严格限定 7 张表；金额统一使用 DECIMAL；时间统一使用 DATETIME(3)。
-- 本脚本不包含任何高德天气、路径或 POI 接口响应数据。

CREATE DATABASE IF NOT EXISTS ai_travel_planner
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

USE ai_travel_planner;
SET NAMES utf8mb4;

-- 1. 用户认证与个性化画像
CREATE TABLE IF NOT EXISTS sys_user (
  id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '用户主键',
  username        VARCHAR(64) NOT NULL COMMENT '登录名',
  password_hash   VARCHAR(255) NOT NULL COMMENT 'BCrypt 等强哈希，禁止明文',
  nickname        VARCHAR(64) NULL COMMENT '显示昵称',
  role            VARCHAR(16) NOT NULL DEFAULT 'USER' COMMENT 'USER/ADMIN',
  preference_json JSON NULL COMMENT '忌口、节奏、偏好、预算档位等',
  status          VARCHAR(16) NOT NULL DEFAULT 'ENABLED' COMMENT 'ENABLED/DISABLED',
  created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uk_sys_user_username (username),
  KEY idx_sys_user_role_status (role, status),
  CONSTRAINT chk_sys_user_role CHECK (role IN ('USER', 'ADMIN')),
  CONSTRAINT chk_sys_user_status CHECK (status IN ('ENABLED', 'DISABLED'))
) ENGINE=InnoDB COMMENT='用户认证、角色与个性化画像';

-- 2. 封闭世界 POI 统一底座：仅由本地种子 SQL 初始化
CREATE TABLE IF NOT EXISTS poi_item (
  id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT 'POI 主键，全行程锚点',
  city_code       VARCHAR(32) NOT NULL COMMENT '城市编码',
  name            VARCHAR(128) NOT NULL COMMENT '本地核验名称',
  category        VARCHAR(16) NOT NULL COMMENT 'ATTRACTION/HOTEL/RESTAURANT',
  district        VARCHAR(64) NOT NULL COMMENT '行政区/片区',
  gcj02_lng       DECIMAL(10, 6) NOT NULL COMMENT 'GCJ-02 经度',
  gcj02_lat       DECIMAL(9, 6) NOT NULL COMMENT 'GCJ-02 纬度',
  avg_cost        DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '人均消费或基础预估价',
  ticket_price    DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '单人票价/预订单价',
  open_time_json  JSON NOT NULL COMMENT '分日营业时段等结构化营业信息',
  closed_weekday  TINYINT UNSIGNED NULL COMMENT '固定闭馆日：1=周一，7=周日；NULL=无固定闭馆日',
  indoor_flag     TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否室内：0=否，1=是',
  duration_min    INT UNSIGNED NOT NULL COMMENT '建议游览/用餐/住宿办理时长',
  tags_json       JSON NOT NULL COMMENT '兴趣、适合人群等标签数组',
  rating          DECIMAL(2, 1) NULL COMMENT '本地种子评分，0.0-5.0',
  stock_quota     INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '当前可订库存，非外部 OTA 库存',
  version         BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '库存乐观锁版本',
  status          VARCHAR(16) NOT NULL DEFAULT 'ON_SHELF' COMMENT 'ON_SHELF/OFF_SHELF',
  created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY idx_poi_city_category_status (city_code, category, status),
  KEY idx_poi_city_indoor (city_code, indoor_flag),
  KEY idx_poi_city_district (city_code, district),
  KEY idx_poi_geo (gcj02_lng, gcj02_lat),
  CONSTRAINT chk_poi_category CHECK (category IN ('ATTRACTION', 'HOTEL', 'RESTAURANT')),
  CONSTRAINT chk_poi_lng CHECK (gcj02_lng BETWEEN -180.0 AND 180.0),
  CONSTRAINT chk_poi_lat CHECK (gcj02_lat BETWEEN -90.0 AND 90.0),
  CONSTRAINT chk_poi_closed_weekday CHECK (closed_weekday IS NULL OR closed_weekday BETWEEN 1 AND 7),
  CONSTRAINT chk_poi_indoor CHECK (indoor_flag IN (0, 1)),
  CONSTRAINT chk_poi_duration CHECK (duration_min > 0),
  CONSTRAINT chk_poi_rating CHECK (rating IS NULL OR rating BETWEEN 0.0 AND 5.0),
  CONSTRAINT chk_poi_status CHECK (status IN ('ON_SHELF', 'OFF_SHELF')),
  CONSTRAINT chk_poi_cost CHECK (avg_cost >= 0 AND ticket_price >= 0)
) ENGINE=InnoDB COMMENT='本地封闭世界景点、酒店、餐厅与库存';

-- 3. 行程主表
CREATE TABLE IF NOT EXISTS itinerary_plan (
  id                   BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '行程主键',
  user_id              BIGINT UNSIGNED NOT NULL COMMENT '归属用户，由 Sa-Token 登录态确定',
  title                VARCHAR(128) NOT NULL COMMENT '行程标题',
  city_code            VARCHAR(32) NOT NULL COMMENT '目标城市编码',
  start_date           DATE NOT NULL COMMENT '开始日期',
  days                 INT UNSIGNED NOT NULL COMMENT '行程天数',
  budget_limit         DECIMAL(12, 2) NOT NULL COMMENT '总预算上限',
  estimated_total_cost DECIMAL(12, 2) NOT NULL DEFAULT 0.00 COMMENT 'Java 校验器回写的总费用',
  traveler_count       INT UNSIGNED NOT NULL DEFAULT 1 COMMENT '出行人数',
  preferences_json     JSON NULL COMMENT '本次行程偏好快照',
  current_version      INT UNSIGNED NOT NULL DEFAULT 1 COMMENT '当前版本，Patch 乐观锁',
  status               VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/CONFIRMED/ARCHIVED',
  generation_mode      VARCHAR(16) NOT NULL DEFAULT 'MANUAL' COMMENT 'AI_REACT/RULE_FALLBACK/MANUAL',
  created_at           DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at           DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY idx_plan_user_updated (user_id, updated_at),
  KEY idx_plan_city_status (city_code, status),
  CONSTRAINT fk_plan_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE RESTRICT,
  CONSTRAINT chk_plan_days CHECK (days > 0),
  CONSTRAINT chk_plan_travelers CHECK (traveler_count > 0),
  CONSTRAINT chk_plan_budget CHECK (budget_limit >= 0 AND estimated_total_cost >= 0),
  CONSTRAINT chk_plan_version CHECK (current_version > 0),
  CONSTRAINT chk_plan_status CHECK (status IN ('DRAFT', 'CONFIRMED', 'ARCHIVED')),
  CONSTRAINT chk_plan_generation_mode CHECK (generation_mode IN ('AI_REACT', 'RULE_FALLBACK', 'MANUAL'))
) ENGINE=InnoDB COMMENT='行程主表，真实记录生成模式与当前版本';

-- 4. 行程明细：所有节点强关联本地 POI
CREATE TABLE IF NOT EXISTS itinerary_item (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '行程明细主键',
  plan_id       BIGINT UNSIGNED NOT NULL COMMENT '所属行程',
  day_index     INT UNSIGNED NOT NULL COMMENT '第几天，从 1 开始',
  sort_order    INT UNSIGNED NOT NULL COMMENT '当日顺序，从 1 开始',
  slot_type     VARCHAR(16) NOT NULL COMMENT 'MORNING/LUNCH/AFTERNOON/DINNER/HOTEL',
  poi_id        BIGINT UNSIGNED NOT NULL COMMENT '封闭世界 POI 外键',
  start_time    TIME NOT NULL COMMENT '计划开始时间',
  end_time      TIME NOT NULL COMMENT '计划结束时间',
  transit_mode  VARCHAR(16) NOT NULL DEFAULT 'NONE' COMMENT '从上一节点到本节点：NONE/WALK/TRANSIT/DRIVE',
  transit_min   INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '从上一节点到本节点的交通分钟数快照',
  transit_cost  DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '本节点前序交通费用快照',
  item_cost     DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '本节点按人数计算后的费用快照',
  ai_reason     VARCHAR(500) NULL COMMENT '脱敏后的推荐理由或人工备注',
  created_at    DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at    DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uk_item_plan_day_sort (plan_id, day_index, sort_order),
  KEY idx_item_poi (poi_id),
  CONSTRAINT fk_item_plan FOREIGN KEY (plan_id) REFERENCES itinerary_plan (id) ON DELETE RESTRICT,
  CONSTRAINT fk_item_poi FOREIGN KEY (poi_id) REFERENCES poi_item (id) ON DELETE RESTRICT,
  CONSTRAINT chk_item_day_sort CHECK (day_index > 0 AND sort_order > 0),
  CONSTRAINT chk_item_slot CHECK (slot_type IN ('MORNING', 'LUNCH', 'AFTERNOON', 'DINNER', 'HOTEL')),
  CONSTRAINT chk_item_transit_mode CHECK (transit_mode IN ('NONE', 'WALK', 'TRANSIT', 'DRIVE')),
  CONSTRAINT chk_item_time CHECK (end_time > start_time),
  CONSTRAINT chk_item_cost CHECK (transit_cost >= 0 AND item_cost >= 0)
) ENGINE=InnoDB COMMENT='按天按序的结构化行程明细';

-- 5. 行程版本快照：回滚也产生新版本，不覆盖历史
CREATE TABLE IF NOT EXISTS itinerary_revision (
  id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '版本主键',
  plan_id             BIGINT UNSIGNED NOT NULL COMMENT '所属行程',
  version_no          INT UNSIGNED NOT NULL COMMENT '版本号，与行程 current_version 对应',
  change_summary      VARCHAR(500) NOT NULL COMMENT '变更摘要',
  patch_op_json       JSON NULL COMMENT '局部 Patch 原子操作与前后差异；初始快照可为 NULL',
  snapshot_json       JSON NOT NULL COMMENT '该版本行程主表与明细的完整 JSON 快照',
  previous_total_cost DECIMAL(12, 2) NULL COMMENT '变更前总费用',
  total_cost          DECIMAL(12, 2) NOT NULL COMMENT '该版本经 Java 校验后的总费用',
  created_by          BIGINT UNSIGNED NOT NULL COMMENT '操作用户，由服务端登录态确定',
  created_at          DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uk_revision_plan_version (plan_id, version_no),
  KEY idx_revision_plan_created (plan_id, created_at),
  KEY idx_revision_created_by (created_by),
  CONSTRAINT fk_revision_plan FOREIGN KEY (plan_id) REFERENCES itinerary_plan (id) ON DELETE RESTRICT,
  CONSTRAINT fk_revision_user FOREIGN KEY (created_by) REFERENCES sys_user (id) ON DELETE RESTRICT,
  CONSTRAINT chk_revision_version CHECK (version_no > 0),
  CONSTRAINT chk_revision_cost CHECK (previous_total_cost IS NULL OR previous_total_cost >= 0),
  CONSTRAINT chk_revision_total_cost CHECK (total_cost >= 0)
) ENGINE=InnoDB COMMENT='行程完整版本快照与局部 Patch 审计';

-- 6. 预订订单：一行代表一个 POI 的一种数量订单；打包预订拆成多行
CREATE TABLE IF NOT EXISTS booking_order (
  id                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '订单主键',
  order_no          VARCHAR(64) NOT NULL COMMENT '全局订单号，延迟队列消息键',
  user_id           BIGINT UNSIGNED NOT NULL COMMENT '归属用户，由 Sa-Token 登录态确定',
  plan_id           BIGINT UNSIGNED NULL COMMENT '关联行程；单独预订可为 NULL',
  poi_id            BIGINT UNSIGNED NOT NULL COMMENT '预订 POI',
  visit_date        DATE NOT NULL COMMENT '使用/入住日期，确认时重新校验',
  qty               INT UNSIGNED NOT NULL COMMENT '票/房等数量',
  unit_price        DECIMAL(10, 2) NOT NULL COMMENT '创建草稿时的本地单价快照',
  total_amount      DECIMAL(12, 2) NOT NULL COMMENT '本地计算订单总额',
  draft_token_hash  CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT 'HITL 草稿令牌 SHA-256，不存原始令牌',
  draft_expire_at   DATETIME(3) NOT NULL COMMENT '草稿有效期',
  status            VARCHAR(20) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/PENDING_PAY/PAID/SIM_VERIFIED/REFUNDED/CANCELLED/CLOSED_TIMEOUT',
  pay_expire_at     DATETIME(3) NULL COMMENT '确认后设置的 15 分钟支付截止时间',
  version           BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '订单状态乐观锁',
  cancel_reason     VARCHAR(255) NULL COMMENT '取消、关单或退款原因',
  confirmed_at      DATETIME(3) NULL COMMENT '用户人工确认时间',
  paid_at           DATETIME(3) NULL COMMENT '模拟支付时间',
  closed_at         DATETIME(3) NULL COMMENT '关闭/取消时间',
  created_at        DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at        DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uk_booking_order_no (order_no),
  UNIQUE KEY uk_booking_draft_token (draft_token_hash),
  KEY idx_booking_user_status_created (user_id, status, created_at),
  KEY idx_booking_status_expire (status, pay_expire_at),
  KEY idx_booking_plan (plan_id),
  KEY idx_booking_poi_date_status (poi_id, visit_date, status),
  CONSTRAINT fk_booking_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE RESTRICT,
  CONSTRAINT fk_booking_plan FOREIGN KEY (plan_id) REFERENCES itinerary_plan (id) ON DELETE RESTRICT,
  CONSTRAINT fk_booking_poi FOREIGN KEY (poi_id) REFERENCES poi_item (id) ON DELETE RESTRICT,
  CONSTRAINT chk_booking_qty CHECK (qty > 0),
  CONSTRAINT chk_booking_price CHECK (unit_price >= 0 AND total_amount >= 0),
  CONSTRAINT chk_booking_status CHECK (status IN ('DRAFT', 'PENDING_PAY', 'PAID', 'SIM_VERIFIED', 'REFUNDED', 'CANCELLED', 'CLOSED_TIMEOUT'))
) ENGINE=InnoDB COMMENT='HITL 草稿、模拟支付、库存与超时关单状态机';

-- 7. AI 执行轨迹审计：禁止保存密钥、敏感原文或高德原始响应
CREATE TABLE IF NOT EXISTS agent_trace_log (
  id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '轨迹主键',
  trace_id       VARCHAR(64) NOT NULL COMMENT '一次规划/微调请求的追踪 ID',
  plan_id        BIGINT UNSIGNED NULL COMMENT '关联行程；规划尚未落库时可先为 NULL',
  user_id        BIGINT UNSIGNED NOT NULL COMMENT '服务端登录用户',
  event_step     INT UNSIGNED NOT NULL COMMENT '请求内事件递增序号',
  round_no       INT UNSIGNED NOT NULL DEFAULT 0 COMMENT 'ReAct 工具往返轮次，最大 8',
  tool_name      VARCHAR(64) NULL COMMENT '六个白名单工具之一；非工具事件为 NULL',
  model_name     VARCHAR(128) NULL COMMENT '实际调用的模型 ID',
  route_type     VARCHAR(32) NOT NULL COMMENT 'PLANNER/PATCH/INTENT/REPAIR/GUARDRAIL/FALLBACK',
  status         VARCHAR(16) NOT NULL DEFAULT 'SUCCESS' COMMENT 'SUCCESS/ERROR/BLOCKED/FALLBACK',
  input_summary  TEXT NULL COMMENT '脱敏、截断后的输入摘要，不记录完整敏感 Prompt',
  result_summary TEXT NULL COMMENT '脱敏、截断后的结果摘要，不记录高德原始响应',
  token_usage    INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '本次事件 Token 用量',
  latency_ms     INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '本次事件耗时毫秒',
  error_code     VARCHAR(64) NULL COMMENT '结构化错误码',
  created_at     DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uk_trace_step (trace_id, event_step),
  KEY idx_trace_plan_created (plan_id, created_at),
  KEY idx_trace_user_created (user_id, created_at),
  KEY idx_trace_tool_created (tool_name, created_at),
  CONSTRAINT fk_trace_plan FOREIGN KEY (plan_id) REFERENCES itinerary_plan (id) ON DELETE RESTRICT,
  CONSTRAINT fk_trace_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE RESTRICT,
  CONSTRAINT chk_trace_tool CHECK (
    tool_name IS NULL OR tool_name IN (
      'queryWeatherForecast',
      'searchVerifiedPois',
      'calculateTransitMatrix',
      'verifyItineraryConstraints',
      'patchItineraryItems',
      'createDraftBooking'
    )
  ),
  CONSTRAINT chk_trace_round CHECK (round_no <= 8),
  CONSTRAINT chk_trace_status CHECK (status IN ('SUCCESS', 'ERROR', 'BLOCKED', 'FALLBACK'))
) ENGINE=InnoDB COMMENT='AI 路由、工具状态、校验修复与安全降级审计';

-- 初始化后应恰好返回 7 行：
-- SELECT table_name
-- FROM information_schema.tables
-- WHERE table_schema = 'ai_travel_planner'
-- ORDER BY table_name;
