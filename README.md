# 仓库 ↔ 生产车间物料流转记录系统

手机优先的内部物料交接系统。前端为 Vue 3，后端为 Java 21 / Spring Boot，数据库为 MySQL 8。

仓库管理已支持 A–M 排上中下层、过道两排/四排、托盘物料及移位历史。现场录入与接口说明见 [仓库管理指南](docs/warehouse.md)。

Gemini 只读业务助手已接入独立 Python FastAPI 服务，支持库存、批次货位和生产任务分析。[配置与启动说明](ai-service/README.md) · [实现及测试记录](docs/ai-assistant.md)。

## 本地开发

1. 复制 `.env.example` 为 `.env`，仅本机保存真实密码。
2. 启动 MySQL：`docker compose -f docker-compose.dev.yml up -d`。
3. 后端：进入 `backend`，确认 Maven 使用 Java 21，然后运行 `mvn spring-boot:run`。
4. 前端：进入 `frontend`，运行 `npm install` 和 `npm run dev`。
5. 打开 `http://localhost:5173`。

Flyway 会按版本执行 `db/migration` 中尚未应用的迁移，仓库管理使用 V17，手动物料、原料批号、照片及 A 排过道升级使用 V18，产品物料类别使用 V36。正式环境使用 `ddl-auto=validate`，不要修改已经执行过的 Migration。

## 生产部署

宿主机准备：

```text
/opt/warehouse-system/compose
/opt/warehouse-system/data/uploads
/opt/warehouse-system/data/backups
```

将项目放入 compose 目录，创建 `.env`，然后运行 `docker compose up -d --build`。默认通过 `0.0.0.0:8088` 提供访问；使用仓库内的宿主机 Nginx 配置提供 HTTPS 时，请将 `APP_BIND_ADDRESS` 改为 `127.0.0.1`。

### warehouseflow.tech 域名与 HTTPS

先确保 `warehouseflow.tech` 和 `www.warehouseflow.tech` 的 A 记录均指向服务器公网 IP，并开放 TCP 80、443。首次签发证书时先启用 `nginx/warehouse-http.conf`，使用 Certbot webroot 模式申请证书；签发成功后再替换为 `nginx/warehouse.conf`。最终配置会将 HTTP 和 `www` 请求统一跳转到 `https://warehouseflow.tech`，同时保留 ACME 验证路径供证书自动续期使用。

PDF 使用随应用打包的 `src/main/resources/fonts/DroidSansFallbackFull.ttf`，运行时直接从 classpath 加载，不依赖容器操作系统字体或 Debian 软件源。

## 备份

脚本会分别备份 MySQL 和图片。建议每天凌晨执行：

```cron
20 2 * * * PROJECT_DIR=/opt/warehouse-system/compose /opt/warehouse-system/compose/scripts/backup.sh >> /var/log/warehouse-backup.log 2>&1
```

默认保留 30 天。上线前及之后定期在非生产环境执行 `scripts/restore.sh` 验证备份可恢复。

## 关键配置

所有敏感配置通过环境变量提供，参考 `.env.example`。不要提交 `.env`、数据库备份或上传图片。
## Observability

The backend exposes Spring Boot Actuator health and Prometheus metrics at `/actuator/health` and `/actuator/prometheus`. Each browser API request sends an `X-Trace-Id`; the backend echoes it in the response and includes it in application log levels. If a client omits the header, the backend creates one.

Start the production stack with `docker compose up -d --build`. Grafana is available on `http://localhost:3000` (set `GRAFANA_ADMIN_USER` and `GRAFANA_ADMIN_PASSWORD` in `.env`); the provisioned **Warehouse / Warehouse API and JVM Overview** dashboard refreshes every 15 seconds. Prometheus is available locally on port 9090. Both services bind to loopback by default. Metrics include per-route request counts, latency histograms, status codes, JVM memory, process CPU and active requests.
