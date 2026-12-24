# LumenCollab `docker/` 目录

> **本目录不部署数据服务。** PostgreSQL / Nacos / Redis 由医院中心机房单独的机器（或云端
> 独立实例，如阿里云 RDS/MSE）提供——lumen 从不自己部署这些基础服务（2026-10-30 用户决策，
> 取代 init-infra-compose 的容器化前提）。

## 环境契约（数据服务由环境提供）
lumen 服务通过环境变量/Nacos 消费外部地址，从不写死：
| 服务 | 环境提供 | 服务消费方式 |
|---|---|---|
| PostgreSQL | 实例 + 六个业务库（建库脚本：`docs/deployment/pg-init.sql`，交 DBA 执行）| `spring.datasource.url/password` 走 env/Nacos |
| Nacos | 配置中心地址 | `bootstrap.yml` `${NACOS_ADDR:...}` |
| Redis | 实例地址 | 应用配置（token 状态/缓存） |

完整契约规格：`openspec/specs/environment-contract/spec.md`

## 本目录将来放什么
lumen 服务成为可执行 jar（spring-boot repackage）后：服务容器定义 + nginx 统一入口配置。
nginx 由部署 change 提供（医院形态无 Java 网关）。

## pdf-renderer（打印 PDF 渲染 sidecar，report-print-template D2）
headless Chromium 渲染工作器：后端把**完全自包含**的打印 HTML（模板配置 + 报告数据 +
贴图 dataUri，无运行期外链）POST 过来，返回 PDF 字节。报告归档用——sidecar 缺席时
纸质打印照常工作（打印日志记归档失败态，之后重打可再生成）。

- 契约：`POST /render`（Content-Type: text/html，body = 完整 HTML）→ `application/pdf`；`GET /health` 探活
- 启动：`docker compose up -d pdf-renderer`（构建约 400MB，含 chromium + Noto CJK 中文字体）
- 后端对接：lumen-us 配置 `pdf.render.url`（默认 `http://localhost:8765`，env `PDF_RENDER_URL` 覆盖）；超时 `RENDER_TIMEOUT_MS` 可调
- 冒烟：`curl -s -X POST localhost:8765/render -H 'Content-Type: text/html' --data '<html><body><h1>测试</h1></body></html>' -o /tmp/t.pdf && file /tmp/t.pdf`（期望 `PDF document`）
