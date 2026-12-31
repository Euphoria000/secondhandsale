# 验享购 · 商品质检凭证与分阶段结算二手交易平台

V2.1 中期演示版。内置 QMS 仅管理已有凭证的登记、审核、状态、版本、追溯与公开查询。卖家可以上传已有质检凭证，管理员审核资料及商品关联性。凭证属于商品，不参与订单放款判断。所有商品使用同一交易流程：下单预留 → 一次模拟付款 → 发货 → 签收 → 验收 → 分三期向卖家结算。没有接入真实支付、快递、第三方 QMS；系统不出具专业检测结论。

[本机运行](本机运行.md) · [现场演示](docs/02-质检与分阶段结算演示.md) · [QMS 设计](docs/迭代4-QMS质量管理.md) · [交易设计](docs/迭代1-3-实现约定.md) · [接口手册](docs/05-接口手册.md) · [OpenAPI](docs/openapi.json)

![验享购首页](首页预览.png)

## 在新机器运行

Java 17、Maven 3.9、MySQL 8.0.16+、Node.js 22.12+。以下为本地开发与演示配置，不能直接上线使用。已配置本机请用上面的启动说明，不要重复建表。

1. 在项目根目录启动 MySQL 客户端 `mysql --default-character-set=utf8mb4 -u root -p`，使用**新空库**按顺序执行：

```sql
CREATE DATABASE yx_showcase CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE yx_showcase;
SOURCE backend/src/main/resources/sql/schema.sql;
SOURCE backend/src/main/resources/sql/inspection-v2.sql;
SOURCE backend/src/main/resources/sql/trade-v2.sql;
SOURCE backend/src/main/resources/sql/qms-v3.sql;
SOURCE backend/src/main/resources/sql/demo.sql;
```

最后一份是本地样例（8 个账号、20 件商品），只执行一次。已有 V2 库升级：先停旧版写入，备份数据库和私有附件，仅执行一次 [qms-v3.sql](backend/src/main/resources/sql/qms-v3.sql)，随后用 2.1 后端启动。MySQL DDL 有隐式提交，勿重跑整套建表和演示脚本。存量卷也需手动升级。旧版应用不可写入升级后的库。商品插图已随源码提供，可用 `node demo-art.cjs` 重建。

2. 后端使用对新库有 SELECT、INSERT、UPDATE、DELETE 权限的账号，在终端设置 `DB_USERNAME`、`DB_PASSWORD` 与 `DB_URL`。默认 MySQL 地址为 `localhost:3306/yx_showcase`。进入 `backend`，执行 `mvn spring-boot:run`。如要自动初始化展示数据，按第 4 步设置演示端口和开关。私有凭证应单独设置 `FILE_INSPECTION_DIR`，不得放入公开 `UPLOAD_DIR`；默认在公开目录同级的 `inspection-private` 下。
3. 前端进入 `front`，执行 `npm ci` 和 `npm run dev`。默认开发前端为 `http://localhost:5173/`，后端为 `http://localhost:8080`，可设置 `VITE_API_BASE_URL`。用户和管理员需用不同窗口登录，见[演示账号](本机运行.md)。
4. 可选：为复现本机演示，后端设置 `SERVER_PORT=8081`、`TRADE_DEMO=true`、`CAMPUS_CORS_ORIGINS=http://127.0.0.1:5174`；前端设置 `VITE_API_BASE_URL=http://127.0.0.1:8081`，执行 `npm run dev -- --host 127.0.0.1 --port 5174`。空白演示库导入 demo.sql 并启动服务后，在根目录执行一次 `node scripts/seed-showcase.mjs`。它仅对 8081 的预期商品目录生效，通过业务接口创建教学凭证及演示订单。为避免影响用户已操作的记录，不自动重置数据。

可选 Docker 方案：配置 `DB_PASSWORD` 后执行 `docker compose up -d --build`。新卷按序初始化样例商品和账号，入口 80、8080、13308 均绑定本机。只验证了 Compose 配置，未做容器运行测试。Docker 默认不开演示放款，也不预置历史凭证或订单。

## 实现与来源

- 基于 [Young-ZJ66/Campus-Trading-System](https://github.com/Young-ZJ66/Campus-Trading-System/tree/251f4267fb9617125819f7c0dffaa4a5d10c8ea0) 的 MIT 许可二次开发，保留[原始版权与许可声明](LICENSE)。复用账号认证、商品分类与发布基础、收藏留言、通知和部分管理界面。Java 包名与 `studentNo` 等兼容字段仍保留。
- 本版本重写首页、商品增信信息、履约和资金业务，新增独立凭证审核、私有附件、交易快照、支付记录、三期计划、到期和超时任务、分阶段流水与验收脚本。不是从零独立开发的整套系统。
- 实际检验过程与出具主体不由 QMS 管理，管理员只审核凭证资料。售后暂只保留待处理记录对放款的阻断，尚无完整申诉、仲裁、追偿和提现功能。图片和凭证使用本地目录，MinIO 留待后续接入。
