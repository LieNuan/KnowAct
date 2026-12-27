# KnowAct AI 全栈平台

面向企业知识服务场景的 **微服务 + RAG + Agent 工具调用 + 评测反馈闭环** 全栈项目：

- **知识库**：多租户空间 → 上传 PDF / Word / Markdown / TXT → 解析 → 切片（4 种策略）→ 向量化 → 元数据与权限
- **RAG 问答**：混合检索（向量 + BM25 关键词）→ 引用溯源（回答带 `[1]` `[2]` 原文片段）→ SSE 流式逐字输出
- **Agent 工具调用**：查订单、查课程库存、建工单、查知识库；服务端基于 Spring AI Function Calling 暴露 **白名单工具**
- **会话记忆**：沿用 `t_ai_session` / `t_ai_message` 双表 + Redis 最近 N 条上下文缓存
- **人工兜底**：低置信回答自动生成工单 / 用户点击「转人工」生成工单；工单按状态机分配、处理、回访
- **检索评测**：内置 30 条 QA 评测集，计算 Recall@K / 命中率@1 / MRR / 关键词命中率，对比不同分块策略与 Embedding 模型
- **反馈闭环**：赞 / 踩 + 纠错标注 → 沉淀为待补充问答 → 审核通过后写入知识库（向量化入库）
- **Vue3 后台**：评测看板（ECharts）、智能问答、知识库管理、切片预览、工具配置、会话监控、工单管理、检索评测、反馈闭环

---

## 一、整体架构

```text
                 ┌────────────────────────────┐
                 │   knowact-web (Vue3 + Vite) │  http://127.0.0.1:5173
                 └─────────────┬──────────────┘
                               │ /api 代理
                 ┌─────────────▼──────────────┐
                 │  ka-gateway :8080          │  JWT 鉴权 / 路由 / CORS / SSE 透传
                 │  (Spring Cloud Gateway)    │  透传 X-User-Id / X-Tenant-Id / X-Username / X-Role
                 └───┬─────┬─────┬─────┬──────┘
        ┌────────────┘     │     │     └──────────────────┐
        ▼                  ▼     ▼                        ▼
 ┌────────────┐   ┌──────────────┐  ┌────────────┐  ┌──────────────┐
 │ ka-auth    │   │ ka-knowledge │  │ ka-ai      │  │ ka-eval      │
 │ :9000      │   │ :9001        │  │ :9002      │  │ :9004        │
 │ 租户/登录  │   │ 解析/切片/   │◄─┤ RAG/SSE/   │  │ 评测/反馈/   │
 │ JWT 签发   │   │ 向量/混合检索│  │ Function   │  │ 待补充问答/  │
 └────────────┘   └──────────────┘  │ Calling    │  │ 看板聚合     │
                                    │ 会话记忆   │  └──────┬───────┘
                                    └──┬──────┬──┘         │
                          OpenFeign    │      │            │ OpenFeign
                              ┌────────▼──┐ ┌─▼─────────┐  │
                              │ ka-biz    │ │ ka-ticket │◄─┘
                              │ :9005     │ │ :9003     │
                              │ 订单/课程 │ │ 工单状态机 │
                              └───────────┘ └───────────┘
```

基础设施：

- **Nacos** `127.0.0.1:8848`（账号密码通过环境变量 `NACOS_USERNAME / NACOS_PASSWORD` 提供）：服务注册发现 + 配置中心，网关与 OpenFeign 均通过 `lb://服务名` 调用
- **MySQL 8** `127.0.0.1:3306`（库名 `knowact`，连接信息通过环境变量 `KNOWACT_DB_*` 提供）：所有业务表
- **Redis** `127.0.0.1:6379`（密码通过环境变量 `KNOWACT_REDIS_PASSWORD` 提供）：会话最近 N 条上下文缓存 `ai:session:{id}:recent`
- **大模型**：DeepSeek（OpenAI 兼容协议，`deepseek-chat`），由环境变量 `DEEPSEEK_API_KEY` 提供
- **配置与密钥**：仓库不含明文密码/密钥，所有敏感项通过环境变量注入；本地放在根目录 `.env`（已被 `.gitignore` 忽略），模板见 `.env.example`

> 网关只暴露 `/api/**`；各服务的 `/internal/**` 内部接口只在服务间通过 OpenFeign 调用，外部不可达。

---

## 二、技术栈

| 层次 | 技术 |
|---|---|
| 基础框架 | Java 21（兼容 JDK 25 运行）、Spring Boot 3.5.16、Maven 多模块 |
| 微服务 | Spring Cloud 2025.0.3、Spring Cloud Alibaba 2025.0.0.0（Nacos Discovery）、Spring Cloud Gateway、OpenFeign、Spring Cloud LoadBalancer |
| AI | Spring AI 1.1.8（`ChatClient`、`@Tool` 注解、`ToolContext`、OpenAI 兼容 Chat 模型） |
| 持久层 | MyBatis 3.0.5（注解 SQL + `<script>` 动态查询）、MySQL 8、HikariCP |
| 缓存 | Spring Data Redis（StringRedisTemplate） |
| 向量存储 | Spring AI `SimpleVectorStore`（内存向量库，演示项目使用） |
| 文档解析 | Apache PDFBox 3.0.5（PDF）、Apache POI 5.4.1（docx）、UTF-8 文本（md/txt） |
| 安全 | Hutool JWT（HS256）+ BCrypt 密码哈希 |
| 前端 | Vue 3.5、Vite 6、Element Plus 2.9、ECharts 5.6、axios、vue-router |

---

## 三、目录结构

```text
KnowAct/
├── pom.xml                     # 父工程（Boot 3.5.16 + Spring Cloud + Spring AI BOM）
├── sql/
│   └── init.sql                # 建库建表 + 种子数据（2 租户 / 6 用户 / 2 知识库 / 4 工具 / 订单课程 / 30 条评测 QA）
├── docs/samples/               # 示例知识文档（md / docx / pdf），首次启动自动导入知识库
├── .env.example                # 环境变量模板（复制为 .env 填写真实值；.env 已被 .gitignore 忽略）
├── nacos/
│   └── knowact-common.yaml     # Nacos 配置中心公共配置（密码/密钥为 ${ENV_VAR} 占位）
├── scripts/
│   ├── init-nacos-config.ps1   # 初始化 Nacos 命名空间并发布公共配置（清理旧项目配置）
│   ├── load-env.ps1            # 加载根目录 .env 到当前进程环境变量
│   ├── start-all.ps1           # 一键启动 7 个微服务（自动加载 .env）
│   └── stop-all.ps1            # 一键停止
├── ka-common/                  # 公共模块：Result / PageResult / BizException / 全局异常 / JwtUtil / JsonUtil / UserContext
├── ka-gateway/                 # 8080 网关：JwtAuthGlobalFilter、CorsConfig、路由配置
├── ka-auth/                    # 9000 认证：登录、注册（自动建租户/加入租户）、租户成员
├── ka-knowledge/               # 9001 知识库：KB/文档 CRUD、上传、解析、切片、向量化、混合检索、评测内存索引、QA 文档沉淀
├── ka-ai/                      # 9002 AI：SSE 问答、RAG、Function Calling 工具、会话记忆、转人工、会话监控
├── ka-ticket/                  # 9003 工单：状态机 + 流转日志 + 内部建单接口
├── ka-eval/                    # 9004 评测与反馈：评测集/QA/运行、指标计算、看板、赞踩反馈、待补充问答
├── ka-biz/                     # 9005 模拟业务数据：订单、课程/库存
└── knowact-web/                # Vue3 管理后台
    ├── src/api/http.js         # axios 封装 + SSE fetch 流式解析 + 登录态
    ├── src/router/index.js     # 路由与登录守卫
    └── src/views/              # Login / Dashboard / Chat / Knowledge / Tools / Sessions / Tickets / Eval / Feedback
```

---

## 四、快速开始

### 1. 前置条件

- JDK 21+、Maven 3.9+
- Node.js 18+（推荐 20/24）
- MySQL 8 已启动（库名 `knowact`，连接信息通过环境变量配置）
- Redis 已启动（默认端口 6379，密码通过环境变量配置；用于 ka-ai 会话上下文缓存）
- Nacos 已启动（默认 `127.0.0.1:8848`，账号密码通过环境变量配置）
- `DEEPSEEK_API_KEY` 已配置（DeepSeek API Key，AI 问答功能需要）

仓库中**不保存任何明文密码与密钥**，统一通过环境变量注入。先复制模板生成本地 `.env` 并填写本机真实值：

```powershell
cd h:\Code\Java\idea2\KnowAct
Copy-Item .env.example .env
# 编辑 .env，按本机环境填写 NACOS_*、KNOWACT_DB_*、KNOWACT_REDIS_*、KNOWACT_JWT_SECRET、DEEPSEEK_API_KEY 等
```

> `.env` 已被 `.gitignore` 忽略，不会进入版本库。`scripts/start-all.ps1` 与 `scripts/init-nacos-config.ps1` 会自动加载根目录 `.env`（已存在的系统环境变量优先，不会被覆盖）。修改 MySQL / Redis / Nacos 的地址、账号或密码时，只需修改 `.env`（`nacos/knowact-common.yaml` 中仅保留非敏感默认值与 `${ENV_VAR}` 占位），必要时重新执行 `scripts/init-nacos-config.ps1`。

### 2. 初始化数据库

```powershell
& 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe' `
  --host=127.0.0.1 --user=root --password="<你的MySQL密码>" --default-character-set=utf8mb4 `
  -e "source h:/Code/Java/idea2/KnowAct/sql/init.sql"
```

`init.sql` 会重建全部表并写入种子数据（脚本幂等，重复执行即清空重置）。

### 3. 初始化 Nacos 配置中心

本项目把各服务**公共配置**（MySQL 数据源、Redis、JWT 密钥与有效期、MyBatis 驼峰映射、`com.knowact` 日志级别）放在 Nacos 配置中心，各服务本地 `application.yml` 只保留服务私有配置（端口、服务名、Nacos 地址、限流/分页/业务参数等），通过 `spring.config.import` 引入公共配置：

- 命名空间：`knowact`（Nacos 2.1.0 服务端较老，nacos-client 3.x 在默认 `public` 命名空间下读取配置不兼容，所以统一使用自定义命名空间）
- 配置：`dataId=knowact-common.yaml`、`group=DEFAULT_GROUP`、`type=yaml`
- 配置内容源文件：`nacos/knowact-common.yaml`

```powershell
cd h:\Code\Java\idea2\KnowAct
powershell -ExecutionPolicy Bypass -File scripts\init-nacos-config.ps1
```

脚本会自动读取根目录 `.env` 中的 `NACOS_USERNAME / NACOS_PASSWORD / NACOS_SERVER_ADDR`（也可通过参数 `-Nacos / -Username / -Password` 传入），通过 Nacos OpenAPI 完成：创建命名空间 `knowact` → 清理 `public` 与 `knowact` 中的旧配置 → 发布 `nacos/knowact-common.yaml`（同步写入 MySQL 的 `nacos` 库）。发布内容中的 MySQL / Redis 密码与 JWT 密钥均为 `${ENV_VAR}` 占位，由各服务启动时从自身环境变量解析。执行后在 Nacos 控制台切换到「KnowAct 平台」命名空间，配置列表应只有 `knowact-common.yaml` 一条。

> 启动服务时日志出现 `[Nacos Config] Load config[dataId=knowact-common.yaml, group=DEFAULT_GROUP] success` 即表示公共配置加载成功。

### 4. 构建并启动后端

```powershell
cd h:\Code\Java\idea2\KnowAct
mvn -DskipTests package

# 方式 A：脚本后台启动（日志输出到 logs\*.log）
powershell -ExecutionPolicy Bypass -File scripts\start-all.ps1
powershell -ExecutionPolicy Bypass -File scripts\stop-all.ps1

# 方式 B：手动逐个启动（工作目录需为项目根目录，并先加载 .env 到当前终端环境变量）
. .\scripts\load-env.ps1
java -Xmx256m -Dfile.encoding=UTF-8 -jar ka-auth\target\ka-auth-1.0.0.jar
java -Xmx256m -Dfile.encoding=UTF-8 -jar ka-biz\target\ka-biz-1.0.0.jar
java -Xmx256m -Dfile.encoding=UTF-8 -jar ka-ticket\target\ka-ticket-1.0.0.jar
java -Xmx384m -Dfile.encoding=UTF-8 -jar ka-knowledge\target\ka-knowledge-1.0.0.jar
java -Xmx384m -Dfile.encoding=UTF-8 -jar ka-ai\target\ka-ai-1.0.0.jar
java -Xmx320m -Dfile.encoding=UTF-8 -jar ka-eval\target\ka-eval-1.0.0.jar
java -Xmx256m -Dfile.encoding=UTF-8 -jar ka-gateway\target\ka-gateway-1.0.0.jar
```

- 服务全部启动约需 15~25 秒，网关端口 `8080`。
- `ka-knowledge` 首次启动会自动把 `docs/samples` 下的示例文档导入种子知识库（种子知识库 1 / kbId=1 导入 7 份文档，kbId=2 导入 1 份文档），日志中可见 `文档入库完成 docId=... chunks=...`。
- 可通过 `knowact.demo.enabled=false` 关闭示例数据自动导入。

### 5. 启动前端

```powershell
cd h:\Code\Java\idea2\KnowAct\knowact-web
npm install
npm run dev        # http://127.0.0.1:5173 ，/api 代理到 http://127.0.0.1:8080

# 生产构建
npm run build      # 产物在 knowact-web/dist
```

### 6. 演示账号（密码均为 `123456`）

| 账号 | 租户 | 角色 | 用途 |
|---|---|---|---|
| `admin` | 星辰科技（租户 1） | ADMIN | 后台管理、看评测看板、处理工单、审核待补充问答 |
| `user1` | 星辰科技 | USER | 智能问答、查订单、转人工、点赞/踩+纠错 |
| `agent1` | 星辰科技 | AGENT | 工单分配/处理/回访 |
| `admin2` | 云帆教育（租户 2） | ADMIN | 验证多租户隔离（仅能看到云帆知识库） |

---

## 五、功能与实现对照

### 1. 知识库：多租户空间 → 上传 → 解析 → 切片 → 向量化 → 元数据与权限

| 能力 | 代码位置 |
|---|---|
| 知识库 CRUD、租户隔离 | `ka-knowledge/.../service/KnowledgeService.java`、`KnowledgeBaseMapper.java` |
| 上传文件（PDF/Word/Markdown/TXT，最大 30MB） | `KnowledgeController#uploadDocument`（`multipart/form-data`，`file` 字段） |
| 解析 | `parser/DocumentParser.java`：PDFBox 解析 PDF、POI 解析 docx（段落 + 表格）、UTF-8 读取 md/txt |
| 切片（4 种策略） | `chunk/TextChunker.java`、`chunk/ChunkStrategy.java` |
| 切片预览（调参对比，不影响已入库切片） | `POST /api/knowledge/chunk-preview`（支持按 `docId` 或直接文本 `text`） |
| 向量化 | `embedding/EmbeddingService.java`：接入阿里云百炼 `text-embedding-v3`；通过 `BailianEmbeddingModel` 适配为 Spring AI `EmbeddingModel`，向量写入 `SimpleVectorStore` |
| 入库流水线与状态机 | `service/IngestService.java`：`PENDING → PARSING → CHUNKING → EMBEDDING → DONE / FAILED`，异步执行 |
| 切片与向量元数据 | MySQL 表 `t_kb_chunk` 存切片原文与元数据；`SimpleVectorStore` 在内存中保存 Document 与向量，服务启动时由 `VectorStoreInitializer` 从 MySQL 切片重建 |
| 示例文档自动导入 | `init/DemoDataInitializer.java` |

**切片策略说明**

| 策略 code | 说明 |
|---|---|
| `fixed` | 固定字符长度滑动窗口，带重叠 |
| `sentence` | 按 `。！？!?；;` 与换行分句，累积到大小上限，句级重叠，超长单句硬切 |
| `recursive` | 递归分隔符（`\n\n` → `\n` → `。` → `！` → `？` → `；` → `，` → 空格 → 硬切），再按大小合并并保留重叠（默认） |
| `qa` | 按空行分块，每个问答对为一片（用于反馈沉淀的 QA 文档） |

### 2. RAG 问答：混合检索 → 引用溯源 → SSE 流式输出

| 能力 | 代码位置 |
|---|---|
| BM25 + 向量余弦融合 | MySQL 切片原文计算 BM25 + `SimpleVectorStore.similaritySearch` 内存向量得分（按 tenantId/kbId 过滤），`RetrievalEngine` 按 `score = vectorWeight * vec + (1-vectorWeight) * kw` 融合 |
| 中文分词 | `chunk/TextTokenizer.java`（中文连续串切二元组、英文/数字转小写词元） |
| 运行时检索接口 | `POST /internal/retrieve`（ka-ai 通过 Feign 调用；`kbIds` 为空表示检索租户下全部知识库） |
| 引用溯源 | `ka-ai/.../service/ChatService.java`：检索结果编号 `[1]..[n]` 写入系统提示词，回答后按是否包含 `[编号]` 标注 `used`，随消息持久化并在 SSE `done` 事件返回 |
| SSE 流式输出 | `POST /api/ai/chat/stream`，事件顺序：`meta` → `citations` → `delta*` → `done`（异常为 `error`），数据均为 JSON |
| 置信度评估 | `service/ConfidenceEvaluator.java`（工具成功 0.92；有引用时 `0.30 + 0.62*topScore + 0.06*已引用`；寒暄 0.90；无依据/拒答 0.25~0.32） |

SSE 事件示例（`delta` 为 JSON 对象，保证换行不丢失）：

```text
event:meta
data:{"sessionId":2,"userMessageId":1,"title":"无理由退货的期限是多久？"}

event:citations
data:[{"index":1,"docName":"售后服务政策.md","score":0.5177,"vectorScore":0.1962,"keywordScore":1.0,"content":"..."}]

event:delta
data:{"t":"无理由退货"}

event:done
data:{"sessionId":2,"messageId":2,"confidence":0.681,"needHuman":false,"ticketId":null,"ticketNo":null,"toolCalls":[],"latencyMs":1795,"citations":[...]}
```

### 3. Agent 工具调用：Spring AI Function Calling 白名单

| 工具 key | 说明 | 调用链 |
|---|---|---|
| `query_order` | 查订单（订单号如 `ORD20260001`） | ka-ai → Feign → ka-biz `GET /internal/biz/order` |
| `query_course_stock` | 查课程价格/讲师/剩余名额（库存） | ka-ai → Feign → ka-biz `GET /internal/biz/courses` |
| `create_ticket` | 创建人工客服工单并返回工单号 | ka-ai → Feign → ka-ticket `POST /internal/ticket/create`（source=`AGENT_TOOL`） |
| `search_knowledge` | 在已选知识库中再次混合检索 | ka-ai → Feign → ka-knowledge `POST /internal/retrieve` |

- 工具实现：`ka-ai/.../tool/OrderTools.java`、`CourseTools.java`、`TicketTools.java`、`KnowledgeTools.java`（`@Tool` + `@ToolParam`）
- 白名单控制：`tool/ToolRegistry.java` 仅向模型注册 `t_ai_tool` 中 `enabled=1 AND whitelisted=1` 的工具；在后台「工具配置」页可实时开关
- 上下文传递：`ToolContext` 携带 `tenantId / userId / username / sessionId / kbIds / state`，不暴露给模型
- 调用日志：`t_ai_tool_log`（工具名、入参、结果、成功标记、耗时），后台「工具配置」页可查看

### 4. 会话记忆：双表 + Redis 最近 N 条

- 表：`t_ai_session`（标题、用户、消息数、最近置信度）、`t_ai_message`（角色、内容、引用 JSON、工具调用 JSON、置信度、是否转人工、工单信息、耗时）
- 缓存：`SessionMemoryService.java`，键 `ai:session:{sessionId}:recent`，Redis List 存最近 `recent-messages=10` 条消息 JSON，TTL 24 小时；未命中回源数据库并回填，每轮回答后追加并裁剪
- 历史消息作为 `UserMessage / AssistantMessage` 列表注入 `ChatClient`

### 5. 人工兜底：低置信 / 转人工 + 工单状态机

```text
CREATED(待分配) --分配--> ASSIGNED(已分配) --开始处理--> PROCESSING(处理中) --处理完成--> RESOLVED(待回访)
RESOLVED --回访(满意)--> CLOSED(已关闭)
RESOLVED --回访(不满意)--> PROCESSING(重新处理)
```

| 场景 | 触发方式 | 工单来源 source |
|---|---|---|
| AI 低置信兜底 | 回答置信度 `< confidence-threshold`（默认 0.45）时自动调用 ka-ticket 建单 | `AI_FALLBACK` |
| 用户点击「转人工」 | 智能问答页按钮 → `POST /api/ai/chat/transfer` | `USER_MANUAL` |
| 模型自主建单 | 模型调用 `create_ticket` 工具 | `AGENT_TOOL` |

- 状态机：`ka-ticket/.../statemachine/TicketStateMachine.java`、`TicketStatus`、`TicketAction`；非法流转抛出业务异常
- 乐观更新：`TicketMapper` 更新 SQL 带 `status` 条件，防止并发状态错乱
- 流转日志：`t_ticket_log` 记录每次动作（动作、前后状态、操作人、备注），工单详情以时间线展示
- 接口：`GET /api/ticket/list|stats|{id}`、`POST /api/ticket/{id}/assign|start|resolve|follow-up`（仅 ADMIN / AGENT 可操作）

### 6. 检索评测：Recall@K / 命中率 / 不同策略与模型对比

- 种子评测集：数据集 1（关联知识库 1），共 **30 条 QA**（`t_eval_qa`），每条包含问题、标准答案、`expected_doc_names`（标准答案所在文档名 JSON 数组）、`expected_keywords`（答案关键词 JSON 数组）
- 评测执行流程（`ka-eval/.../service/EvalService.java`）：
  1. 调用 ka-knowledge `POST /internal/eval/build-index`：按指定的「分块策略 + 分块大小 + 重叠 + Embedding 模型」，基于文档全文在内存中临时重建索引（不修改已入库切片），返回 `indexKey / chunkCount`
  2. 逐题调用 `POST /internal/eval/search` 取 TopK 结果并计时
  3. 计算指标并保存 `t_eval_run`（含逐题明细 JSON）
- 指标定义：

| 指标 | 说明 |
|---|---|
| Recall@K | TopK 结果中至少有一条来自 `expected_doc_names` 的题目占比（无标准文档时退化为命中任一 `expected_keywords`） |
| 命中率@1 | Top1 结果为相关片段的题目占比 |
| MRR | 首个相关片段排名的倒数均值 |
| 关键词命中率 | TopK 结果内容中至少包含一个 `expected_keywords` 的题目占比 |
| 平均耗时 | 单题检索平均耗时（ms，含一次性索引构建之外的查询调用） |

- 内置 30 条 QA 评测集（默认 TopK=5、hybrid 0.6），可在评测页切换不同分块策略与 Embedding 模型对比效果。

### 7. 反馈闭环

```text
用户「赞 / 踩 + 纠错标注」
   └─> t_feedback（ka-eval POST /api/eval/feedback，自动从 ka-ai 补齐问题/原回答）
          ├─ 忽略 -> status=IGNORED
          └─ 沉淀为待补充问答 -> t_pending_qa(status=PENDING)，反馈 status=PROMOTED
                 ├─ 驳回 -> status=REJECTED
                 └─ 审核通过并选择知识库 -> ka-knowledge POST /internal/kb/qa-doc
                        -> 生成 fileType=qa 的文档（内容「问题：...\n答案：...」，qa 策略切片）
                        -> 向量化入库，t_pending_qa status=CONVERTED 并记录 converted_doc_id
```

- 前端：智能问答页对每条助手消息提供 👍 赞 / 👎 踩（踩可填写原因、补充说明、正确回答）；「反馈闭环」页完成沉淀、编辑、审核入库。

### 8. Vue3 管理后台

| 页面 | 路由 | 功能 |
|---|---|---|
| 登录 / 注册 | `/login` | 登录、注册（留空租户代码自动创建新租户，填 `XC`/`YF` 加入已有租户） |
| 评测看板 | `/dashboard` | 8 个汇总卡片 + 5 个 ECharts 图表（最近评测指标、Embedding 模型对比、分块策略对比、反馈趋势、待补充问答状态） |
| 智能问答 | `/chat` | 选择知识库、Function Calling 开关、SSE 逐字回答、引用来源折叠展示、工具调用标签、置信度/耗时/工单标签、赞踩纠错、转人工、历史会话切换 |
| 知识库管理 | `/knowledge` | 知识库增删改、文档上传/新建文本/重建索引/删除/轮询状态、切片预览弹窗（已入库切片 + 模拟切片调参对比） |
| 工具配置 | `/tools` | 4 个 Function Calling 工具的启用/白名单开关、工具调用日志分页表 |
| 会话监控 | `/sessions` | AI 统计卡片、会话列表（搜索/分页）、会话详情抽屉（消息、引用、工具调用、置信度、工单号） |
| 工单管理 | `/tickets` | 状态统计、工单筛选、分配/开始处理/处理完成/回访操作、详情抽屉（流转时间线） |
| 检索评测 | `/eval` | 数据集管理、QA 题目增删改、新建评测运行（模型/策略/大小/重叠/TopK/模式/权重）、运行记录表、勾选对比柱状图、逐题明细抽屉 |
| 反馈闭环 | `/feedback` | 用户反馈列表（类型/状态筛选、沉淀/忽略）、待补充问答列表（编辑、通过并入库、驳回） |

---

## 六、数据库表一览（`sql/init.sql`）

| 表 | 说明 |
|---|---|
| `t_tenant` / `t_user` | 租户、用户（角色 ADMIN / AGENT / USER，BCrypt 密码） |
| `t_knowledge_base` | 知识库（租户、默认 Embedding 模型、默认切片策略/大小/重叠、文档与切片计数） |
| `t_kb_document` | 文档（类型、路径、解析全文 `content`、状态、错误信息、字符数、切片数） |
| `t_kb_chunk` | 知识切片（内容、模型、维度、元数据 JSON；向量存 SimpleVectorStore 内存） |
| `t_ai_session` / `t_ai_message` | AI 会话、消息（引用/工具调用 JSON、置信度、need_human、工单信息、耗时） |
| `t_ai_tool` / `t_ai_tool_log` | 工具白名单配置、工具调用日志 |
| `t_biz_order` / `t_biz_course` | 模拟订单、课程库存 |
| `t_ticket` / `t_ticket_log` | 工单、工单流转日志 |
| `t_eval_dataset` / `t_eval_qa` | 评测数据集、评测题目（标准文档名、关键词） |
| `t_eval_run` | 评测运行记录（配置、指标、逐题明细 JSON） |
| `t_feedback` | 用户反馈（赞/踩、原因、补充说明、纠错答案、问题/回答快照、状态） |
| `t_pending_qa` | 待补充问答（问题、答案、来源反馈、状态、入库文档 ID） |

---

## 七、配置说明

### Nacos 配置中心（公共配置）

各服务（ka-gateway / ka-auth / ka-biz / ka-ticket / ka-knowledge / ka-ai / ka-eval）通过 `ka-common` 引入 `spring-cloud-starter-alibaba-nacos-config`，在各自 `application.yml` 中统一配置：

```yaml
spring:
  config:
    # 从 Nacos 配置中心加载公共配置
    import: "nacos:knowact-common.yaml?group=DEFAULT_GROUP&refreshEnabled=true"
  cloud:
    nacos:
      config:
        server-addr: ${NACOS_SERVER_ADDR:127.0.0.1:8848}
        username: ${NACOS_USERNAME}
        password: ${NACOS_PASSWORD}
        group: DEFAULT_GROUP
        namespace: knowact
        file-extension: yaml
      discovery:
        server-addr: ${NACOS_SERVER_ADDR:127.0.0.1:8848}
        username: ${NACOS_USERNAME}
        password: ${NACOS_PASSWORD}
        ip: 127.0.0.1
```

公共配置 `nacos/knowact-common.yaml`（Nacos 中 `namespace=knowact`、`dataId=knowact-common.yaml`、`group=DEFAULT_GROUP`）内容：

| 配置项 | 说明 |
|---|---|
| `spring.datasource.*` | MySQL 连接：`jdbc:mysql://${KNOWACT_DB_HOST:127.0.0.1}:${KNOWACT_DB_PORT:3306}/${KNOWACT_DB_NAME:knowact}`，用户名 `${KNOWACT_DB_USERNAME:root}`，密码 `${KNOWACT_DB_PASSWORD}`（必填） |
| `spring.data.redis.*` | Redis 连接：host / port 可用 `${KNOWACT_REDIS_HOST:127.0.0.1}` / `${KNOWACT_REDIS_PORT:6379}` 覆盖，密码 `${KNOWACT_REDIS_PASSWORD}`（必填）；ka-ai 会话缓存、ka-knowledge 向量检索使用 |
| `knowact.jwt.secret / expire-hours` | 网关与各服务共享的 JWT 密钥 `${KNOWACT_JWT_SECRET}`（必填）与有效期 `${KNOWACT_JWT_EXPIRE_HOURS:168}` |
| `mybatis.configuration.map-underscore-to-camel-case` | 下划线转驼峰 |
| `logging.level.com.knowact` | 业务日志级别 |

各服务本地 `application.yml` 只保留**私有配置**：`server.port`、`spring.application.name`、`spring.config.import` 与 Nacos 地址、服务专属参数（`ka-ai` 的 `spring.ai.*` / `knowact.rag.*` / OpenFeign 超时，`ka-knowledge` 的 `spring.servlet.multipart` / `knowact.upload-dir` / `knowact.demo.*` / `knowact.embedding.*`，`ka-gateway` 的路由等）。

- 修改公共配置：直接改 `nacos/knowact-common.yaml` 后执行 `scripts/init-nacos-config.ps1`，或在 Nacos 控制台 `knowact` 命名空间中在线编辑并发布（`@Value` 注入的 Bean 如需热更新可自行加 `@RefreshScope`）。
- Nacos 数据库（MySQL `nacos` 库）：`tenant_info` 仅保留 `knowact` 命名空间；`config_info` 仅保留 `knowact-common.yaml` 一条配置；旧项目的 `cart-service.yaml`、`shared-*.yaml` 等配置及其历史记录已清理。

### 环境变量（根目录 `.env`，模板见 `.env.example`）

所有密码、密钥只通过环境变量提供，`.env` 已被 `.gitignore` 忽略。`scripts/start-all.ps1` 和 `scripts/init-nacos-config.ps1` 启动时会自动加载根目录 `.env`（已存在的系统环境变量优先级更高）；手动启动 Java 前，在终端执行 `. .\scripts\load-env.ps1` 即可加载。

| 变量 | 是否必填 / 默认值 | 使用方 | 说明 |
|---|---|---|---|
| `NACOS_SERVER_ADDR` | 默认 `127.0.0.1:8848` | 全部服务 | Nacos 地址（注册发现 + 配置中心） |
| `NACOS_USERNAME` / `NACOS_PASSWORD` | 必填 | 全部服务 + `init-nacos-config.ps1` | Nacos 登录账号与密码 |
| `KNOWACT_DB_HOST` / `KNOWACT_DB_PORT` / `KNOWACT_DB_NAME` | 默认 `127.0.0.1` / `3306` / `knowact` | 依赖 MySQL 的服务 | 数据库地址、端口、库名 |
| `KNOWACT_DB_USERNAME` | 默认 `root` | 依赖 MySQL 的服务 | MySQL 用户名 |
| `KNOWACT_DB_PASSWORD` | 必填 | 依赖 MySQL 的服务 | MySQL 密码 |
| `KNOWACT_REDIS_HOST` / `KNOWACT_REDIS_PORT` | 默认 `127.0.0.1` / `6379` | ka-ai | Redis 地址、端口 |
| `KNOWACT_REDIS_PASSWORD` | 必填 | ka-ai | Redis 密码 |
| `KNOWACT_JWT_SECRET` | 必填（建议 ≥32 位随机串） | 全部服务 | 网关与各服务共享的 JWT 签名密钥，必须一致 |
| `KNOWACT_JWT_EXPIRE_HOURS` | 默认 `168` | ka-auth（网关验签不校验时长） | Token 有效期（小时） |
| `DEEPSEEK_API_KEY` | 必填（AI 问答功能） | ka-ai | DeepSeek API Key |
| `LLM_BASE_URL` / `LLM_MODEL` | 默认 `https://api.deepseek.com` / `deepseek-chat` | ka-ai | OpenAI 兼容接口地址（Spring AI 默认追加 `/v1/chat/completions`）与对话模型 |
| `EMBEDDING_MODEL` / `EMBEDDING_BASE_URL` / `EMBEDDING_API_KEY` | 模板默认 `text-embedding-v3` + 百炼兼容地址；`EMBEDDING_API_KEY` 必填 | ka-knowledge | 阿里云百炼 Embedding 配置（OpenAI 兼容接口） |

> 仅演示账号（`admin / agent1 / agent2 / user1 / admin2 / user2`，密码 `123456`）与前端登录页预填密码属于课程演示数据，不属于运行环境密钥。

### 可调参数

`ka-ai/src/main/resources/application.yml`：

```yaml
knowact:
  rag:
    top-k: 5                    # 检索片段数
    min-score: 0.16             # 检索最低综合得分阈值
    vector-weight: 0.6          # hybrid 模式下向量权重
    confidence-threshold: 0.45  # 低于该置信度自动生成人工工单
    recent-messages: 10         # Redis 缓存最近上下文条数
    recent-ttl-hours: 24
```

`ka-knowledge/src/main/resources/application.yml`：

```yaml
knowact:
  upload-dir: ./data/uploads    # 上传文件保存目录
  demo:
    enabled: true               # 是否自动导入 docs/samples 示例文档
  demo-dir: docs/samples
  embedding:
    openai:                     # 阿里云百炼 text-embedding-v3（OpenAI 兼容接口）
      name: ${EMBEDDING_MODEL:text-embedding-v3}
      base-url: ${EMBEDDING_BASE_URL:https://dashscope.aliyuncs.com/compatible-mode/v1}
      api-key: ${EMBEDDING_API_KEY:}
```

> 默认配置为阿里云百炼 `text-embedding-v3`（`EMBEDDING_BASE_URL=https://dashscope.aliyuncs.com/compatible-mode/v1`），在 `.env` 填入 `EMBEDDING_API_KEY` 后重启 `ka-knowledge` 即可生效。切换模型后需对旧文档点击「重建索引」重新向量化。

---

## 八、完整接口文档

### 8.1 通用约定

| 项目 | 说明 |
|---|---|
| 网关地址 | `http://127.0.0.1:8080`（前端通过 Vite 代理 `/api` 访问） |
| 鉴权方式 | 除白名单外，所有 `/api/**` 请求必须携带请求头 `Authorization: Bearer <JWT>`；令牌由登录/注册接口返回，有效期 7 天 |
| 网关白名单 | `GET /api/auth/health`、`POST /api/auth/login`、`POST /api/auth/register`（以及 `OPTIONS` 预检请求） |
| 鉴权透传 | 网关校验 JWT 后清理客户端伪造头，并向下游注入 `X-User-Id`、`X-Tenant-Id`、`X-Username`、`X-Role`；下游据此做租户隔离 |
| 登出/失效 | 无状态 JWT，前端删除本地 token 即可；token 无效或过期时网关直接返回 HTTP `401` 及 `{"code":401,"message":"登录已过期，请重新登录"}` |
| 统一响应 | `{"code": 200, "message": "success", "data": ...}`；业务失败为 `{"code": 400/403/404/500, "message": "原因", "data": null}`（HTTP 状态仍为 200，网关鉴权失败为 HTTP 401） |
| 分页约定 | 请求参数 `page`（默认 1）、`size`（默认 10）；返回 `PageResult`：`{"total": 100, "list": [...]}` |
| 内部接口 | `/internal/**` 不经过网关路由，仅供微服务间 OpenFeign 调用，直接访问各服务端口（如 `http://127.0.0.1:9001/internal/...`） |
| 角色 | `ADMIN` 管理员、`AGENT` 客服、`USER` 普通用户（会话/工单中 USER 仅能看到自己的数据，ADMIN/AGENT 可见同租户全部数据） |
| 知识库文档状态 | `PENDING` 排队中 / `PARSING` 解析中 / `CHUNKING` 切片中 / `EMBEDDING` 向量化中 / `DONE` 已完成 / `FAILED` 失败 |

**服务端口与路由前缀**

| 服务 | 端口 | 网关路由前缀 | 说明 |
|---|---|---|---|
| ka-gateway | 8080 | — | 统一入口、JWT 鉴权、路由转发 |
| ka-auth | 9000 | `/api/auth/**` | 登录注册、租户与成员 |
| ka-knowledge | 9001 | `/api/knowledge/**` | 知识库、文档、切片、检索 |
| ka-ai | 9002 | `/api/ai/**` | SSE 问答、会话、工具、转人工 |
| ka-ticket | 9003 | `/api/ticket/**` | 工单状态机 |
| ka-eval | 9004 | `/api/eval/**` | 评测、反馈、待补充问答、看板 |
| ka-biz | 9005 | `/api/biz/**` | 模拟订单与课程数据 |

---

### 8.2 认证服务 ka-auth（5 个接口）

| 方法 | 路径 | 鉴权 | 请求参数 / 请求体 | 返回 `data` |
|---|---|---|---|---|
| GET | `/api/auth/health` | 公开 | 无 | `{"service":"ka-auth","status":"UP"}` |
| POST | `/api/auth/login` | 公开 | `{"username":"admin","password":"123456"}` | `AuthResponse` |
| POST | `/api/auth/register` | 公开 | `{"username":"tom","password":"123456","nickname":"汤姆","tenantCode":"XC","tenantName":""}` | `AuthResponse` |
| GET | `/api/auth/me` | 登录 | 无 | `UserVO` 当前登录用户 |
| GET | `/api/auth/users` | 登录 | 无 | `List<UserVO>` 当前租户全部成员（用于工单分配） |

- `username` 至少 3 个字符、全局唯一；`password` 至少 6 位（BCrypt 存储）。
- `register` 时 `tenantCode` 填已有租户代码（种子数据：`XC` 星辰科技、`YF` 云帆教育）则加入该租户且角色为 `USER`；留空则自动创建新租户，注册人为 `ADMIN`。
- `AuthResponse`：`{"token":"eyJ...","user": UserVO}`
- `UserVO`：`{"id":1,"username":"admin","nickname":"管理员","role":"ADMIN","tenantId":1,"tenantName":"星辰科技"}`

---

### 8.3 知识库服务 ka-knowledge（13 个对外接口 + 5 个内部接口）

#### 对外接口（`/api/knowledge`）

| 方法 | 路径 | 请求参数 / 请求体 | 返回 `data` |
|---|---|---|---|
| GET | `/api/knowledge/bases` | 无 | `List<KnowledgeBase>` 当前租户知识库列表 |
| GET | `/api/knowledge/bases/{id}` | 路径参数 `id` | `KnowledgeBase` |
| POST | `/api/knowledge/bases` | `KbSaveRequest`（`name` 必填） | 新建的 `KnowledgeBase` |
| PUT | `/api/knowledge/bases/{id}` | `KbSaveRequest`（为空的字段保留原值） | 更新后的 `KnowledgeBase` |
| DELETE | `/api/knowledge/bases/{id}` | 路径参数 `id` | `null`（级联删除该库下全部文档与切片） |
| GET | `/api/knowledge/bases/{kbId}/documents` | 路径参数 `kbId` | `List<KbDocument>`（不含 `content` 全文） |
| POST | `/api/knowledge/bases/{kbId}/documents` | `multipart/form-data`，字段 `file`（pdf / docx / md / txt / markdown，≤30MB） | 新建的 `KbDocument`（`status=PENDING`，异步入库） |
| POST | `/api/knowledge/bases/{kbId}/documents/text` | `{"name":"补充说明.md","content":"...","strategy":"recursive","chunkSize":500,"chunkOverlap":80}`（`content` 必填，后三个可选） | 新建的 `KbDocument`（异步入库） |
| DELETE | `/api/knowledge/documents/{id}` | 路径参数 `id` | `null`（同时删除其切片并刷新知识库统计） |
| POST | `/api/knowledge/documents/{id}/reindex` | 路径参数 `id`（处理中的文档不允许重建） | `KbDocument`（状态重置为 `PENDING` 后异步重建） |
| GET | `/api/knowledge/documents/{id}/chunks` | 路径参数 `id` | `DocumentChunksVO`：`{doc: KbDocument, chunks: List<KbChunk>}`（不返回向量数组） |
| POST | `/api/knowledge/chunk-preview` | `ChunkPreviewRequest`（`text` 与 `docId` 二选一；`strategy` 默认 `recursive`，`chunkSize` 默认 500，`chunkOverlap` 默认 80） | `PreviewResult`（模拟切片，不影响已入库数据） |
| GET | `/api/knowledge/embedding-models` | 无 | `List<{name, provider, dim, description}>` 可用 Embedding 模型 |

**核心数据结构**

```jsonc
// KbSaveRequest
{
  "name": "产品与课程知识库",          // 必填
  "description": "描述",
  "embeddingModel": "text-embedding-v3", // 默认 text-embedding-v3
  "chunkStrategy": "recursive",       // fixed / sentence / recursive / qa，默认 recursive
  "chunkSize": 500,                   // 50 ~ 4000
  "chunkOverlap": 80                  // 0 ~ chunkSize-1
}

// KnowledgeBase
{
  "id": 1, "tenantId": 1, "name": "产品与课程知识库", "description": "...",
  "embeddingModel": "text-embedding-v3", "chunkStrategy": "recursive",
  "chunkSize": 500, "chunkOverlap": 80, "docCount": 8, "chunkCount": 11,
  "createdBy": 1, "createdAt": "2026-12-26T12:38:30", "updatedAt": "2026-12-26T12:38:30"
}

// KbDocument（查询接口不返回 content 全文；content 存于数据库供重切片/评测）
{
  "id": 5, "kbId": 1, "tenantId": 1, "name": "售后服务政策.md", "fileType": "md",
  "filePath": "...", "fileSize": 1309, "strategy": null, "chunkSize": null, "chunkOverlap": null,
  "status": "DONE", "errorMsg": null, "charCount": 544, "chunkCount": 2,
  "createdBy": 1, "createdAt": "...", "updatedAt": "..."
}

// KbChunk
{
  "id": 6, "kbId": 1, "docId": 5, "tenantId": 1, "chunkIndex": 0,
  "content": "# 售后服务政策 ...", "charCount": 468,
  "embeddingModel": "text-embedding-v3", "dim": 1024,
  "metadata": "{\"docName\":\"售后服务政策.md\",\"fileType\":\"md\",\"strategy\":\"recursive\"}",
  "createdAt": "..."
}

// PreviewResult
{
  "strategy": "sentence", "chunkSize": 200, "chunkOverlap": 20,
  "chunkCount": 5, "avgChars": 110, "maxChars": 196, "minChars": 42, "totalChars": 548,
  "chunks": [{"index": 0, "content": "...", "charCount": 196}]
}
```

#### 内部接口（不经网关，供 ka-ai / ka-eval 通过 OpenFeign 调用）

| 方法 | 路径 | 请求体 / 参数 | 返回 `data` |
|---|---|---|---|
| POST | `/internal/retrieve` | `RetrieveRequest`：`tenantId`*、`kbIds`（空/缺省=租户下全部知识库）、`query`*、`topK`=5、`mode`=`hybrid`（`hybrid`/`vector`/`keyword`）、`vectorWeight`=0.6、`minScore`=0 | `List<RetrievedChunk>` |
| POST | `/internal/eval/build-index` | `{"tenantId":1,"kbId":1,"embeddingModel":"text-embedding-v3","chunkStrategy":"fixed","chunkSize":150,"chunkOverlap":0}` | `{"indexKey":"a1b2c3d4e5f6","chunkCount":28,"dim":1024,"embeddingModel":"text-embedding-v3","chunkStrategy":"fixed","chunkSize":150,"chunkOverlap":0}` |
| POST | `/internal/eval/search` | `{"indexKey":"a1b2c3d4e5f6","query":"问题","topK":5,"mode":"hybrid","vectorWeight":0.6}` | `List<RetrievedChunk>` |
| GET | `/internal/embedding-models` | 无 | 同对外 `/api/knowledge/embedding-models` |
| POST | `/internal/kb/qa-doc` | `{"tenantId":1,"kbId":1,"question":"问题","answer":"答案","title":"可选文档名"}` | `{"docId":9,"docName":"问题.md","status":"DONE","chunkCount":1}` |

- `RetrievedChunk`：`{"chunkId":6,"docId":5,"docName":"售后服务政策.md","kbId":1,"chunkIndex":0,"content":"原文片段","score":0.5177,"vectorScore":0.1962,"keywordScore":1.0}`
- 评测索引仅保存在内存中，只保留最近一次（新评测会覆盖旧索引），服务重启后失效；`/internal/kb/qa-doc` 为同步入库（生成 `fileType=qa` 文档、单问答单切片并立即向量化）。

---

### 8.4 AI 问答服务 ka-ai（10 个对外接口 + 1 个内部接口）

#### 对外接口（`/api/ai`）

| 方法 | 路径 | 请求体 / 参数 | 返回 `data` |
|---|---|---|---|
| POST | `/api/ai/chat/stream` | `ChatRequest`：`{"sessionId":null,"message":"问题","kbIds":[1],"useTools":true}` | SSE 事件流（`text/event-stream`）：`meta` → `citations` → `delta*` → `done`（异常时 `error` 后结束） |
| POST | `/api/ai/chat/transfer` | `{"sessionId":2}`（当前用户自己的会话） | `{"ticketId":2,"ticketNo":"TK2026...","status":"CREATED","messageId":12,"message":"已为您转接人工客服，工单号：...，客服会尽快与您联系。"}` |
| GET | `/api/ai/sessions` | Query：`keyword`（匹配标题/用户名）、`page`=1、`size`=10 | `PageResult<AiSession>`（USER 仅本人会话，ADMIN/AGENT 为本租户全部） |
| GET | `/api/ai/sessions/{id}` | 路径参数 `id` | `{"session": AiSession, "messages": List<MessageVO>}` |
| GET | `/api/ai/sessions/{id}/messages` | 路径参数 `id` | `List<MessageVO>` |
| DELETE | `/api/ai/sessions/{id}` | 路径参数 `id` | `null`（同时删除消息并清理 Redis 缓存；USER 仅可删自己的会话） |
| GET | `/api/ai/stats` | 无 | `{"sessionCount":6,"messageCount":15,"todayMessages":15,"avgConfidence":0.7298,"lowConfidenceCount":1,"confidenceThreshold":0.45,"toolCallCount":2,"todayToolCalls":2}` |
| GET | `/api/ai/tools` | 无 | `List<AiTool>` |
| PUT | `/api/ai/tools/{id}` | `{"enabled":1,"whitelisted":1}`（`0/1`，字段可选，缺省保留原值） | 更新后的 `AiTool` |
| GET | `/api/ai/tools/logs` | Query：`page`=1、`size`=10 | `PageResult<AiToolLog>`（按 id 倒序） |

**SSE 事件说明**

| 事件名 | 触发时机 | `data`（JSON） |
|---|---|---|
| `meta` | 会话创建/校验后、保存用户消息后 | `{"sessionId":2,"userMessageId":1,"title":"无理由退货的期限是多久？"}` |
| `citations` | 混合检索完成后、开始生成回答前 | `List<Citation>`（`index` 从 1 开始） |
| `delta` | 模型每输出一个 token | `{"t":"文本片段"}`（用对象包裹，保留换行等空白字符） |
| `done` | 回答生成完成并落库后 | `{"sessionId":2,"messageId":2,"confidence":0.681,"needHuman":false,"ticketId":null,"ticketNo":null,"ticketStatus":null,"toolCalls":[],"latencyMs":1795,"title":"...","citations":[...]}`；低置信时 `ticketNo` 为自动生成的工单号 |
| `error` | 参数错误、会话不存在/无权访问、大模型或系统异常 | `{"message":"错误原因"}` |

**核心数据结构**

```jsonc
// ChatRequest
{
  "sessionId": null,       // 为空则新建会话；续聊传上次 meta/done 返回的 sessionId
  "message": "无理由退货的期限是多久？", // 必填，≤2000 字
  "kbIds": [1],            // 可选；空数组/缺省表示检索租户下全部知识库
  "useTools": true         // 可选，默认 true：是否启用 Function Calling 白名单工具
}

// AiSession
{
  "id": 2, "tenantId": 1, "userId": 3, "username": "user1", "title": "无理由退货的期限是多久？",
  "channel": "WEB", "messageCount": 7, "lastConfidence": 0.92,
  "createdAt": "...", "updatedAt": "..."
}

// MessageVO（会话详情/消息列表）
{
  "id": 2, "sessionId": 2, "role": "ASSISTANT", "content": "无理由退货的期限是：自签收次日起 7 个自然日内... [1]",
  "citations": [Citation], "toolCalls": [ToolInvocation],
  "confidence": 0.681, "needHuman": false, "ticketId": null, "ticketNo": null,
  "latencyMs": 1795, "createdAt": "..."
}

// Citation
{
  "index": 1, "chunkId": 6, "docId": 5, "docName": "售后服务政策.md", "kbId": 1,
  "content": "原文片段", "score": 0.5177, "vectorScore": 0.1962, "keywordScore": 1.0,
  "used": true             // 回答正文是否实际出现 [index] 标记
}

// ToolInvocation
{
  "toolKey": "query_order",
  "arguments": "{\"orderNo\":\"ORD20260001\"}",
  "result": "{\"orderNo\":\"ORD20260001\",\"productName\":\"KnowBox Pro 智能网关\",\"amount\":399.00,\"status\":\"已发货\",\"logistics\":\"顺丰速运 SF1234567890，预计明日送达\",\"createdAt\":\"2026-12-20T10:15\"}",
  "success": true, "durationMs": 669
}

// AiTool
{
  "id": 1, "toolKey": "query_order", "displayName": "查订单", "description": "根据订单号查询订单状态、商品、金额与物流信息",
  "serviceName": "ka-biz", "paramsHint": "orderNo", "enabled": 1, "whitelisted": 1, "updatedAt": "..."
}

// AiToolLog
{
  "id": 1, "tenantId": 1, "sessionId": 2, "toolKey": "query_order",
  "arguments": "{\"orderNo\":\"ORD20260001\"}", "result": "...", "success": 1, "durationMs": 669, "createdAt": "..."
}
```

- 工具 key 与含义：`query_order` 查订单、`query_course_stock` 查课程/库存、`create_ticket` 建人工工单、`search_knowledge` 查知识库；仅 `enabled=1 && whitelisted=1` 会暴露给模型。
- 低置信自动兜底：`confidence < knowact.rag.confidence-threshold`（默认 0.45）且模型未自行调用 `create_ticket` 时，自动通过 ka-ticket 内部接口创建 `source=AI_FALLBACK` 工单，工单号随 `done` 事件返回并写入消息记录。

#### 内部接口

| 方法 | 路径 | 参数 | 返回 `data` |
|---|---|---|---|
| GET | `/internal/ai/message-context` | `tenantId`、`messageId` | `{"messageId":2,"sessionId":2,"userId":3,"question":"无理由退货的期限是多久？","answer":"原回答","confidence":0.681,"needHuman":false,"ticketNo":null}`（供 ka-eval 提交反馈时补齐问题/回答快照） |

---

### 8.5 工单服务 ka-ticket（8 个对外接口 + 1 个内部接口）

#### 对外接口（`/api/ticket`）

| 方法 | 路径 | 权限 | 请求体 / 参数 | 状态流转 | 返回 `data` |
|---|---|---|---|---|---|
| POST | `/api/ticket/create` | 登录用户 | `{"subject":"主题","description":"描述","priority":"MEDIUM","sessionId":2,"messageId":1}`（`subject` 必填，`priority`：`LOW/MEDIUM/HIGH` 默认 `MEDIUM`） | — → `CREATED` | 新建 `Ticket`（`source=USER_MANUAL`） |
| GET | `/api/ticket/list` | 登录用户（USER 仅本人） | Query：`status`、`keyword`（匹配工单号/主题）、`page`=1、`size`=10 | — | `PageResult<Ticket>` |
| GET | `/api/ticket/stats` | 登录用户 | 无 | — | `{"CREATED":2,"ASSIGNED":0,"PROCESSING":0,"RESOLVED":0,"CLOSED":1,"total":3}` |
| GET | `/api/ticket/{id}` | 登录用户（USER 仅本人） | 路径参数 `id` | — | `{"ticket": Ticket, "logs": List<TicketLog>}`（日志按时间正序） |
| POST | `/api/ticket/{id}/assign` | ADMIN / AGENT | `{"assigneeId":2,"assigneeName":"客服小艾"}`（`assigneeId` 必填；`assigneeName` 缺省为 `客服{id}`） | `CREATED` → `ASSIGNED` | 更新后的 `Ticket` |
| POST | `/api/ticket/{id}/start` | ADMIN / AGENT | 无 | `ASSIGNED` → `PROCESSING` | 更新后的 `Ticket` |
| POST | `/api/ticket/{id}/resolve` | ADMIN / AGENT | `{"resolution":"处理结果说明"}`（必填） | `PROCESSING` → `RESOLVED` | 更新后的 `Ticket` |
| POST | `/api/ticket/{id}/follow-up` | ADMIN / AGENT | `{"satisfied":true,"remark":"回访备注"}`（`satisfied` 必填：`true` 满意关闭，`false` 不满意退回） | `RESOLVED` → `CLOSED`（满意）/ `PROCESSING`（不满意，清空 resolution 与 resolvedAt） | 更新后的 `Ticket` |

- 非法状态流转或并发状态变化返回 `code=400`，消息如：`工单状态[已分配]不允许执行[处理完成]`。
- 仅 `ADMIN / AGENT` 可执行 assign / start / resolve / follow-up，普通用户操作返回 `code=403`。

**核心数据结构**

```jsonc
// Ticket
{
  "id": 2, "ticketNo": "TK20261226124154978", "tenantId": 1, "userId": 3, "username": "user1",
  "sessionId": 2, "messageId": null,
  "source": "USER_MANUAL",          // AI_FALLBACK（AI低置信） / USER_MANUAL（用户点转人工/手动创建） / AGENT_TOOL（模型调用 create_ticket）
  "subject": "用户转人工：无理由退货的期限是多久？", "description": "用户点击「转人工」。最近对话：...",
  "priority": "MEDIUM",             // LOW / MEDIUM / HIGH
  "status": "CLOSED",               // CREATED / ASSIGNED / PROCESSING / RESOLVED / CLOSED
  "assigneeId": 2, "assigneeName": "客服小艾",
  "resolution": "已联系用户并补发物流说明，问题已解决",
  "satisfied": 1,                   // 回访满意度：1 满意 / 0 不满意
  "followUpRemark": "回访满意，问题已解决",
  "createdAt": "...", "assignedAt": "...", "resolvedAt": "...", "closedAt": "...", "updatedAt": "..."
}

// TicketLog
{
  "id": 1, "ticketId": 2, "action": "FOLLOW_UP",   // CREATE / ASSIGN / START / RESOLVE / FOLLOW_UP
  "fromStatus": "RESOLVED", "toStatus": "CLOSED",
  "operatorId": 1, "operatorName": "admin", "remark": "回访满意，工单关闭：回访满意，问题已解决", "createdAt": "..."
}
```

#### 内部接口

| 方法 | 路径 | 请求体 | 返回 `data` |
|---|---|---|---|
| POST | `/internal/ticket/create` | `{"tenantId":1,"userId":3,"username":"user1","source":"AGENT_TOOL","sessionId":2,"messageId":null,"subject":"主题","description":"描述","priority":"MEDIUM"}`（`tenantId`、`userId`、`subject` 必填；`source` 默认 `AGENT_TOOL`） | 新建的 `Ticket` |

---

### 8.6 业务数据服务 ka-biz（2 个对外接口 + 3 个内部接口）

| 方法 | 路径 | 鉴权 | 请求参数 | 返回 `data` |
|---|---|---|---|---|
| GET | `/api/biz/orders` | 登录 | 无（租户取自登录上下文） | `List<BizOrder>` 当前租户全部模拟订单 |
| GET | `/api/biz/courses` | 登录 | 无（租户取自登录上下文） | `List<BizCourse>` 当前租户全部课程与库存 |
| GET | `/internal/biz/order` | 内部 | `tenantId`、`orderNo` | `BizOrder`，不存在时为 `null` |
| GET | `/internal/biz/orders` | 内部 | `tenantId`、`userId`（可选） | `List<BizOrder>`（不传 `userId` 返回租户全部） |
| GET | `/internal/biz/courses` | 内部 | `tenantId`、`keyword`（可选，匹配名称/分类/讲师/描述） | `List<BizCourse>` |

```jsonc
// BizOrder
{"id":1,"orderNo":"ORD20260001","tenantId":1,"userId":3,"productName":"KnowBox Pro 智能网关","amount":399.00,"status":"已发货","logistics":"顺丰速运 SF1234567890，预计明日送达","createdAt":"2026-12-20T10:15:00"}
// BizCourse
{"id":3,"tenantId":1,"name":"AI Agent 开发实战","category":"人工智能","teacher":"王老师","price":2999.00,"stock":0,"status":"SOLD_OUT","description":"周期10周，FastAPI+LangGraph+Milvus多Agent企业级项目，当前名额已满可登记候补","updatedAt":"..."}
```

---

### 8.7 评测与反馈服务 ka-eval（21 个对外接口）

#### 8.7.1 评测数据集与题目

| 方法 | 路径 | 请求体 / 参数 | 返回 `data` |
|---|---|---|---|
| GET | `/api/eval/datasets` | Query：`kbId`（可选） | `List<EvalDataset>`（当前租户，按 id 倒序） |
| POST | `/api/eval/datasets` | `{"kbId":1,"name":"数据集名称","description":"描述"}`（`kbId`、`name` 必填） | 新建的 `EvalDataset` |
| DELETE | `/api/eval/datasets/{id}` | 路径参数 `id` | `null`（同时删除该数据集下的全部题目） |
| GET | `/api/eval/datasets/{id}/qas` | 路径参数 `id` | `List<EvalQa>`（按 id 正序） |
| POST | `/api/eval/qas` | `EvalQaRequest`（`datasetId`、`question` 必填） | 新建的 `EvalQa` |
| PUT | `/api/eval/qas/{id}` | `EvalQaRequest`（为空的字段保留原值） | 更新后的 `EvalQa` |
| DELETE | `/api/eval/qas/{id}` | 路径参数 `id` | `null` |

```jsonc
// EvalQaRequest
{
  "datasetId": 1,
  "question": "无理由退货的期限是多久？",
  "expectedAnswer": "自签收次日起7个自然日内可无理由退货",
  "expectedDocNames": ["售后服务政策.md"],     // 标准答案所在文档名（用于 Recall@K / 命中率判定）
  "expectedKeywords": ["7","自然日","无理由"]  // 答案关键词（用于关键词命中率）
}

// EvalDataset
{"id":1,"tenantId":1,"kbId":1,"name":"产品与课程知识库 QA 评测集","description":"30 条问答...","createdAt":"..."}

// EvalQa（数据库原样返回，两个标注字段为 JSON 字符串）
{
  "id": 1, "datasetId": 1, "tenantId": 1, "question": "无理由退货的期限是多久？",
  "expectedAnswer": "自签收次日起7个自然日内可无理由退货",
  "expectedDocNames": "[\"售后服务政策.md\"]",
  "expectedKeywords": "[\"7\",\"自然日\",\"无理由\"]",
  "createdAt": "..."
}
```

#### 8.7.2 评测选项与运行

| 方法 | 路径 | 请求体 / 参数 | 返回 `data` |
|---|---|---|---|
| GET | `/api/eval/options` | 无 | `{"embeddingModels":[{name,provider,dim,description}],"strategies":[{code,label}],"defaults":{chunkStrategy,chunkSize,chunkOverlap,topK,mode,vectorWeight}}` |
| POST | `/api/eval/runs` | `RunRequest`（`datasetId` 必填，其余可选有默认值） | 评测完成后的 `EvalRun`（同步执行，含全部指标与逐题明细；失败抛业务异常且记录 `status=FAILED`） |
| GET | `/api/eval/runs` | Query：`datasetId`（可选） | `List<EvalRun>`（当前租户，按 id 倒序；`detail` 为大 JSON 字符串） |
| GET | `/api/eval/runs/{id}` | 路径参数 `id` | `EvalRun`（含 `detail` 逐题明细 JSON 字符串） |
| DELETE | `/api/eval/runs/{id}` | 路径参数 `id` | `null` |
| GET | `/api/eval/dashboard` | Query：`days`（默认 14，1~90） | 看板聚合数据（见下方结构） |

```jsonc
// RunRequest（POST /api/eval/runs）
{
  "datasetId": 1,
  "kbId": 1,                       // 可选，缺省使用数据集关联的知识库
  "name": "text-embedding-v3 · recursive(500/80) · hybrid", // 可选，缺省自动生成
  "embeddingModel": "text-embedding-v3", // 默认 text-embedding-v3
  "chunkStrategy": "recursive",    // recursive / sentence / fixed / qa
  "chunkSize": 500,
  "chunkOverlap": 80,
  "topK": 5,
  "mode": "hybrid",                // hybrid / vector / keyword
  "vectorWeight": 0.6              // hybrid 模式下向量得分权重
}

// EvalRun
{
  "id": 1, "tenantId": 1, "datasetId": 1, "kbId": 1,
  "name": "text-embedding-v3 · recursive(500/80) · hybrid",
  "embeddingModel": "text-embedding-v3", "chunkStrategy": "recursive",
  "chunkSize": 500, "chunkOverlap": 80, "topK": 5, "mode": "hybrid", "vectorWeight": 0.6,
  "chunkCount": 10, "qaCount": 30,
  "recallAtK": 1.0, "hitRate": 1.0, "mrr": 1.0, "keywordHitRate": 1.0, "avgLatencyMs": 7,
  "status": "DONE",               // RUNNING / DONE / FAILED
  "errorMsg": null,
  "detail": "{\"indexKey\":\"...\",\"chunkCount\":10,\"dim\":1024,\"topK\":5,\"mode\":\"hybrid\",\"vectorWeight\":0.6,\"questions\":[...]}", // JSON 字符串
  "createdBy": 1, "createdAt": "..."
}

// detail 字段解析后的结构
{
  "indexKey": "a1b2c3d4e5f6", "chunkCount": 10, "dim": 1024, "topK": 5, "mode": "hybrid", "vectorWeight": 0.6,
  "questions": [
    {
      "qaId": 1, "question": "无理由退货的期限是多久？", "expectedAnswer": "...",
      "expectedDocNames": ["售后服务政策.md"], "expectedKeywords": ["7","自然日","无理由"],
      "recallHit": true, "hitAt1": true, "firstRank": 1, "keywordHit": true, "latencyMs": 5,
      "results": [
        {"rank":1,"docName":"售后服务政策.md","chunkId":6,"score":0.5177,"vectorScore":0.1962,"keywordScore":1.0,"relevant":true,"preview":"片段预览..."}
      ]
    }
  ]
}

// GET /api/eval/dashboard?days=14
{
  "summary": {
    "qaCount": 30, "datasetCount": 1, "runCount": 4, "bestRecall": 1.0, "avgRecall": 1.0,
    "feedbackUp": 0, "feedbackDown": 1, "pendingQaCount": 0, "convertedQaCount": 1
  },
  "runs": [ {"id":1,"name":"...","embeddingModel":"text-embedding-v3","chunkStrategy":"recursive","chunkSize":500,"topK":5,"mode":"hybrid","chunkCount":10,"recallAtK":1.0,"hitRate":1.0,"mrr":1.0,"keywordHitRate":1.0,"avgLatencyMs":7,"createdAt":"..."} ], // 最近 12 条 DONE，按时间正序
  "modelCompare": [ {"label":"text-embedding-v3","recallAtK":1.0,"hitRate":0.9889,"mrr":0.9944,"runs":3} ],        // 按 Embedding 模型聚合
  "strategyCompare": [ {"label":"fixed · 150/0","recallAtK":1.0,"hitRate":0.9667,"mrr":0.9833,"runs":1} ],     // 按「策略 · 大小/重叠」聚合
  "feedbackTrend": [ {"date":"2026-12-13","up":0,"down":0}, ... ], // 最近 days 天，缺失日期补 0
  "pendingStatus": [ {"status":"PENDING","count":0}, {"status":"CONVERTED","count":1}, {"status":"REJECTED","count":0} ]
}
```

#### 8.7.3 反馈闭环

| 方法 | 路径 | 请求体 / 参数 | 返回 `data` |
|---|---|---|---|
| POST | `/api/eval/feedback` | `FeedbackRequest`：`messageId`*、`type`*（`UP` / `DOWN`）、`sessionId?`、`reason?`、`comment?`、`correctedAnswer?`、`question?`、`answer?` | `Feedback`（同一用户对同一 `messageId` 重复提交会覆盖更新并重置状态为 `NEW`；未传 `question/answer/sessionId` 时经 Feign 调 ka-ai 的内部接口补齐） |
| GET | `/api/eval/feedback` | Query：`type`（`UP`/`DOWN`）、`status`（`NEW`/`PROMOTED`/`IGNORED`）、`page`=1、`size`=10 | `PageResult<Feedback>`（按 id 倒序） |
| POST | `/api/eval/feedback/{id}/ignore` | 无 | `Feedback`（`status=IGNORED`） |
| POST | `/api/eval/feedback/{id}/promote` | `{"kbId":1}`（可选，暂存目标知识库） | 新建的 `PendingQa`（`status=PENDING`）；同一反馈重复沉淀返回已有记录；对应反馈变为 `PROMOTED`；答案优先取 `correctedAnswer`，其次 `comment`，最后原回答 |
| GET | `/api/eval/pending-qas` | Query：`status`（`PENDING`/`CONVERTED`/`REJECTED`）、`page`=1、`size`=10 | `PageResult<PendingQa>` |
| PUT | `/api/eval/pending-qas/{id}` | `{"question":"...","answer":"...","kbId":1}`（字段可选，空则保留） | 更新后的 `PendingQa` |
| POST | `/api/eval/pending-qas/{id}/approve` | `{"kbId":1}`（可选，优先于记录上的 `kbId`；均空则报错） | `{"pendingQa": PendingQa, "docId": 9, "docName": "无理由退货的期限是多久？.md", "chunkCount": 1, "status": "DONE"}`；问答变为 `CONVERTED` 并记录 `convertedDocId` |
| POST | `/api/eval/pending-qas/{id}/reject` | 无 | `PendingQa`（`status=REJECTED`） |

```jsonc
// Feedback
{
  "id": 1, "tenantId": 1, "messageId": 2, "sessionId": 2, "userId": 3, "username": "user1",
  "type": "DOWN", "reason": "答案不完整", "comment": "",
  "correctedAnswer": "支持7天无理由退货，同时15天内质量问题可免费换货，整机保修1年。",
  "question": "无理由退货的期限是多久？", "answer": "原回答内容",
  "status": "NEW",           // NEW 待处理 / PROMOTED 已沉淀 / IGNORED 已忽略
  "createdAt": "...", "updatedAt": "..."
}

// PendingQa
{
  "id": 1, "tenantId": 1, "kbId": 1,
  "question": "无理由退货的期限是多久？", "answer": "支持7天无理由退货...",
  "sourceFeedbackId": 1,
  "status": "PENDING",       // PENDING 待审核 / CONVERTED 已入库 / REJECTED 已驳回
  "convertedDocId": null,    // 审核通过后为 ka-knowledge 中生成的 QA 文档 ID
  "createdAt": "...", "updatedAt": "..."
}
```

---

### 8.8 完整调用示例（curl）

> 以下为 bash 示例（Git Bash / WSL 可直接执行；Windows PowerShell 请使用 `curl.exe`，注意 JSON 引号转义，或直接使用 Vue3 后台页面 / Postman 调试）。

```bash
# 1. 登录获取 token
TOKEN=$(curl -s -X POST http://127.0.0.1:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"123456"}' | jq -r '.data.token')

# 2. 查看知识库与文档
curl -s http://127.0.0.1:8080/api/knowledge/bases -H "Authorization: Bearer $TOKEN"
curl -s http://127.0.0.1:8080/api/knowledge/bases/1/documents -H "Authorization: Bearer $TOKEN"

# 3. 上传 Markdown 文档（multipart/form-data，字段名 file）
curl -s -X POST http://127.0.0.1:8080/api/knowledge/bases/1/documents \
  -H "Authorization: Bearer $TOKEN" -F "file=@docs/samples/售后服务政策.md"

# 4. 切片预览（不影响已入库切片）
curl -s -X POST http://127.0.0.1:8080/api/knowledge/chunk-preview \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"docId":5,"strategy":"sentence","chunkSize":200,"chunkOverlap":20}'

# 5. SSE 流式问答（-N 关闭缓冲，逐行输出 meta / citations / delta / done）
curl -N -X POST http://127.0.0.1:8080/api/ai/chat/stream \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"sessionId":null,"message":"无理由退货的期限是多久？","kbIds":[1],"useTools":true}'

# 6. 工具调用问答（查订单）
curl -N -X POST http://127.0.0.1:8080/api/ai/chat/stream \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"message":"帮我查一下订单 ORD20260001 的物流状态","kbIds":[1],"useTools":true}'

# 7. 运行一次检索评测（对比 fixed 150/0 分块策略）
curl -s -X POST http://127.0.0.1:8080/api/eval/runs \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"datasetId":1,"kbId":1,"embeddingModel":"text-embedding-v3","chunkStrategy":"fixed","chunkSize":150,"chunkOverlap":0,"topK":5,"mode":"hybrid","vectorWeight":0.6}'

# 8. 查看评测看板数据
curl -s "http://127.0.0.1:8080/api/eval/dashboard?days=14" -H "Authorization: Bearer $TOKEN"

# 9. 反馈闭环：踩 + 纠错 -> 沉淀待补充问答 -> 审核入库
curl -s -X POST http://127.0.0.1:8080/api/eval/feedback \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"messageId":2,"type":"DOWN","reason":"答案不完整","correctedAnswer":"支持7天无理由退货，同时15天内质量问题可免费换货，整机保修1年。"}'
curl -s -X POST http://127.0.0.1:8080/api/eval/feedback/1/promote \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{"kbId":1}'
curl -s -X POST http://127.0.0.1:8080/api/eval/pending-qas/1/approve \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{"kbId":1}'

# 10. 工单状态机流转（需 ADMIN / AGENT）
curl -s -X POST http://127.0.0.1:8080/api/ticket/2/assign \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{"assigneeId":2,"assigneeName":"客服小艾"}'
curl -s -X POST http://127.0.0.1:8080/api/ticket/2/start -H "Authorization: Bearer $TOKEN"
curl -s -X POST http://127.0.0.1:8080/api/ticket/2/resolve \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{"resolution":"已联系用户并处理完成"}'
curl -s -X POST http://127.0.0.1:8080/api/ticket/2/follow-up \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{"satisfied":true,"remark":"回访满意"}'
```

---

## 九、常见问题与注意点

1. **端口占用**：8080 / 9000~9005 / 5173；启动前可执行 `scripts/stop-all.ps1` 或检查 `netstat -ano | findstr :8080`。
2. **服务启动顺序**：建议先启动 `ka-auth / ka-biz / ka-ticket / ka-knowledge`（等 10 秒左右完成注册与示例文档入库），再启动 `ka-ai / ka-eval / ka-gateway`；Feign 第一次调用前需确保目标服务已在 Nacos 注册。
3. **Nacos 版本与命名空间**：本项目使用 Spring Cloud Alibaba 2025.0.0.0，客户端为 nacos-client 3.0.3，在本机 Nacos 2.1.0（Docker）上已实测注册发现与配置中心正常。注意：3.x 客户端在默认 `public` 命名空间下读取配置与老版本服务端不兼容（会得到空内容），因此公共配置放在自定义命名空间 `knowact`（`spring.cloud.nacos.config.namespace: knowact`）；服务注册发现仍使用默认命名空间。Nacos 地址与账号通过环境变量 `NACOS_SERVER_ADDR / NACOS_USERNAME / NACOS_PASSWORD` 配置（见 `.env.example`），修改后重新执行 `scripts/init-nacos-config.ps1` 并重启服务即可。
4. **DeepSeek 调用失败**：检查 `DEEPSEEK_API_KEY` 是否在启动服务的终端中生效；前端会在对话气泡内展示 `error` 事件内容。
5. **Embedding 说明**：DeepSeek 未提供 Embedding 接口，项目接入阿里云百炼 `text-embedding-v3`（OpenAI 兼容接口），需在 `.env` 配置 `EMBEDDING_API_KEY`；向量存储在 Spring AI `SimpleVectorStore` 内存中，MySQL 只存切片原文与元数据。服务重启后 `VectorStoreInitializer` 会自动从 MySQL 切片重建内存向量；切换嵌入模型后需对旧文档点击「重建索引」，评测则在内存中临时重建索引不受影响。
6. **重置演示数据**：重新执行 `sql/init.sql`，然后重启 `ka-knowledge` 即可重新导入示例文档；`t_ai_*`、`t_eval_*`、`t_ticket`、`t_feedback`、`t_pending_qa` 会一并清空。
7. **工作目录**：`ka-knowledge` 的示例文档目录 `docs/samples` 与上传目录 `./data/uploads` 均相对启动工作目录，请从项目根目录启动（`scripts/start-all.ps1` 已设置 `-WorkingDirectory` 为项目根目录）。
8. **网关提示 deprecated**：Spring Cloud Gateway 4.3.x 启动时会提示 `spring-cloud-gateway-server is deprecated`，不影响使用；升级到 Spring Cloud 2025.1+ 后可替换为 `spring-cloud-starter-gateway-server-webflux`。
9. **启动报 `Could not resolve placeholder 'KNOWACT_DB_PASSWORD'` / `'NACOS_PASSWORD'` / `'KNOWACT_JWT_SECRET'` 等**：说明当前进程缺少环境变量。请复制 `.env.example` 为 `.env` 并填写真实值，然后使用 `scripts/start-all.ps1` 启动（脚本会自动加载 `.env`）；若手动 `java -jar`，先在终端执行 `. .\scripts\load-env.ps1`。在 IDE 中直接运行启动类时，需在 Run Configuration 中导入 `.env` 或配置同名环境变量。
