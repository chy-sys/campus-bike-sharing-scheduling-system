# campus-bike-backend

校园共享单车调度管理系统 —— 后端单体服务。Spring Boot 单体架构，一个进程、一个端口对外提供全部能力。

## 技术栈

| 组件 | 版本 |
| --- | --- |
| Spring Boot | 2.7.18 |
| MyBatis-Plus | 3.5.5 |
| MySQL | 8.0.33 |
| Spring Security + JWT | jjwt 0.9.1 |
| Hutool | 5.8.25 |
| JDK | 8 |

## 目录结构

```
campus-bike-backend
├── src
│   └── main
│       ├── java
│       │   └── com.campus.bike
│       │       ├── CampusBikeApplication.java    // 唯一启动类
│       │       ├── common        // 公共层：统一返回结果、全局异常处理、工具类、常量
│       │       ├── config        // 配置层：MyBatis、Security、跨域、高德地图
│       │       ├── system        // 系统基础层：认证鉴权、健康检查
│       │       └── modules       // 核心业务层：六大模块
│       │           ├── user          // 1.用户模块：注册登录
│       │           ├── vehicle       // 2.车辆模块：车辆信息、状态
│       │           ├── station       // 3.站点模块：站点信息、容量
│       │           ├── order         // 4.订单模块：骑行订单、计费、结算
│       │           ├── repair        // 5.报修模块：故障工单、处理闭环
│       │           └── dispatch      // 6.调度模块：调度任务、溢缺预警、调度建议
│       └── resources
│           ├── application.yml
│           ├── db                 // 数据库增量变更脚本
│           ├── mapper             // MyBatis XML 映射文件
│           └── (Web 管理后台已独立为 campus-bike-admin，后端不再托管静态页面)
├── pom.xml
├── .gitignore
└── README.md
```

## 快速开始

### 1. 建库建表

创建数据库 `bike_db`，执行：

CREATE TABLE IF NOT EXISTS sys_user (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  username    VARCHAR(50),
  phone       VARCHAR(20) UNIQUE,
  password    VARCHAR(100),
  status      INT DEFAULT 1,
  role        INT DEFAULT 0,
  create_time DATETIME,
  update_time DATETIME
);
CREATE TABLE IF NOT EXISTS station (
  id            BIGINT PRIMARY KEY AUTO_INCREMENT,
  name          VARCHAR(100),
  area          VARCHAR(100),
  longitude     DECIMAL(10, 6),
  latitude      DECIMAL(10, 6),
  capacity      INT,
  current_count INT DEFAULT 0,
  status        INT DEFAULT 1,
  create_time   DATETIME,
  update_time   DATETIME
);
CREATE TABLE IF NOT EXISTS bike (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  bikenumber  VARCHAR(50),
  longitude   DECIMAL(10, 6),
  latitude    DECIMAL(10, 6),
  battery     INT,
  status      INT DEFAULT 1,
  station_id  BIGINT,
  create_time DATETIME,
  update_time DATETIME
);
CREATE TABLE IF NOT EXISTS ride_order (
  id               BIGINT PRIMARY KEY AUTO_INCREMENT,
  order_no         VARCHAR(32),
  user_id          BIGINT,
  bike_id          BIGINT,
  start_station_id BIGINT,
  end_station_id   BIGINT,
  start_time       DATETIME,
  end_time         DATETIME,
  duration         INT COMMENT '骑行时长（分钟）',
  amount           DECIMAL(10, 2) COMMENT '订单金额（元）',
  status           INT DEFAULT 0 COMMENT '0骑行中 1已完成 2已取消',
  create_time      DATETIME,
  update_time      DATETIME
);
CREATE TABLE IF NOT EXISTS repair_order (
  id            BIGINT PRIMARY KEY AUTO_INCREMENT,
  bike_id       BIGINT,
  reporter_id   BIGINT,
  fault_type    INT COMMENT '1刹车失灵 2轮胎损坏 3链条故障 4电量不足 5其他',
  description   VARCHAR(500),
  status        INT DEFAULT 0 COMMENT '0待处理 1处理中 2已修复 3无法修复',
  handler_id    BIGINT,
  handle_result VARCHAR(500),
  create_time   DATETIME,
  update_time   DATETIME,
  finish_time   DATETIME
);
CREATE TABLE IF NOT EXISTS dispatch_task (
  id              BIGINT PRIMARY KEY AUTO_INCREMENT,
  from_station_id BIGINT NOT NULL,
  to_station_id   BIGINT NOT NULL,
  bike_count      INT NOT NULL,
  status          INT DEFAULT 0 COMMENT '0待调度 1进行中 2已完成 3已取消',
  operator_id     BIGINT,
  remark          VARCHAR(200),
  create_time     DATETIME,
  update_time     DATETIME,
  finish_time     DATETIME
);
```

### 2. 补充字段（已建库则执行增量脚本）

如果数据库已按上一步建好，还需补充后续新增的字段，执行 `src/main/resources/db/alter_tables.sql`：

```sql
-- 用户虚拟账户余额
ALTER TABLE sys_user ADD COLUMN balance DECIMAL(10,2) NOT NULL DEFAULT 0.00;
-- 报修图片与定位
ALTER TABLE repair_order ADD COLUMN images VARCHAR(500),
                        ADD COLUMN longitude DECIMAL(10,6),
                        ADD COLUMN latitude DECIMAL(10,6);
-- 订单起止位置
ALTER TABLE ride_order ADD COLUMN start_longitude DECIMAL(10,6),
                       ADD COLUMN start_latitude DECIMAL(10,6),
                       ADD COLUMN end_longitude DECIMAL(10,6),
                       ADD COLUMN end_latitude DECIMAL(10,6);
```

### 3. 修改配置

`src/main/resources/application.yml`：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/bike_db?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
    username: ${DB_USERNAME:root}
    password: ${DB_PASSWORD:1234}
```

支持环境变量注入（冒号后为默认值）：

```bash
DB_USERNAME=root DB_PASSWORD=你的密码 mvn spring-boot:run
```

### 4. 启动

```bash
mvn clean install
mvn spring-boot:run
```

或在 IDEA 中运行 `com.campus.bike.CampusBikeApplication`。

访问 `http://localhost:8001/health` 返回 `Bike Service is running!` 即启动成功。

## 接口总览

除 `/auth/**`、`/health`、`/uploads/**`、`/api/pricing/rules` 外，其余接口需携带 `Authorization: Bearer {token}`。

**角色**：`0` 普通用户（师生）、`1` 运维人员、`2` 管理员。登录接口返回的 `role` 字段即为角色，部分接口按角色鉴权。

### 1. 用户模块 `/auth`

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/auth/register` | 注册（开发阶段验证码固定 `123456`） |
| POST | `/auth/login` | 登录，返回 JWT 与角色 |

### 2. 车辆模块 `/api/bikes`

| 方法 | 路径 | 说明 | 权限 |
| --- | --- | --- | --- |
| GET | `/api/bikes` | 分页查询，支持 `pageNum` `pageSize` `stationId` `status` `keyword` | 登录用户 |
| GET | `/api/bikes/{id}` | 详情 | 登录用户 |
| POST | `/api/bikes` | 新增 | 管理员 |
| PUT | `/api/bikes` | 修改 | 管理员 |
| DELETE | `/api/bikes/{id}` | 删除 | 管理员 |
| PUT | `/api/bikes/{id}/status?status=1` | 改状态（0故障 1可用 2使用中 3维修中） | 登录用户（运维现场作业） |

### 3. 站点模块 `/api/stations`

| 方法 | 路径 | 说明 | 权限 |
| --- | --- | --- | --- |
| GET | `/api/stations` | 分页查询 | 登录用户 |
| GET | `/api/stations/all` | 全部站点 | 登录用户 |
| GET | `/api/stations/{id}` | 详情 | 登录用户 |
| POST | `/api/stations` | 新增 | 管理员 |
| PUT | `/api/stations` | 修改 | 管理员 |
| DELETE | `/api/stations/{id}` | 删除 | 管理员 |

### 4. 订单模块 `/api/orders`

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/orders/start` | 开锁用车：校验车辆可用、用户无未结束订单 |
| PUT | `/api/orders/{id}/end` | 还车结算：计算时长与费用 |
| GET | `/api/orders` | 我的订单分页 |
| GET | `/api/orders/{id}` | 订单详情 |
| PUT | `/api/orders/{id}/cancel` | 取消订单：仅刚开锁（默认 60 秒内）可免费取消，车辆归还起始站点 |

计费规则可在 `application.yml` 配置：

```yaml
bike:
  billing:
    base-price: 1.50     # 起步价
    base-minutes: 15     # 起步价包含分钟
    unit-price: 1.00     # 超出后每单位加价
    unit-minutes: 15     # 每单位分钟
```

### 5. 报修模块 `/api/repairs`

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/repairs` | 提交报修，车辆自动置为故障 |
| GET | `/api/repairs` | 分页查询，支持 `status` |
| GET | `/api/repairs/{id}` | 详情 |
| PUT | `/api/repairs/{id}/assign` | 受理工单 |
| PUT | `/api/repairs/{id}/finish` | 处理完成（`fixed=true` 车辆恢复可用） |

### 6. 调度模块 `/api/dispatch`

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/dispatch/suggest` | 调度建议（溢缺预警） |
| GET | `/api/dispatch/tasks` | 调度任务分页 |
| GET | `/api/dispatch/tasks/{id}` | 任务详情 |
| POST | `/api/dispatch/tasks` | 创建任务 |
| PUT | `/api/dispatch/tasks/{id}/start` | 开始调度 |
| PUT | `/api/dispatch/tasks/{id}/finish` | 完成调度（同步更新两端站点车辆数） |
| PUT | `/api/dispatch/tasks/{id}/cancel` | 取消 |

### 7. 用户管理 `/api/users`

| 方法 | 路径 | 说明 | 权限 |
| --- | --- | --- | --- |
| GET | `/api/users` | 用户列表分页 | 管理员 |
| PUT | `/api/users/{id}/role?role=1` | 审核运维资质 / 分配角色 | 管理员 |
| GET | `/api/users/profile` | 当前登录用户资料（含余额） | 登录 |
| PUT | `/api/users/profile` | 修改个人资料 | 登录 |
| PUT | `/api/users/password` | 修改密码 | 登录 |

### 8. 文件上传 `/api/files`

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/files/upload` | multipart 上传（报修拍照等），返回 `/uploads/{文件名}` |

上传目录与访问前缀在 `application.yml` 配置：

```yaml
file:
  upload-path: uploads/
  access-prefix: /uploads/
```

### 9. 数据统计 `/api/stats`

| 方法 | 路径 | 说明 | 权限 |
| --- | --- | --- | --- |
| GET | `/api/stats/overview` | 车辆周转率、故障率、调度次数、工单办结率等 | 运维 / 管理员 |

### 调试接口（无需鉴权）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/health` | 健康检查 |

## Web 管理后台（独立前端）

管理后台已拆分为独立前端项目，位于仓库根目录 `campus-bike-admin/`，后端仅提供 JSON 接口并已开启跨域（`CorsConfig` 允许任意来源），不再内置后台静态页面。

1. 修改 `campus-bike-admin/js/config.js` 中的 `API_BASE` 为后端地址（默认 `http://localhost:8001`）。
2. 在 `campus-bike-admin/` 目录启动静态服务器，例如：

```bash
cd campus-bike-admin
python -m http.server 8080
```

3. 浏览器访问 `http://localhost:8080/index.html`，使用**管理员账号**（`role = 2`）登录。若账号还不是管理员，先在数据库提升：

```sql
UPDATE sys_user SET role = 2 WHERE phone = '你的手机号';
```

后台包含：数据看板（14 项指标 + 车辆状态环形图 + 站点负荷条形图）、账号管理（审核角色）、车辆管理（增改删 + 状态变更）、站点管理（增改删）、订单管理、调度任务（可一键采纳调度建议）、运维工单处理。

图表由 `js/chart.js` 用纯 SVG/CSS 绘制，不依赖任何第三方库，与页面一样可离线使用。

页面采用**单页入口 + 模块化脚本**结构，全部为原生 HTML/CSS/JS，不依赖任何 CDN，可离线使用：

```
campus-bike-admin/
├── index.html        主框架（菜单 + 内容区，登录后进入）
├── login.html        登录页（独立，登录后跳转 index.html）
├── css/admin.css     全局样式
└── js/
    ├── config.js     后端地址配置（API_BASE，默认 http://localhost:8001）
    ├── api.js        接口封装：地址拼接、JWT 注入、错误提示、登录过期跳转
    ├── common.js     公共函数：菜单渲染、模块切换、表格与转义
    ├── dashboard.js  数据看板
    ├── user.js       账号管理
    ├── vehicle.js    车辆管理
    ├── station.js    站点管理
    ├── order.js      订单管理
    ├── dispatch.js   调度任务
    └── repair.js     运维工单
```

各业务模块通过在 `window.views` 上注册渲染函数接入，`common.js` 按当前菜单键调用对应模块；登录态存于 `localStorage`，401 时自动回登录页。上传图片（`/uploads/...`）会自动拼接后端地址访问。

> 修改前端静态资源后直接刷新页面（建议 `Ctrl+F5`）即可，无需重新编译或重启后端。

## 设计要点

- **统一响应**：所有接口返回 `{ code, msg, data }`，异常由 `GlobalExceptionHandler` 统一转成同结构
- **认证链路**：登录签发 24 小时 JWT；`JwtAuthenticationFilter` 解析 `Authorization: Bearer {token}` 写入 SecurityContext，Session 禁用（无状态）
- **密码安全**：BCrypt 加密存储
- **调度算法**：按站点负荷率（在站车辆 / 容量）判断盈亏——高于 80% 为盈余站点、低于 20% 为缺车站点，以 50% 为目标水位计算可调出/需调入量，再按量降序贪心配对生成方案
- **调度闭环**：任务完成后事务内扣减调出站点车辆、增加调入站点车辆，不超过站点容量
- **订单闭环**：开锁扣减起始站点车辆并把车置为使用中；还车结算费用、更新车辆归属站点并加回车辆数
- **报修闭环**：报修即置车辆故障；处理完成且 `fixed=true` 时车辆恢复可用
- **角色权限**：JWT 携带 `role`，`JwtAuthenticationFilter` 写入 `ROLE_USER` / `ROLE_STAFF` / `ROLE_ADMIN`；统计、用户管理等接口按角色校验
- **虚拟账户**：还车结算后从 `sys_user.balance` 扣除费用，本地模拟支付，不对接第三方支付接口
