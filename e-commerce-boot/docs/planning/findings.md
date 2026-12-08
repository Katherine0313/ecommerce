# 发现与决策

> 本文件只存事实与结论。外部网页 / 搜索内容只写这里，不写进 `task_plan.md`。

## 项目概览

电商微服务项目：微信小程序 + PC 商城（Vue3 + Element Plus）+ 后台管理（Vue3 + ant-design-vue）+ Java 后端（Spring Cloud 多模块）+ Python AI（FastAPI + LangGraph）。三个前端共用一个后端；单店 B2C，不做商家入驻；商品支持多规格（`product_sku` + `sku_spec_rel`），单规格商品的价格/库存直接挂在商品上。

### 技术栈与端口

| 模块 | 技术 | 端口 | 需要环境变量 |
|---|---|---|---|
| gateway | Spring Cloud Gateway | 8080 | 否 |
| auth-service | Spring Boot | 9001 | 是（DB） |
| product-service | Spring Boot | 9003 | 是（DB） |
| order-service | Spring Boot | 9004 | 是（DB） |
| aftersale-service | Spring Boot | 9005 | 是（DB） |
| user-service | Spring Boot | 9006 | 是（DB / 微信） |
| file-service | Spring Boot（空壳） | 9007 | 否（DB） |
| system-service | Spring Boot | 9008 | 是（DB / Redis） |
| ai-service | Python FastAPI + LangGraph | 8000 | 是（DB 只读 / Redis / AI key） |
| Nacos | Docker 容器 | 8848 / 9848 / 9849，控制台 18080 | — |
| MySQL | 本机 MySQL80 | 3306 | — |
| Redis | 本机原生（非 Docker） | 6379 | — |

- 除 gateway 外的 Java 服务都依赖 `common`，启动时校验 `JWT_SECRET`（`JwtProperties` 非空），缺失直接启动失败。
- 生产 MySQL 为 **5.7.44**（本地 8.0），DDL/SQL 必须兼容 5.7。

### 三端划分

| 端 | 身份 | JWT type | 路径前缀 | 说明 |
|---|---|---|---|---|
| 小程序 C | user | `user` | `/api/**` | 启动静默 `wx.login` 换 openid |
| PC 商城 C | user | `user` | `/api/**` | 账号密码 / 手机验证码登录 |
| 后台 B | admin | `admin` | `/api/admin/**` | 账号密码 + 图形验证码 |

小程序与 PC 商城共用 `user` 表与同一套 C 端接口，真正的差异只有**登录入口**和**前端 UI**。

### 服务职责与接口归属（排查先看这里）

| 端 | 服务 | 接口 | 数据表 |
|---|---|---|---|
| 后台管理员 | `auth-service` | `/api/login` `/api/logout` `/api/admin/info` `/api/auth/captcha` `/api/admin/profile/**` | `admin` `admin_role` `admin_menu` `admin_login_log` |
| PC 商城 | `user-service` | `/api/user/login` `/api/user/register` `/api/user/send-code` `/api/user/login-code` | `user` |
| 小程序 | `user-service` | `/api/wxlogin` | `user` |

`auth-service` 只管后台管理员；C 端（PC + 小程序）登录、短信、头像、会员等级都在 `user-service`。所有服务连同一个库 `e_commerce_db`，跨域 join 合法。

## 资源与访问地址

| 项目 | 本地路径 | 说明 |
|---|---|---|
| 小程序 | `D:\study\my-workspace\wechat-workspace\e-commerce-uniapp` | C 端，对应 `/api/**` |
| PC 商城 | `D:\study\my-workspace\wechat-workspace\ecommerce-mall` | Vue3 + Vite SPA |
| 后台前端 | `D:\study\my-workspace\wechat-workspace\e-commerce` | Vue3 + ant-design-vue |
| Python AI | `D:\study\my-workspace\wechat-workspace\ecommerce-python` | FastAPI + LangGraph |
| 后端 | `D:\study\my-workspace\wechat-workspace\e-commerce-boot` | Spring Cloud 多模块 |

- API `https://api.jiemids.com`；后台 `https://www.jiemids.com`；PC 商城 `https://www.xiaojiecpn.com`。
- 接口文档：网关 `/swagger-ui.html`，各服务 `/v3/api-docs`（`SPRINGDOC_ENABLED=true`）。
- 本地配置 `application-dev.yml`（gitignored）；生产配置 `/www/java/.env`。

## 本地开发启动

- 顺序：**Docker → Nacos → Redis → 服务**。Docker 没起 → Nacos 没起 → 8848 无监听 → 服务注册失败、启动不成功。
- Nacos 是 `deploy/docker-compose.dev.yml` 里的容器，只想起它用 `docker compose up -d nacos`；冷启动 20~40 秒，`Test-NetConnection 127.0.0.1 -Port 8848` 通再起服务。
- MySQL 走本机 3306（2026-10-18 已从 Docker 3307 迁回），开发期不需要 compose 里的 mysql 服务。
- Redis 为 Windows 原生版，路径 `D:\Software\tools\redis\Redis-x64-5.0.14.1`，配置文件 `redis.windows.conf`。不起 Redis 时 `/api/categories` 会先等约 2 秒超时再降级查库（不会 500，商品列表/详情不受影响）。
- 最小可用集：`gateway + auth-service + user-service`，测商品再加 `product-service`；启动顺序不强制（gateway 靠 `lb://` 懒解析）。
- 用 jar 启动前先 `mvn -q install -DskipTests`，避免 `target/*.jar` 落后源码（父 pom 未装本地仓库的报错同样用它解决）。
- 关停：`docker compose down`；后端在 IDE 点停止或 Ctrl+C。

| 排查现象 | 大概率原因 |
|---|---|
| `curl 127.0.0.1:8080/...` 连不上 | gateway 没起，或 Docker/Nacos 没起 |
| 日志停在注册阶段、报 Nacos 连接失败 | Docker Desktop / Nacos 容器没起 |
| `DB_USERNAME` 占位符解析失败 | 环境变量没设（清单见 `docs/env.md`） |
| `/api/categories` 返回慢（约 2s） | Redis 没起，已被降级回源兜住 |

## 架构与命名约定

- **按业务模块建包，不按端建包**；包内分 `controller/service/mapper/entity/dto/vo`，数据多端共用，靠接口分层与字段裁剪区分。
- 服务内部仍沿用：C 端 `User*` 前缀（`/api/**`，小程序与 PC 商城共用），后台 `Admin*` 前缀（`/api/admin/**`），登录入口再按渠道分 `WxLoginController` / `PcLoginController`。
- 分层拆分：`entity`/`mapper` 共用；`service`/`controller`/`dto`/`vo` 按「C 端 / 后台」拆（后台可见成本价、库存）。
- 身份模块是例外：`user` 与 `admin` 两个实体、两张表、两套登录方式，独立建模块。
- **依赖注入（2026-11-21）**：默认 `@Resource` 字段注入，特殊需要可用 `@Autowired`，**不再新增构造器注入**；改到的旧类顺手删掉仅为注入写的构造器与 `final`，无关旧类不做批量重构。
- 表名保持现状，不改若依风格 `sys_user` 系（2026-11-01 决定，改动面 107 个 Java 文件 + 98 处前端路径，收益只有命名风格）。
- 项目不用 `@ConditionalOnMissingBean`：各服务靠 `scanBasePackages = "ecommerce"` 装配，common 不是自动配置 jar，该注解在普通 `@Component` 上求值时机不对。

## 接口与 API 约定

- 响应统一 `Result<T>`：`success`/`data`/`message`/`code`；**HTTP 状态码真实返回**（200/400/401/403/404/413/500），不要旧的「HTTP 恒 200」写法。
- 分页返回 `Result<PageVO<T>>`（list/total/page/pageSize），前端读 `res.data.data.*`。
- 字段驼峰为主，**商品模块例外**：`AdminProductVO/AdminProductDTO` 用 `@JsonNaming(SnakeCase)`；订单/库存/用户统计为驼峰。
- 时间字段 `LocalDateTime` + `@JsonFormat("yyyy-MM-dd HH:mm:ss")`，VO 用 `createdAt/updatedAt`；日期筛选收 `dateField/startDate/endDate`，`dateField` 走白名单防注入。
- **免登录清单唯一来源** `WebMvcConfig.EXCLUDE_AUTH_PATHS`：拦截器豁免与文档补全读同一份（支持 `/api/products/**` 前缀），新增免登录接口只改这一处。
- **公共失败响应全局注入**：`OpenApiConfig#commonFailureResponsesCustomizer` 统一注入 400（所有接口）、401/403（需登录接口）、500（所有接口）、413（仅 `multipart/form-data` 接口），响应体统一 `ResultVoid`；Controller 上不写 `@ApiResponse`。
- 上传接口必须声明 `consumes = MediaType.MULTIPART_FORM_DATA_VALUE`，否则 springdoc 画成 JSON、413 注入也失效。
- 写 `@ApiResponses` 的两个坑：方法上写了就不自动补 200（需显式 `useReturnTypeSchema = true`）；手写失败码不给 `content` 会被返回值类型填充，失败响应体一律交给全局注入器。
- 用 `GlobalOpenApiCustomizer` 而非 `OpenApiCustomizer`（后者按分组各跑一次会重复注入）。

## 上传与文件路径

- 头像/商品图存相对路径，返回时拼完整 URL；类型白名单 png/jpeg/gif/webp，上限 2MB / 3MB，超限统一 413。上传逻辑在 product-service（`UploadServiceImpl`），头像在 user-service；file-service 只有启动类。
- 商品图路径 `/image/upload/{id}.webp`：`WebMvcConfig` 优先读 `upload/image/opt/`（压缩图），缺失回落原图；分类图同为 webp。
- **换商品图必须同时改 URL 加 `?v=<日期>`**：`/image/**` 响应头是 `Cache-Control: public, immutable, max-age=31536000`，客户端一年不回源。2026-10-31 原地覆盖 136 个商品图（文件名不变）导致老用户长期看旧图；已给 `products.image` 补版本号（`?v=20261030` 等）。只改文件不改 URL = 用户一年看不到新图。
- 小程序图片缓存按微信账号分区，「换微信号看到新图」是客户端本地缓存，不是账号问题。
- **图片规格唯一出处** `e-commerce/src/utils/image-spec.js`，目标尺寸 = 展示像素 × 2（retina），统一输出 webp（quality 0.82，保留透明通道），gif 跳过：

| type | 目标尺寸 | 适配 |
|---|---|---|
| banner position=1 小程序首页 | 750×375 | cover |
| banner position=2 小程序分类页 | 750×200 | cover |
| banner position=11 PC 首页 | 1600×700 | cover |
| article 封面 | 1200×675 | cover |
| category 分类图 | 400×400 | cover |
| upload 商品主图 | 800×800 | contain + 白底 |
| body 正文图 | 最长边 1200 | contain |
| after-sale 凭证图 | 最长边 1200 | contain |
| review 评价晒图 | 最长边 800 | contain |

- `cover` = 填满画幅裁切居中；`contain` = 等比塞入留白不裁。方形图传宽幅位会被裁，属设计取舍。
- 后端只做体积兜底（图片 5MB / 视频 50MB），**不做图像处理**；压缩全在前端 canvas。
- 已知遗留：头像上传目录仍硬编码 `upload/avatar/`，未抽成配置项（不阻塞）。

## 数据库与 SQL 约定

### 硬规则：本地库变更必须同步生产（2026-11-05）

> 用户原话：「执行了本地的更改数据库之后，一定要同步到线上。」这是发版流程的一部分。

- **代码发版 ≠ 数据同步**：`release.sh` 只推镜像、`release-web.sh` 只推前端 dist，本地 MySQL（本机 3306）与生产 MySQL（服务器内 127.0.0.1:3306）是两台独立实例。
- 任何 DDL / DML / 种子数据在本地执行完，必须**立刻在生产执行同一份脚本并核对结果**（行数、关键字段、指纹），不能只看「脚本没报错」。
- 执行前先备份生产：`/www/backup/e_commerce_db_<日期>_<时间>.sql`，确认文件含 `Dump completed`。
- 执行方式优先不落盘：`ssh ecommerce "mysql ... < xxx.sql"`；或 `scp` 到 `/www/java/sql/` 后跑 `bash deploy/run-sql-prod.sh`（从 `/www/java/.env` 读账号）。
- 脚本必须幂等：`CREATE TABLE IF NOT EXISTS`、`INSERT ... ON DUPLICATE KEY UPDATE`、先查 `information_schema` 再 `ALTER`。
- 改了缓存类数据要重启或等 TTL：AI 知识库 60 秒内存缓存（`KB_CACHE_TTL`）、Redis 分类树 30 分钟。
- **方向原则**：结构缺陷（缺表/缺列/缺索引）以本地为准往生产补；运营配置（分类推荐、标签绑定、Banner、活动）以生产为准往本地对齐 —— 谁是人手工改的，就以谁为准。
- 反例：2026-11-05 只导了本地知识库，生产 `kb_qa` 一直 0 条，线上 AI 客服全部走兜底。

### 本地 ↔ 生产一致性核对

- 字段比 `information_schema.COLUMNS`，本地 8.0 与生产 5.7 的 `bigint` / `bigint(20)` 等展示宽度差异要先归一化再比。
- 索引比 `information_schema.STATISTICS` 的集合（两边 collation 不同会导致 `ORDER BY` 行序不同，不能比序列）。
- 配置类表用 `MD5(GROUP_CONCAT(CONCAT_WS('|',列...) ORDER BY 主键))` 指纹逐行比，先 `SET SESSION group_concat_max_len = 1048576`（默认 1024 会截断）。

### 表结构与字符集

- 软删统一 `is_deleted`（不用 `deleted` / `del_flag`）；时间列 `create_time`/`update_time`（无 creator/updater/tenant_id）；排序列 `sort_order`，状态 `status` 0/1，布尔用 tinyint。
- 字符集一律 `utf8mb4_general_ci`（生产 5.7 不支持 `0900_ai_ci`）。
- 表命名按业务域前缀：`ai_*`（AI）、`promotion_*`、`coupon_*`、`after_sale*`、`admin_*`；`stock_alert` 只存库存预警配置，当前库存仍在 `products.stock`。
- 项目**没有字典表**，枚举放代码常量（如 `BannerConstants`）。
- 时间戳一律 Java 传 `LocalDateTime.now()`，**禁止 MySQL `NOW()`**（服务器时区 UTC，差 8 小时）。
- 计数与统计：按天必须 `GROUP BY DATE_FORMAT(pay_at, '%Y-%m-%d')`，条件带 `is_deleted=0`；`countXxx` 与 `listXxx` 必须同筛选条件。
- 本地 8.0 的 `information_schema.TABLES` 有统计缓存，查 `AUTO_INCREMENT` 前先 `SET SESSION information_schema_stats_expiry = 0`。
- 后台账号软删（2026-11-01）：`is_deleted=1` + `status=0`，四处查询（`findByUsername`/`findById`/`listAdmins`/`countAdmins`）必须都带 `is_deleted=0`；用户名唯一性检查用含删除的查询，提示「用户名已被删除的账号占用」。超管 `id=1` 与当前登录账号禁止删除（前后端双校验）。

### 缓存约定（2026-11-16 / 2026-11-21）

- **key / TTL 集中在 `common/ecommerce/cache`**：`CacheKeys`（前缀常量，按 C 端 / 后台 / 公共服务 / 监控分组）+ `CacheTtl`（`Duration`）。`CacheKeys` 只存前缀，后缀在使用处拼（`("category:parent:" + "%d").formatted(id)`），禁止混用 `%d` 与 `+` 拼接。
- 商品缓存：详情/标签 TTL 2min、全量列表 60s、首页 feed 60s；商品不存在写空值哨兵 `"NULL"` 防穿透。清理走 `ProductCacheEvictor`：库存变动在**事务提交后**删详情（`afterCommit`，只删详情不删列表）；新增商品删列表；改/删商品删详情 + 列表。
- 首页 feed 真分页 `GET /api/products/feed`：推荐置顶 + 其余按 id 补齐去重，id 顺序存 `HOME_FEED_IDS`（60s）保证翻页稳定。
- 所有缓存读异常 catch 降级查库，写失败只 warn，不影响主流程（分类树同口径）。
- 删公开常量前必须全局 grep 确认 0 引用；集中化时若 key 的「值」被顺手改名属于行为变更，必须单独说明（已发生：`monitor:alert:since:` → `monitor:server:alert_since:`、`monitor:db:status:last` → `monitor:db:qps`，旧 key 靠 1 天 TTL 自然过期）。

## 认证与安全

### 后台登录

- 图形验证码：`GET /api/auth/captcha` 返回 `captchaId` + base64 PNG，答案存 Redis `auth:captcha:{id}`，**TTL 300 秒**（2026-11-14 修正：曾因误删 TTL 变成永不过期），校验后立即删除（一次性）。`POST /api/login` 必须带 `captchaId/captchaCode`。
- 登录方法顺序保持现状：参数判空 → 锁定检查 → 验证码 → 查库验密 → 失败计数 → 停用检查 → 签发 token。**先验验证码再查库**（否决「查库提前」方案：会变成 DB 放大器，且破坏验证码一次性语义）。
- 失败锁定：`auth.login.max-fail-count=5`、`auth.login.lock-minutes=10`（yml / 环境变量）；Redis key `auth:login:fail:{username小写}:{ip}`，达 5 次返回 429「登录失败次数已超过 5 次，已被锁定，请 10 分钟之后再试」，成功登录清零；**验证码错误不计数**；IP 优先 `CF-Connecting-IP`，其次 `X-Forwarded-For`/`X-Real-IP`。
- **实测结论（2026-11-03）**：锁定机制本身正常。第 1~4 次 401、第 5 次 429，锁定后正确密码仍 429（须等满 10 分钟）；只看「验证码错误」时计数 key 为空、永远锁不上，这是观感错觉而非 bug。
- 后台 token 存 **sessionStorage**（2026-11-01）：关标签页/浏览器即登出，同标签刷新保持登录；C 端仍用 localStorage，「记住密码」用 localStorage 30 天。
- 尚未处理：登录页生产环境预填默认弱口令、`admin.password` 明文存储/比较（公开仓库前必须先改生产超管密码）。
- 令牌失效：Redis `auth:admin:invalid-before:{adminId}`（epoch 秒，TTL = `jwt.expire + 60`），`JwtInterceptor` 比较 `iat < 失效点` 返回 401；账号角色/状态/重置密码、角色菜单、菜单 perms 变化在事务提交后写标记；超管不参与批量失效。`iat` 秒级精度，同秒最多延迟 1 秒；Redis 异常 fail-open。

### 已知安全风险（均暂不修，见风险表）

- **时序侧信道**：账号不存在时 `admin == null` 短路，不跑 BCrypt，比密码错快约 100ms，可枚举管理员用户名。修法：不存在时也跑一次 dummy BCrypt。
- **IP 维度限流缺失**：锁定按 `username+ip` 计，一个 IP 遍历大量用户名、每组合只错 1 次永不触发，还会堆爆 Redis key。需加 `auth:login:fail:ip:{ip}`（如 20 次/分钟），账号不存在也计入。
- **验证码异常处理**：`get` 成功但 `delete` 抛异常会整段 catch 成 500，验证码未被消费可重放；应把读失败与删失败分级。
- **验证码失败不计入锁定额度**（2026-11-03 实测确认，维持现状）。
- 上传无频率限制；上传落本地磁盘（多实例不共享）；`/image/**` 无鉴权，售后凭证图可被公开访问。

## 业务决策

### 单店模式（2026-10-29）

多租户沙箱已下线：无 `shop-service`、JWT 不含 `shopId`、18 张业务表无 `shop_id`、`shops` 表已删。后台店铺名来自静态 `src/utils/shop.js`（`VITE_SHOP_NAME`，默认「杰米小店」），小程序登录只传 `code`。

### 支付与订单

- 不接真实微信支付（2026-10-30 决定）：`payOrder` 保持 mock 直接推进状态，不做 JSAPI/回调/查单/对账/`pay_record`，付费 VIP 取消。
- 下单同一事务：查商品 → 乐观锁扣库存（`stock >= quantity`）→ 写订单/明细 → 清购物车；Redis 幂等键防重复下单。
- 状态机：1 待付款 → 3 待发货 → 4 已发货 → 5 已完成，6 已取消；取消/超时恢复库存，已支付未发货取消自动生成整单退款售后单。
- **2 待确认收款已退役**（2026-11-04）：生产曾积压 63 单卡在 2；现支付成功直接进 3，code 位保留。副作用：`orders.pay_at` 改到 status=3 写入（漏改会让营业额归零）；`orders.confirm_at` 已删列；PC 商城「确认收货」改调 `/orders/{id}/finish`。
- 定时任务：每分钟扫超时待付款订单取消并恢复库存；发货满 7 天自动完成。
- 营业额口径：实收（`pay_at` 区间 `pay_amount` 合计）− 退款（refunded 售后 `refund_amount`），退款跟原订单 `pay_at` 归属，实收/退款都含取消订单。
- 物流轨迹是假数据（与支付 mock 同理），快递公司与单号是发货时写入的真实值，轨迹按订单 id 当种子生成；三端共用 `order-service/support/LogisticsBuilder`，节点时间以整点为基准滚动（`now(整点) - 6h/6h/6h/4h`），保证三端逐字一致。快递公司名读字典表 `delivery_express`。

### 促销 / 优惠券 / 秒杀

- 促销（2026-10-30）：三层改价模型「改商品价 → 改商品小计 → 改订单金额」；v1 做限时折扣、新用户专享、满额减、满额折，拼团不做，秒杀另列。表 `promotion` / `promotion_item` / `promotion_rule` / `promotion_usage`，`orders` 加 `original_amount/discount_amount`，`order_items` 加 `original_price/discount_amount`。活动状态不落库（`start_time/end_time` + Java 传入 now 推导），`manual_status=1` 表示运营提前结束。算价 `common/promotion/PromotionCalculator` 纯函数，`POST /api/orders/quote` 实时报价不落库。
- 优惠券（2026-10-30）：归属 **order-service**（模板/用户券/核销同域，保证下单支付取消退款同事务）。表 `coupon_template` / `coupon_scope` / `user_coupon`。规则：满减 / 折扣（可封顶）；范围全场/分类（含子分类）/商品；每人限领 1 张；一笔订单一张券；券与直减/满减可叠加，门槛按促销后金额判断，保险不参与优惠。并发靠唯一键 + 原子扣减/锁券，取消/超时退回，整单退款返还已用券（**后台售后退款暂未返还券**，留 P1.5）。
- **C 端券状态 5 种**：`AVAILABLE` / `NOT_STARTED` / `LOCKED` / `USED` / `EXPIRED`。小程序一次拉全量、页签本地过滤，「可使用」页签收纳前三种，避免后台发的券「凭空消失」。
- 定向发券必须校验用户存在（不存在返回 400）；「我的」页券数量 = 未用掉的券（`AVAILABLE + NOT_STARTED + LOCKED`）。
- 秒杀（2026-11-21，一期完成）：不建独立场次表，秒杀 = 券的一种发放方式（`issue_type=SECKILL`），复用券模板/用户券/范围模型。`coupon` 加 `issue_type` / `seckill_price` / `seckill_begin_time` / `seckill_end_time` / `version`，新建 `coupon_seckill_order`、`coupon_seckill_refund`。库存走 `coupon.total_quantity` 乐观锁（`WHERE version=? AND total_quantity>0`），冲突重试 3 次，未上 Redis 预扣。订单状态 1 待支付 / 2 已支付 / 3 已取消 / 4 已退款，用户券新增 `REFUNDED`。一期只允许 `UNUSED` 券退款且不回补库存；超时 15 分钟由动态任务 `closeExpiredCouponSeckillOrders` 关单回补。**秒杀券只能是代金券**（`type=FIXED`，强制无门槛），`type=DISCOUNT` 会被 400 拒绝。
- **国家补贴（2026-11-07）**：复用优惠券体系，不建独立补贴表；补贴 = 一张 10% 折扣券，用户在结算页手动勾选，不自动抵扣。`GET /api/coupons/product/{productId}/subsidy` 可选登录，返回 `ProductSubsidyVO` 驱动前端按钮状态。

### 会员 / 增值保障

- 会员（2026-10-30）：成长值等级 + 等级标识 + 会员专享券，不做积分 / 付费 VIP / 会员价 / 生日券 / 浏览记录。表 `member_level`（4 档 0/500/2000/5000）；`user` 加 `member_level_id/growth_value/total_paid_amount/paid_order_count`；`coupon_template` 加 `min_member_level`。成长值 = 已支付实付 − 已退款（1 元 = 1 点、向下取整、打开会员中心时重算回写），等级只升不降，无定时任务。**没有积分体系**，文案不得承诺积分兑换/抵现。
- 增值保障（2026-10-31）：规则唯一处 `common/insurance/InsurancePolicy`。售价 < 300 元不出；数码配件类目（701~704）不出；「电池无忧」排除 401/402/403/801/803；费用 = 全面保修售价 1%、一年意外保 2%、电池无忧固定 20 元。`GET /api/products/{id}` 返回 `insuranceOptions`，按最终展示价（含活动价）计价。order-service 不再采信前端传的保障明细，由 `InsuranceReviewer` 按同一规则复核重算。

### 移动端适配（2026-11-07）

- 移动端首页只保留一级分类图标行，移除二级分类平铺。
- 商品详情窄屏：底部固定购买栏 + 必须预留 `env(safe-area-inset-bottom)`；窄屏隐藏页内购买按钮，宽屏隐藏固定栏；`MobileTabBar` 同样用安全区变量。
- Element Plus 2.14.x 坑：`el-rate` 只支持 `model-value`，误用 `value` 评分恒 0 分；disabled 模式显式指定 `disabled-void-color`。

### 统计口径

- **工作台「用户增长」**：`/api/admin/users/statistics` → `countNewUsersByBucket` / `countTotalUsers`，同表同过滤 `is_deleted=0`。`newUsers` = 每桶新增（增量），`totalUsers` = 未注销总数（存量），`cumulativeUsers` = 存量累计（末值恒等于 totalUsers）。图表**共用一根纵轴**：总量走折线、每日新增走柱状（双轴是视觉误导，曾误判「新增超过总量」）。
- **Excel 经营报表的「新用户」是当天下单的新用户**（按订单 `user_id` 去重），与工作台的新注册用户口径不同，别混。
- 工作台接口失败时前端显示「用户统计加载失败」错误态，不再伪装成「暂无数据」。

### AI 客服架构与工具权限

- **按端分工**：商城 H5 接大模型（推荐/订单售后查询/客服问答）；后台面向运营（角色配置/工具管理/知识库/文案生成）；**小程序客服维持纯知识库检索，不接大模型**。
- 架构：两端共用一套 LangGraph 编排（`ecommerce-python`），仅工具集/知识库/系统提示词不同；请求经 Java 网关 JWT 鉴权后转发（商城带 `user_id`、后台带 `admin_id`，`source` 区分来源）。
- 表统一 `ai_` 前缀；`kb_qa`/`kb_miss` 已改名 `ai_kb_qa`/`ai_kb_miss`（生产共 11 张 `ai_` 表）。
- 工具 = Function Calling：`ai_tool` 只存元数据/开关/权限，执行逻辑由实现 `AiToolHandler` 的 Java 类完成；权限是**两层交集**（角色绑定工具 ∩ 用户 JWT 权限码 ∩ `ai_tool.scope`），不满足则不下发给模型。好物推荐必须查真实库，禁止模型编价格/库存。
- 系统提示词 = `角色.system_message + _TOOL_RULES`；`ai_chat_conversation.system_message` 只存原始提示词，不写规则（否则历史会话带过期规则回放）。
- `intent` 是关键词前置路由（`chat` / `danger` / `llm`），不是模型分类；订单类问题靠 `_TOOL_RULES` 约束模型调工具。
- 危险写工具不直接落库：`update_product` 只产出 pending action（SSE `confirm`），前端确认后才执行。
- 内部接口 `/internal/ai/**` 由 `InternalApiInterceptor` 校验 `X-Internal-Token`，**fail-closed**（未配置一律 503 / Python 侧直接抛错，无默认值）。本地用 `local-dev-internal-token`，生产 48 位随机串。
- SSE：工具调用阶段不流式，拿到结果后流式输出；网关/nginx 关缓冲、超时放宽 120 秒。
- 生产 ai-service 配置全部来自 compose 的 `env_file: .env`，`AI_INTERNAL_BASE_URL=http://gateway:8080`（容器内 localhost 指向自身）。改 common（拦截器/WebMvcConfig）或网关路由时，gateway/product/order/aftersale/ai 五个服务都要重发。

## 关键实现口径

### 首页与商品

- `GET /api/home` 一次返回分类 + 猜你喜欢；分类走 Redis 缓存（单父分类一个 key，TTL 30 分钟，故障降级查库）。
- 热门推荐 `GET /api/products/hot?limit=&excludeIds=`：优先 `categories.recommend=1`（含父分类）的上架商品随机排序，不足用随机上架商品补齐并排除已选；小程序首屏与下拉刷新共用。
- 「猜你喜欢」的 Python 推荐服务已下线（2026-11-21，阶段 44），改 `listRandomProducts` 随机上架商品兜底。
- C 端分页 `GET /api/products/page`（page/pageSize/categoryId/keyword/brand/minPrice/maxPrice/sort），返回 `PageVO<ProductVO>`，pageSize clamp 60、sort 走白名单；旧 `/api/products` 仍返回数组，SQL 加 `LIMIT 200` 兜底。
- `products.specs` 是有序 JSON 数组 `[{"name","value"}]`，实体 String、VO/DTO 用 `List<SpecItemVO>`，`ProductSpecsCodec` 编解码；与 `description`（文案）、`body`（富文本）并列。`products.description` 已改名 `title`（主标题），`sub_title` 保留；order-service 商品快照用 `title AS description` 兼容购物车表。
- 分类为 8 个一级 / 21 个二级；`listOnSaleByCategory` 用 `category_id IN (SELECT id ... id=? OR parent_id=?)`，一级/二级都能过滤。

### 售后

- **状态机唯一真相**：`aftersale-service/support/AfterSaleTransitions`（类型 + 当前状态 + 目标状态 → `operate_type` + 按钮文案 + 条件），`AfterSaleVO.availableActions` 下发「当前能按哪几个按钮」，前端不再自己维护状态表。
- `operate_type` 与 `after_status` 一一对应：`AfterSaleOperateTypeEnum`（9 项）只描述「做了什么」，目标状态由状态机给出。
- **两张日志表别混**：`after_sale_log`（售后变更流水，同步、同事务、不能缺条，切面在事务最内层）；`operation_log`（通用审计，异步线程池，写失败只 warn）。
- `content` 是买家可见的公开说明，`merchant_remark` 是商家内部备注**只在后台接口返回**。
- 售后主表无 `user_id`，C 端归属靠 `LEFT JOIN orders` 的 `o.user_id`；子表按 `after_sale_id` 关联。
- 审核时间戳：refunding/returning→`review_at`、rejected→`rejected_at`、refunded→`refund_at` + `refunded_at` 同刻、exchanging→`exchange_at`、exchanged→`exchanged_at`；`refund_confirming` 已于 2026-11-03 删除（不接真实支付，没有「等款到账」状态）。
- 收藏唯一键 `(user_id, product_id)`，`ON DUPLICATE KEY UPDATE id=id` 幂等；下架商品仍返回（前端打标）。反馈类型白名单 suggestion/product/order/other，内容 5~1000 字，截图最多 6 张且必须是 `/image/feedback/` 相对路径。

### 后台对接

- 后台写操作走 `/api/admin/**`；混用 `/api/products` 会撞免登录白名单。
- `admin_menu` 表**不驱动前端菜单渲染**：前端是 `router/index.js` 静态表 + `buildMenu()` 按 `meta.permission` 过滤，**两处都要改**，`path` 与 `perms` 必须一致。
- 商品评价：表 `product_reviews` 在 order-service；真实评价**整条只读**（只能回复/隐藏/删除，内容/星级/标签/图片不可改），虚拟评价 `order_id=0`、`user_id=0`、`created_by=admin.id`；C 端只返回 `status=1 AND is_deleted=0`，昵称脱敏、系统评价打标。
- 后台表格不要给所有列写 `width`（colgroup 会导致右侧留白或内容挤行）；操作列条件按钮缺失时用固定 grid + 空占位补齐。

### 客服知识库

- 运行时读 MySQL，不读 Excel：`docs/QandA.xlsx` → `ecommerce-python/scripts/import_kb.py` → `kb_qa` → ai-service 内存缓存 60 秒。改了内容没生效的三层原因：未执行导入、缓存未到期、本地库与生产库不是同一实例。
- `kb_qa` 唯一键 `(category, question)`，Excel 532 行去重后 519 条；`kb_miss` 记未命中。寒暄类分数低于阈值走兜底是设计如此。
- 旧库仍有与现状矛盾的答案（积分、价保、优惠券可叠加），项目实际没有这些能力，待修订。

## 线上事故

- **2026-10-31 PC 商城首页 404**：浏览器看到 nginx 404，DevTools 却是 200（404 页是静态文件）。根因：EdgeOne 回源走 HTTPS，而 `html_xiaojiecpn.com.conf` 只有 `listen 80`，宝塔保存站点配置时重写了该文件、冲掉了 443 站点块。处置：在主 conf 末尾追加 443 server 块（复用证书 + `include extension/xiaojiecpn.com/*.conf`）后 reload；边缘旧缓存等 TTL 自然回源。规矩：宝塔托管站点必须打开 SSL 开关，否则下次保存又掉 443。
- **2026-10-31 后台子路由 404**：`/goods/list`、`/login`、`/system/users` 全部 404（首页正常）。根因：Vue3 history 路由但主 conf 没有 SPA 回落。处置：新建 `extension/jiemids.com/spa.conf`（`location / { try_files $uri $uri/ /index.html; }`），放 extension 目录防宝塔重写。
- **2026-11-01 后台 WebSocket 来单提醒连不上**：公网 `wss://www.jiemids.com/ws/order` 400，网关直连同 token 却 101。根因：EdgeOne 回源剥掉 `Upgrade` 头（hop-by-hop），nginx 的 `$http_upgrade` 为空，Spring 判握手残缺。处置：`proxy_set_header Upgrade websocket;` 写死，并把 `/ws/` location 移到 `extension/jiemids.com/ws.conf`。规矩：源站日志 400 = 握手残缺、101 = 升级成功、499 = 连接后关闭；EdgeOne 仍建议开 WebSocket 加速。
- **2026-12-04 商城 `/swiper` 图片 403**：手工用 root 上传的静态文件落成 `root:root 600`，nginx（www 用户）读不了。处置：`chown -R www:www` + 文件 644 / 目录 755 归一化，同类 `region/*.json`、`erp` 图片一并修完。规矩：手工上传到 `/www/wwwroot/**` 必须 `chown www:www` + `chmod 644`；扫描 `find /www/wwwroot -type f ! -user www -printf %u:%g:%m:%p\n`。
- **2026-11-07 生产下单 500「库存扣减失败」**：服务器 compose 漏配 `STOCK_INTERNAL_URL`，容器内 `localhost` 指向自身 → Connection refused。处置：用仓库 `deploy/docker-compose.yml` 覆盖并 `--force-recreate` 重建 order/aftersale。规矩：新增 `*_URL` / 密钥类变量必须同步本地 yml、仓库 compose、服务器 compose 三处并容器内实测。

## 发布与部署

- TCR：`ccr.ccs.tencentyun.com`，命名空间 `jiemi-ecommerce`，8 个仓库（7 Java + ai-service）。
- 服务器 `/www/java`，SSH 别名 `ecommerce`（私钥 `~/.ssh/ecommerce.pem`，服务器地址不写入仓库）。
- 后端发布：`./deploy/release.sh <svc>`（Maven → docker build/push → SSH pull + `compose up -d --no-build --no-deps`），支持 `--dry-run`、`--rollback <tag>`。
- **发布顺序**：product → order → aftersale → user → ai → 后台前端 → gateway → **auth 最后**（auth 停止签发旧 claim 后旧服务会拒绝新 token）。
- 两个前端站点必须用各自脚本（2026-10-31 起固定）：

| 站点 | 域名 | 站点目录 | 前端工程 | 发布命令 |
|---|---|---|---|---|
| 后台管理端 | www.jiemids.com | `/www/wwwroot/jiemids.com` | `../e-commerce` | `./deploy/release-web.sh` |
| PC 商城 | www.xiaojiecpn.com | `/www/wwwroot/xiaojiecpn.com` | `../ecommerce-mall` | `./deploy/release-mall.sh` |

- 两个脚本底层都是 `release-web.sh`，靠 `WEB_DIR`/`WEB_ROOT` 区分；漏带环境变量会发错站点（2026-10-31 已踩过一次）。`release-mall.sh` 已写死并加工程目录校验。
- compose 每个服务同时有 `image:` 和 `build:`；服务器必须 `--no-build`。`docker-compose.override.yml` 由 `release.sh` 生成，全量 `up -d` 不要带新 TAG。
- `upload` 是宿主机目录 `/www/java/upload`，bind mount 到 product/user，需单独备份。
- 后台前端发布保留 `.env/.htaccess/.user.ini/.well-known/public`，自动留 3 份备份。

### 服务器 `/www/java` 备份规则（禁止时间戳备份）

- 不要在服务器上做带时间戳备份（`.env.bak-20261108-xxx` 这类）；2026-11-21 清理时堆积了 6 个 `.env.bak-*` + 6 个 `docker-compose.yml.bak-*`，已全部删除。
- `docker-compose.yml`、`nginx-api.conf`、`deploy/*.sh` 不备份（git 有历史）。
- `.env` 最多留 1 份固定名 `.env.prev`（覆盖式），确认生效后立即删除；真正归档放本地密码库。
- `docker-compose.override.yml` 由 `release.sh` 自动生成，不手动备份。
- 该目录只应保留：`.env`、`docker-compose.yml`、`docker-compose.override.yml`、`nginx-api.conf`、`sql/`、`upload/`、`redis-data/`、各服务目录、运维脚本。

### `.env` 生效方式与禁忌

- 容器环境变量来自 compose 的 `env_file: .env`，**只在创建容器时读一次**；改完必须 `docker compose up -d --no-build --no-deps --force-recreate <服务>`，`docker restart` 不会重新读。
- `release.sh` 只 pull + up，**从不上传 `.env`**（gitignore）；服务器 `.env` 必须手动维护，本地改了不代表生产改了。
- **`.env` 值里禁止出现反引号**：曾被反引号包裹 `OPENAI_BASE_URL` / `AI_INTERNAL_BASE_URL`，Python 原样读取 → 非法 URL，AI 客服/生图不可用。
- 短信变量固定四个：`SMS_ACCESS_KEY_ID` / `SMS_ACCESS_KEY_SECRET` / `SMS_SIGN_NAME` / `SMS_TEMPLATE_CODE`，缺任一 → 500「短信发送失败」。排查先 `docker exec user-service printenv | grep -E '^SMS_'`。

### 网关路由与跨服务调用

- 网关 `gateway/src/main/resources/application.yml` 按业务域分组（`Path` 具名谓词 + `patterns`）。**新增接口必须补到所属服务分组**，漏配会掉进 `/api/**` 兜底（→ user-service），表现为 **404 而不是 405**（曾发生：`/api/admin/coupon-seckill-refunds`）。
- 唯一硬约束：兜底 `/api/**` 必须排在所有业务路由之后。product-service 规则在 order-service 之前，C 端评价路径因此用 `/api/reviews/product/{productId}`，不要以 `/api/products` 开头。
- 跨服务 HTTP 调用（→ product-service `/internal/stock-write`）地址必须环境变量化：`STOCK_INTERNAL_URL`，yml 默认 `http://localhost:9003/...` 仅供本地，compose 配 `http://product-service:9003/internal/stock-write`。
- 新增 `*_URL` / 密钥类变量必须同步三处：本地 yml 默认值、`deploy/docker-compose.yml`、服务器 compose；重建容器并容器内实测。

### 线上巡检

- `deploy/healthcheck.sh` 检查商城首页、商城接口、商城静态资源、后台、小程序两个接口。
- 商城首页故意不做 cache-buster（按用户实际 URL 检查，2026-10-31「源站好、线上坏」只有这个视角测得出）；接口类才加时间戳绕缓存。
- 告警走企业微信/钉钉机器人（`healthcheck.env` 的 `HEALTHCHECK_WEBHOOK`），未配置只写 `/www/logs/healthcheck.log`；连续失败 2 次才告警。

## 已知风险 / 遗留

| 风险 | 影响 | 处置 |
|---|---|---|
| `JwtInterceptor.afterCompletion` 鉴权失败时不执行，ThreadLocal 未清 | 线程复用可能读到上个 userId | 用户决定暂不修 |
| `user.openid` 排序规则大小写不敏感 | 理论上登录串号 | 用户决定暂不修 |
| 数据库凭据曾进 git 历史，MySQL 侧明文密码未处理 | 凭据泄露面 | 配置已移出版本库；2026-11-13 转公开前已重写 git 历史，生产库密码与 `WECHAT_SECRET` 仍需在服务端轮换 |
| `CorsConfig` 放开所有来源 + allowCredentials | 仅开发期可接受 | 生产需收紧 |
| 未支付订阅消息 | 代码已完成、服务已部署 | 小程序发行后验证推送 |
| 公网延迟 ~0.9s（EdgeOne 跨境链路） | 用户体验 | 待决定是否 DNS-only 直连 |
| Python `/recommend` 推荐服务已下线（2026-11-21，阶段 44） | 首页猜你喜欢改 `listRandomProducts` 随机兜底 | 已删除 RecommendController/Service + `CacheKeys.RECOMMEND` + compose 的 `RECOMMEND_BASE_URL` |
| `user.id_number` 空列 | 代码不引用 | 待手动 DROP，不阻塞 |
| 宝塔托管的 `html_xiaojiecpn.com.conf` 会被重写 | 冲掉 443 SSL 块 → 商城首页 404 | 2026-10-31 已补 443 块；**需在宝塔打开该站点 SSL 开关**，否则复发 |
| 后台 jiemids.com 缺 SPA 回落 | history 路由刷新即 404 | 2026-10-31 已在 `extension/jiemids.com/spa.conf` 加 `try_files` |
| 登录失败**时序侧信道**：账号不存在时短路不跑 BCrypt，快约 100ms | 可枚举管理员用户名 | **2026-11-03 决定暂不改**；修法：不存在时也跑 dummy BCrypt |
| 锁定按 `username+ip` 计，挡不住一个 IP 遍历用户名 | 每组合只错 1 次永不锁定，还能堆爆 Redis key | **2026-11-03 决定暂不改**；需补 IP 维度限流（如 20 次/分钟） |
| 验证码 `get` 成功但 `delete` 抛异常 → 整段 catch 成 500 | 正确验证码报「服务不可用」，且可重放 | **2026-11-03 决定暂不改**；读写失败应分级 |
| 验证码校验失败**不计入**登录失败计数 | 连续输错验证码时「锁不上」 | **2026-11-03 实测确认，维持现状** |
| 上传接口**无频率限制** | 单用户可无限上传刷爆磁盘 | **2026-11-07 决定暂不做**；待做时用 Redis 按 userId 限流 |
| 上传文件落**本地磁盘** | 多实例时 A 上传的图 B 访问不到 | **2026-11-07 决定暂不做**；生产单实例，**扩容前必须改对象存储或共享卷** |
| `/image/**` 静态资源**无鉴权** | 售后凭证图任何人可访问（UUID 不可枚举） | **2026-11-07 决定暂不做**；改私有读需配套签名 URL |
| 本地库 5 条「DB 有引用但磁盘无文件」（4 商品主图 + 1 头像） | 历史丢图、页面裂图 | 2026-11-07 排查孤儿时发现，与清理方向相反，未处理 |
| `ai.internal.token` 曾用兜底默认值 `change-me-in-prod` | 生产漏配 → 内部接口全 401；默认值等于无鉴权 | 2026-11-13 已改为 fail-closed，生产 48 位随机串；新环境须同步 `/www/java/.env` 并重建 ai-service |
| 后台 4 个 AI 菜单（聊天角色/工具管理/知识库管理/聊天管理）无前端页面 | 权限已授但点不到页面 | 侧边栏按静态路由渲染，不会死链；待开发，开发前不要改成「按 admin_menu 建树」 |
| AI 前端页面尚未发版（2026-11-08） | 生产只有接口，看不到 AI 入口 | 发 `release-web.sh` + `release-mall.sh` 后各走一轮对话验证 |
| `CategoryCacheEvictor.PATTERN` 与 `CacheTtl.LOGIN_LOCK` 未收口（2026-11-16） | 分类缓存清理仍扫硬编码；登录锁常量是死的 | 改用 `CacheKeys.CATEGORY_PARENT + "*"`；`LOGIN_LOCK` 删掉或接上配置 |
| 两个监控 key 集中化时被顺手改名（2026-11-16） | 旧 key 变孤儿；告警计时/QPS 采样重新起算 | 无功能损坏，旧 key 1 天 TTL 自动过期 |
| `product_spec_group` 全局规格（`category_id IS NULL`）对全部分类生效（2026-11-16） | 耳机/手表等编辑页出现「存储容量 / 运行内存」 | 幂等脚本 `docs/sql/20261116_scope_storage_ram_spec.sql` 已写好，**本地 + 生产都要执行**并核对 |
| 数码配件(7) 下 4 条规格归属未决（2026-11-16） | 「轴体/清晰度/版本/电池容量」挂全局或错分类 | 轴体→702、电池容量→704 语句待执行；清晰度、版本待确认 |
| `ProductCacheEvictor.java` 漏提交 git（2026-11-21） | `15bd69e` 引用该类但文件未 add → HEAD 编译不过 | 下次提交必须带上；发版前确认已在 git 中 |
| 生产 `admin.admin_avatar` 列可能未 ALTER（2026-11-21） | 缺列则改资料写头像 500 | 发版前执行 `ALTER TABLE admin ADD COLUMN admin_avatar varchar(512) DEFAULT NULL` |
| 生产可能存在 `type=DISCOUNT` 的存量秒杀券（2026-11-21） | 抵扣按折扣率算，与「面额抵扣」语义不符 | 排查 `SELECT id,name,face_value,discount_rate,seckill_price FROM coupon WHERE issue_type='SECKILL' AND type='DISCOUNT';`；无订单则改 `type='FIXED'`，有订单需退券退款后再改 |

## 生产监控访问（Prometheus + Grafana，2026-12-08 上线）

> 现状与未做项方案见 `docs/Prometheus + Grafana`（该文件只留待办，本节的命令与踩坑为准）。
> 服务器 `/www/java/ecommerce-boot/.env` 的 `GRAFANA_ADMIN_PASSWORD` 与下表密码相同，改动需两处同步。

- **服务器**：`root@193.112.176.228`；部署目录 `/www/java/ecommerce-boot/`（compose 在根目录）；监控配置 `monitoring/`、监控数据 `monitoring-data/`。
- **SSH 隧道**（三个端口只绑 127.0.0.1，公网不可达）：

  ```bash
  ssh -L 13000:127.0.0.1:13000 -L 19090:127.0.0.1:19090 -L 19093:127.0.0.1:19093 root@193.112.176.228
  ```

- **Grafana**：`http://127.0.0.1:13000`，账号 `admin`，密码 `QLZiFIew8oWj9OhmP6fpan3M`
- **Prometheus**：`http://127.0.0.1:19090`（无登录）
- **Alertmanager**：`http://127.0.0.1:19093`（无登录）；告警邮件外发到 `3100326817@qq.com`
- **面板**：4 张全部走 provisioning（`monitoring/grafana/dashboards/`，30 秒内自动加载，不要用 UI Import 以免改动丢失）：
  - `ecommerce-overview.json` 电商监控总览（16 个面板，含业务与「前端体验」行）
  - `ecommerce-jvm.json` JVM 与接口性能（带 `service` 变量，7 个面板）
  - `ecommerce-infra.json` 主机与容器（10 个面板，含容器 CPU / 内存使用与上限 / 重启）
  - `ecommerce-middleware.json` 中间件与拨测（13 个面板，含慢 SQL 条数与最大耗时）
  - 磁盘指标名是 `node_disk_written_bytes_total`（不是 `write`），写错面板会一直 No data。
- **监控范围（2026-12-08 全部打通，17 个 target 全 up）**：
  - 7 个 Spring Boot 服务（JVM / HTTP 量价 / Hikari）+ Python ai-service（`/metrics`）
  - 主机 node-exporter、容器 cAdvisor（cAdvisor 无 `name` 标签，容器指标改走 textfile，见下）
  - MySQL（mysqld-exporter，业务库账号）、Redis（redis-exporter）、RabbitMQ（自带 15692 插件）、Nacos（`nacos:8080/actuator/prometheus`）
  - 公网拨测 blackbox：api.jiemids.com / www.jiemids.com / www.xiaojiecpn.com
  - 日志：Loki 3.2.1 + Promtail 3.2.2（见下）；链路追踪 Tempo 未部署
- **业务指标**（order-service 自定义埋点，启动时预注册标签，无流量也显示 0；面板在「电商监控总览」最后一行）：
  - `ecommerce_order_placed_total{channel="normal"}` 下单数、`ecommerce_order_amount_total{channel="normal"}` 下单金额（元）
  - `ecommerce_order_paid_total` 支付成功数，支付成功率 = `rate(paid) / rate(placed)`
  - `ecommerce_order_cancelled_total{reason="user|timeout"}` 用户取消 / 超时关单
  - `ecommerce_seckill_request_total{result="success|queued|sold_out|repeat|closed|not_found|busy|mq_failed"}` 秒杀请求结果分布（queued=已入队，success=落库成功，其余为失败原因）
  - 坑：指标名不能以 `.created` 结尾，Micrometer/OpenMetrics 会把它当 `*_created` 时间戳系列并把后缀吃掉（实测 `ecommerce.order.created` 变成 `ecommerce_order_total`），所以用 `placed`。
- **告警（18 条）**：`monitoring/alerts.yml` 两组，全部 `health=ok`：
  - `ecommerce-basic` 7 条：抓取失败、JVM 堆 >85%、P99 >2s、主机内存 >90%、拨测失败、根分区 <15%、**证书 14 天内到期**。
  - `ecommerce-business` 11 条：下单量骤降（仅 9–23 点）、支付成功率 <30%、秒杀失败率 >80%、MQ 积压、Redis 内存 >85%、MySQL 连接数 >80%、**容器内存 >90%**、**容器 15 分钟内有重启**、**5 分钟慢 SQL >20 条**、前端 LCP P75 >2.5s、前端 JS 错误突增。
  - 证书：`probe_ssl_earliest_cert_expiry - time() < 86400*14`，三域名当前 TrustAsia DV，到期 2027-01-28 23:59 UTC。
  - 分级路由：`severity="critical"` → `email-critical`（repeat 1h），其余 → `email-warning`（repeat 4h）；`ServiceDown` 抑制同 `instance` 的 warning/info 告警。改完 `curl -X POST http://127.0.0.1:19090/-/reload`，Alertmanager 改模板需 `--force-recreate`。
- **容器指标（textfile 方案，2026-12-08 落地）**：Docker 29 + containerd 镜像存储下 cAdvisor v0.49.1 报 `failed to identify the read-write layer ID`，`container_*` 只有 `id` 没有 `name`，镜像站也无 v0.50+。改为宿主机 cron 每分钟执行 `monitoring/docker-stats.sh`（一次 `docker inspect` + 一次 `docker stats --no-stream`），生成 `monitoring-data/textfile/docker_stats.prom`，node-exporter 加 `--collector.textfile.directory=/textfile` 读取；指标为 `docker_container_{cpu_percent,mem_usage_bytes,mem_limit_bytes,net_receive_bytes_total,net_transmit_bytes_total,block_read_bytes_total,block_write_bytes_total,restart_count,up}{name}`，实测 23 个容器带 `name`。
- **慢 SQL 指标**：system-service `SlowSqlMetricsJob` 每 60s 聚合 `admin_db_slow_sql` 近 5 分钟，暴露 `ecommerce_slow_sql_count{window="5m"}`、`ecommerce_slow_sql_max_cost_ms{window="5m"}`。**需发版 system-service 后才有数据**。
- **Prometheus 备份**：`monitoring/backup-prometheus.sh` 调 `POST /api/v1/admin/tsdb/snapshot`（compose 已加 `--web.enable-admin-api`），tar 到 `backup/prometheus/`，只留 2 份；cron `30 4 * * 0`，首次已生成 4.0M 包。注意别用 `/-/snapshot`（404）。
- **日志（Loki + Promtail）**：`monitoring/loki/loki-config.yml`（3100，filesystem，tsdb v13，保留 168h）、`monitoring/promtail/promtail-config.yml`（docker_sd 读 `/var/run/docker.sock`，打 `container`/`service` 标签）、Grafana 数据源 `monitoring/grafana/provisioning/datasources/loki.yml`（uid `loki`）。查询 `{service="order-service"} |~ "ERROR"`；实测 21 个 service 标签。
- **前端 RUM（代码已完成，待发版）**：
  - 接口 `POST /api/monitor/rum`（system-service `RumController`），免登录（`WebMvcConfig` 的 `/api/monitor/**`），2KB 上限、Origin 白名单、Redis 按 IP 60 次/分钟限流；网关 `/api/monitor/**` → `lb://system-service`。
  - 指标 `frontend_web_vital_seconds{metric,page}`、`frontend_web_cls`、`frontend_web_js_error_total{page,type}`、`frontend_web_api_slow_total{api_group,reason}`，随 system-service `/actuator/prometheus` 暴露。
  - 前端项目实际路径：`D:\study\my-workspace\ecommerce-workspace\ecommerce-mall`（PC 商城，采 Web Vitals）与 `D:\study\my-workspace\ecommerce-workspace\e-commerce-web`（后台，只采错误与慢接口），各新增 `src/utils/rum.ts` 并在 `main.js` 初始化，axios 拦截器上报 `>=500` 或 `>1s`；`web-vitals@^4.2.4` 已写进 package.json，发版前要 `npm install`。
  - 本地 `localhost` 不在 Origin 白名单会被静默丢弃；联调时给 system-service 配 `monitor.rum.allowed-origins`。
  - 页面白名单：`mall-*` 10 个 + `admin-*` 7 个 + `other`，新增页面要同时改前端映射与后端 `RumMetricsRecorder.PAGES`。
- **邮件告警配置（2026-12-08 打通，实测 `alertmanager_notifications_total{integration="email"}=1`、失败 0）**：
  - 模板 `monitoring/alertmanager.yml.tpl` 用 `__SMTP_FROM__` / `__SMTP_TO__` / `__SMTP_PASSWORD__` 占位，**仓库里不放真实授权码**。
  - Alertmanager **没有 `--config.expand-env`**（0.27.0 与 0.28.1 均无，勿再试），所以 compose 里把 entrypoint 改成 `sh -c`：先用 `sed` 把 `.env` 的 `SMTP_*` 渲染到容器内 `/tmp/alertmanager.yml`，再 `exec /bin/alertmanager`；YAML 里的 `$$SMTP_*` 是 compose 转义后的字面 `$`。
  - `.env` 需要 `SMTP_FROM`、`SMTP_TO`、`SMTP_PASSWORD`（QQ 邮箱的**授权码**，不是登录密码），三者缺一容器会渲染出空值、发信失败。
  - QQ 邮箱用 `smtp.qq.com:587` + STARTTLS（`smtp_require_tls: true`）；Alertmanager 不支持 465 隐式 TLS。`smtp_from` 必须与 `smtp_auth_username` 一致。
  - 改 `.env` 后要 `docker compose up -d --force-recreate alertmanager`（模板只在启动时渲染一次）。
  - 验证方法：`curl -X POST http://127.0.0.1:19093/api/v2/alerts -H 'Content-Type: application/json' -d '[{"labels":{"alertname":"SMTPTest","severity":"warning"},"annotations":{"summary":"测试"}}]'`，等 `group_wait` 30s 后看 `curl -s http://127.0.0.1:19093/metrics | grep notifications_total`；发信失败看 `docker logs alertmanager`。
  - 追加 `.env` 变量前要先确认文件末尾有换行，否则会和最后一行粘成 `GRAFANA_ADMIN_PASSWORD=xxxSMTP_FROM=...`（本次已踩）。
  - 企业微信/钉钉群机器人仍需先加适配器（`prometheus-webhook-dingtalk` 等），再改 `webhook_configs`。
- **常用检查**：

  ```bash
  docker ps --filter name=prometheus --filter name=grafana --filter name=exporter --filter name=alertmanager
  curl -s http://127.0.0.1:19090/-/healthy
  curl -s http://127.0.0.1:19090/api/v1/targets
  ```

- **改 Grafana 密码**：

  ```bash
  sed -i 's/^GRAFANA_ADMIN_PASSWORD=.*/GRAFANA_ADMIN_PASSWORD=新密码/' /www/java/ecommerce-boot/.env
  cd /www/java/ecommerce-boot && docker compose up -d --force-recreate grafana
  ```

- **首次部署踩过的坑**：
  - `monitoring-data` 属主必须是 `65534`（prometheus / alertmanager）和 `472`（grafana），否则 Prometheus 写盘 permission denied 直接退出。
  - 镜像走 `docker.m.daocloud.io` / `gcr.m.daocloud.io` 前缀（`registry-1.docker.io`、`gcr.io` 均不可达）。
  - mysqld-exporter 0.15 不再认 `DATA_SOURCE_NAME`：账号走 `--mysqld.username` + `--mysqld.address`，密码只走环境变量 `MYSQLD_EXPORTER_PASSWORD`；业务库账号无 PROCESS/REPLICATION CLIENT，必须关掉 `info_schema.innodb_cmp`、`innodb_cmpmem`、`slave_status` 三个采集器，否则日志持续刷 1227。
  - Nacos 3.x 指标在**控制台端口** `nacos:8080/actuator/prometheus`（8848 是 404）。
  - `.env` 里 `DB_PASSWORD` 等值会被 compose 插值，密码含 `$` 时需要写成 `$$`。
