# 校园共享单车调度管理系统

基于 Spring Boot 单体后端 + Android 用户端 + Web 管理后台的校园共享单车调度管理系统，涵盖用户注册登录、地图定位与扫码开锁、骑行订单计费、故障报修闭环、车辆调度建议与运营数据统计。

## 仓库结构

```
bike-scheduling-parent
├── campus-bike-backend    # 后端服务（Spring Boot，端口 8001，纯接口）
│   └── 详见 campus-bike-backend/README.md
├── campus-bike-admin      # Web 管理后台（独立前端，原生 HTML/CSS/JS，单独静态部署）
├── bike-android-app       # Android 用户端（OkHttp + SharedPreferences）
└── campus-bike-miniapp   # 微信小程序（运维端 + 用户模式，原生小程序，微信开发者工具导入）
```

## 技术栈

**后端**：Spring Boot 2.7.18 · MyBatis-Plus 3.5.5 · MySQL 8 · Spring Security + JWT · Hutool · JDK 8

**客户端**：Android（Java） · OkHttp · SharedPreferences · ZXing（扫码） · 微信小程序（原生，无框架依赖）

**管理后台**：原生 HTML + JavaScript（独立前端 `campus-bike-admin`，通过 `js/config.js` 配置后端地址，跨域调用后端接口）

## 三端与角色

| 端 | 使用角色 | 说明 |
| --- | --- | --- |
| Android 用户端 | 普通用户（role=0） | 注册登录、地图找车、扫码开锁、骑行计费、故障报修、个人中心 |
| Web 管理后台 | 管理员（role=2） | 数据看板、账号审核、车辆站点管理、订单、调度任务、工单处理 |
| 微信小程序（运维端 / 用户模式） | 运维人员（role=1）、普通用户（role=0） | 微信授权/账号密码登录、调度任务、站点监控、车辆运维、工单处理、数据统计；用户模式支持扫码用车、骑行计费、钱包与账单 |

## 六大业务模块

| # | 模块 | 说明 |
| --- | --- | --- |
| 1 | user 用户 | 注册登录、JWT 鉴权、角色权限、个人资料与密码 |
| 2 | vehicle 车辆 | 车辆信息、状态管理、位置 |
| 3 | station 站点 | 站点信息、容量与在站车辆 |
| 4 | order 订单 | 骑行订单、可配置计费规则、计费明细快照、虚拟账户结算与待支付账单 |
| 5 | repair 报修 | 故障工单（含拍照）、受理与处理闭环 |
| 6 | dispatch 调度 | 调度任务、溢缺预警、调度建议 |

## 快速开始

### 后端

```bash
cd campus-bike-backend
mvn clean install
mvn spring-boot:run
```

建库建表语句见 [campus-bike-backend/README.md](campus-bike-backend/README.md)，已建库需再执行 `src/main/resources/db/alter_tables.sql`。计费规则表 `bike_pricing_rule` 与订单计费快照字段会在启动时自动创建/补齐，也可手动执行 `src/main/resources/db/upgrade_v3.sql`；改价只需更新 `bike_pricing_rule` 的生效行，小程序文案与后端扣款同时生效。

启动后访问 `http://localhost:8001/health`，返回 `Bike Service is running!` 即为成功。

### Web 管理后台（独立前端）

管理后台与后端分离部署，后端不再托管后台静态页面。后端地址在 `campus-bike-admin/js/config.js` 中配置（默认 `http://localhost:8001`），修改为实际后端地址后启动任意静态服务器即可：

```bash
cd campus-bike-admin
python -m http.server 8080
# 或 npx serve -l 8080
```

浏览器打开 `http://localhost:8080/index.html`，用管理员账号登录（`sys_user.role = 2`）。

### Android 客户端（学生端）

底部三个标签：**首页地图 / 订单 / 我的**；扫码、开锁、骑行、还车结算、骑行小结为全屏流程页。

| 页面 | 功能 | 对应接口 |
| --- | --- | --- |
| `SplashActivity` | 启动页：校验登录态，分流到登录页或首页 | — |
| `LoginActivity` | 密码登录 / 验证码登录（开发环境验证码 `123456`） | `/auth/login`、`/auth/login/code` |
| `RegisterActivity` | 注册 | `/auth/register` |
| `CampusAuthActivity` | 校园身份认证（学号、姓名、学院） | 本地认证 |
| `MainActivity` | 首页：地图同时展示车辆与站点（站点余量按颜色分级）、搜索、车辆卡片、骑行中悬浮条 | `/api/bikes`、`/api/stations/all`、`/api/orders` |
| `StationDetailActivity` | 站点详情与在站车辆 | `/api/stations/{id}`、`/api/bikes` |
| `ScanActivity` | 全屏扫码：手电筒、相册识别、手动输入编号 | — |
| `UnlockActivity` | 确认车辆与计费规则后开锁 | `/api/bikes/{id}`、`/api/orders/start`、`/api/pricing/rules` |
| `RideActivity` | 骑行中：轨迹、实时费用、长按 2 秒结束骑行 | `/api/orders/{id}`、`/api/orders/{id}/end` |
| `CheckoutActivity` | 还车结算：站点选择、电子围栏校验、费用明细、支付 | `/api/parking/check`、`/api/orders/{id}/end`、`/api/orders/{id}/pay` |
| `SummaryActivity` | 骑行小结、评价与余额不足充值引导 | `/api/orders/{id}`、`/api/wallet/**` |
| `OrdersActivity` | 订单列表：骑行中 / 待支付 / 已完成 | `/api/orders` |
| `OrderDetailActivity` | 订单详情、轨迹回放、报修入口 | `/api/orders/{id}` |
| `RepairActivity` / `MyRepairsActivity` / `RepairDetailActivity` | 报修提交（拍照上传）、工单跟踪与评价 | `/api/repairs`、`/api/files/upload` |
| `ProfileActivity` | 我的：账号信息、余额、各功能入口 | `/api/users/profile` |
| `EditProfileActivity` / `ChangePasswordActivity` | 修改资料 / 修改密码 | `/api/users/profile`、`/api/users/password` |
| `WalletActivity` | 虚拟账户充值、收支流水、计费规则 | `/api/wallet/**`、`/api/pricing/rules` |
| `StatsActivity` | 本月骑行统计（次数、里程、减碳量、消费） | `/api/orders` + 本地轨迹缓存 |
| `SettingsActivity` | 设置、清除本地轨迹缓存、退出登录 | — |

后端地址在 `bike-android-app/gradle.properties` 中配置（模拟器用 `http://10.0.2.2:8001`，真机填电脑局域网 IP），改完重新编译安装即可，无需改 Java 代码：

```properties
backendBaseUrl=http://10.0.2.2:8001
```

地图为 WebView + 高德 JS API，使用前把 `app/src/main/res/values/strings.xml` 中的 `amap_js_key`（以及 2021-12-02 之后申请 Key 所需的 `amap_js_secret`）替换为自己的 Web 端 Key。运行要求 `minSdk 30`；骑行中由前台服务持续采集轨迹，需授予定位与通知权限。

确保手机与电脑在同一局域网，且防火墙放行 8001 端口。

### 微信小程序运维端

用**微信开发者工具**导入 `campus-bike-miniapp` 目录即可（AppID 可选「测试号」）。

| 页面 | 功能 | 对应接口 |
| --- | --- | --- |
| `pages/login` | 微信授权登录、账号密码登录（首次授权需绑定手机号） | `/auth/wechat/login`、`/auth/wechat/bind`、`/auth/login` |
| `pages/index` | 工作台：运营概览（周转率、故障率、办结率等） | `/api/stats/overview` |
| `pages/dispatch` | 调度建议一键采用、任务创建 / 开始 / 完成 / 取消 | `/api/dispatch/suggest`、`/api/dispatch/tasks` |
| `pages/station` | 站点实时监控、在站车辆与负荷率 | `/api/stations/all` |
| `pages/bike` | 车辆列表、点击变更状态（可用 / 故障 / 送修） | `/api/bikes`、`/api/bikes/{id}/status` |
| `pages/repair` | 工单受理、办结（已修复 / 无法修复）、查看现场照片 | `/api/repairs` |
| `pages/ride` | **用户模式**：扫码开锁（二维码=车辆编号）、开锁前计费确认、骑行中实时费用、还车结算确认与围栏校验 | `/api/bikes`、`/api/orders`、`/api/pricing/rules` |
| `pages/myorder` | **用户模式**：我的骑行订单与账单，待支付补缴、计费明细回溯 | `/api/orders`、`/api/orders/{id}/pay` |
| `pages/wallet` | **用户模式「我的」**：余额、充值、收支流水、计费规则入口 | `/api/wallet/**`、`/api/pricing/rules` |
| `pages/myrepair` | **用户模式**：提交报修（可拍照上传）、我的报修记录 | `/api/repairs?mine=true`、`/api/files/upload` |

> 登录后按角色分流：`role=0` 普通用户进入用户模式（用车/订单/报修/我的），`role=1/2` 运维/管理员进入运维工作台。

配置步骤：

1. `app.js` 中 `globalData.baseUrl` 改为后端地址（真机填电脑局域网 IP，与手机同一 WiFi）
2. 开发者工具「详情 → 本地设置」勾选**不校验合法域名**，否则局域网请求会被拦截
3. 微信登录需在 `application.yml` 配置小程序凭证（也可用环境变量 `WX_APPID` / `WX_SECRET`）：

   ```yaml
   wx:
     appid: ${WX_APPID:}
     secret: ${WX_SECRET:}
   ```

   未配置时点「微信一键登录」会提示「未配置微信凭证」，此时用账号密码登录即可，其余功能不受影响
4. 登录账号需为运维人员（`sys_user.role = 1`），普通用户访问统计等接口会被拦截

### 测试环境位置注入（演示用）

本机 GPS 与校园站点常不在同一城市（例如人在梧州、站点数据在南宁），围栏判定算的是两点直线距离，会出现 316 公里这类永远判不进去的结果。后端提供位置注入开关，开启后**忽略客户端上报的定位**，围栏与禁停区判定统一使用配置坐标：

```yaml
app:
  mock-location:
    enabled: ${MOCK_LOCATION_ENABLED:false}   # 答辩/真机演示时置为 true
    longitude: 108.2913                       # 默认取西校园图书馆站附近（GCJ-02）
    latitude: 22.8437
```

```bash
# 不修改配置文件，启动时临时开启
MOCK_LOCATION_ENABLED=true mvn spring-boot:run
```

开启后小程序通过 `GET /api/config/location`（返回 `{enabled, longitude, latitude}`）读取注入坐标，地图中心、最近站点提示与后端判定保持一致；`/api/parking/check` 的响应同时返回本次判定实际使用的坐标，还车订单落库也记录该坐标。默认 `false`，生产环境保持关闭。

### 高德地图 Key（可选）

地图页需要高德的 **Web 端（JS API）Key**，申请步骤：

1. 到 [高德开放平台](https://console.amap.com) 注册并完成个人开发者认证（免费）
2. 控制台 → 应用管理 → 创建应用 → 添加 Key，服务平台选择 **Web 端(JS API)**
3. 把 Key 填入 `app/src/main/res/values/strings.xml`：

```xml
<string name="amap_js_key">你的Web端Key</string>
<string name="amap_js_secret">配套的安全密钥</string>
```

> 2021-12-02 之后申请的 Key 必须同时填入配套的**安全密钥**（在控制台应用详情里查看），否则地图报 `INVALID_USER_SCODE`。未配置 Key 时地图区域会提示配置，附近站点列表仍可正常使用。地图脚本与瓦片均从高德 CDN 加载，**无需自备服务器**。

## 接口约定

- 除 `/auth/**`、`/health`、`/uploads/**`、`/api/pricing/rules` 外均需携带 `Authorization: Bearer {token}`
- 小程序登录：`POST /auth/wechat/login` 传 `code`，已绑定返回 token，未绑定返回 `{needBind: true, openid}`；再调 `POST /auth/wechat/bind` 绑定手机号
- 统一响应结构：`{ code, msg, data }`，`code = 200` 表示成功
- 角色：`0` 普通用户、`1` 运维人员、`2` 管理员，登录接口返回 `role`

完整接口列表见 [campus-bike-backend/README.md](campus-bike-backend/README.md)。
