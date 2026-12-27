-- ===========================================================
-- KnowAct AI 全栈平台 初始化脚本（MySQL 8.0）
-- 幂等：重复执行会重建所有表并写入种子数据
-- ===========================================================
CREATE DATABASE IF NOT EXISTS knowact DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE knowact;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS t_ai_tool_log;
DROP TABLE IF EXISTS t_ai_tool;
DROP TABLE IF EXISTS t_ai_message;
DROP TABLE IF EXISTS t_ai_session;
DROP TABLE IF EXISTS t_ticket_log;
DROP TABLE IF EXISTS t_ticket;
DROP TABLE IF EXISTS t_biz_order;
DROP TABLE IF EXISTS t_biz_course;
DROP TABLE IF EXISTS t_kb_chunk;
DROP TABLE IF EXISTS t_kb_document;
DROP TABLE IF EXISTS t_knowledge_base;
DROP TABLE IF EXISTS t_feedback;
DROP TABLE IF EXISTS t_pending_qa;
DROP TABLE IF EXISTS t_eval_run;
DROP TABLE IF EXISTS t_eval_qa;
DROP TABLE IF EXISTS t_eval_dataset;
DROP TABLE IF EXISTS t_user;
DROP TABLE IF EXISTS t_tenant;

SET FOREIGN_KEY_CHECKS = 1;

-- ---------------- 租户与用户 ----------------
CREATE TABLE t_tenant (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(64) NOT NULL,
    code VARCHAR(32) NOT NULL UNIQUE,
    status TINYINT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE = InnoDB COMMENT '租户';

CREATE TABLE t_user (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    username VARCHAR(64) NOT NULL UNIQUE,
    password VARCHAR(100) NOT NULL,
    nickname VARCHAR(64),
    role VARCHAR(16) NOT NULL DEFAULT 'USER' COMMENT 'ADMIN/AGENT/USER',
    status TINYINT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_user_tenant (tenant_id)
) ENGINE = InnoDB COMMENT '用户';

-- ---------------- 知识库 ----------------
CREATE TABLE t_knowledge_base (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    embedding_model VARCHAR(64) NOT NULL DEFAULT 'text-embedding-v3',
    chunk_strategy VARCHAR(32) NOT NULL DEFAULT 'recursive' COMMENT 'fixed/sentence/recursive/qa',
    chunk_size INT NOT NULL DEFAULT 500,
    chunk_overlap INT NOT NULL DEFAULT 80,
    doc_count INT NOT NULL DEFAULT 0,
    chunk_count INT NOT NULL DEFAULT 0,
    created_by BIGINT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_kb_tenant (tenant_id)
) ENGINE = InnoDB COMMENT '知识库';

CREATE TABLE t_kb_document (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    kb_id BIGINT NOT NULL,
    tenant_id BIGINT NOT NULL,
    name VARCHAR(255) NOT NULL,
    file_type VARCHAR(16) NOT NULL COMMENT 'pdf/docx/md/txt/qa',
    file_path VARCHAR(500),
    file_size BIGINT NOT NULL DEFAULT 0,
    content LONGTEXT COMMENT '解析后的纯文本，用于重切片与评测重建索引',
    strategy VARCHAR(32) COMMENT '为空则使用知识库默认切片策略',
    chunk_size INT,
    chunk_overlap INT,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/PARSING/CHUNKING/EMBEDDING/DONE/FAILED',
    error_msg VARCHAR(500),
    char_count INT NOT NULL DEFAULT 0,
    chunk_count INT NOT NULL DEFAULT 0,
    created_by BIGINT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_doc_kb (kb_id)
) ENGINE = InnoDB COMMENT '知识库文档';

CREATE TABLE t_kb_chunk (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    kb_id BIGINT NOT NULL,
    doc_id BIGINT NOT NULL,
    tenant_id BIGINT NOT NULL,
    chunk_index INT NOT NULL,
    content TEXT NOT NULL,
    char_count INT NOT NULL DEFAULT 0,
    embedding LONGTEXT COMMENT '向量 JSON 数组',
    embedding_model VARCHAR(64) NOT NULL,
    dim INT NOT NULL DEFAULT 0,
    metadata VARCHAR(1000) COMMENT 'JSON: {docName, fileType, strategy}',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_chunk_kb (kb_id),
    KEY idx_chunk_doc (doc_id)
) ENGINE = InnoDB COMMENT '知识切片';

-- ---------------- AI 会话 ----------------
CREATE TABLE t_ai_session (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    username VARCHAR(64),
    title VARCHAR(200) NOT NULL,
    channel VARCHAR(16) NOT NULL DEFAULT 'WEB',
    message_count INT NOT NULL DEFAULT 0,
    last_confidence DECIMAL(5, 4),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_session_tenant (tenant_id),
    KEY idx_session_user (user_id)
) ENGINE = InnoDB COMMENT 'AI 会话';

CREATE TABLE t_ai_message (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    session_id BIGINT NOT NULL,
    tenant_id BIGINT NOT NULL,
    user_id BIGINT,
    role VARCHAR(16) NOT NULL COMMENT 'USER/ASSISTANT',
    content LONGTEXT NOT NULL,
    citations LONGTEXT COMMENT 'JSON 引用片段数组',
    tool_calls LONGTEXT COMMENT 'JSON 工具调用数组',
    confidence DECIMAL(5, 4),
    need_human TINYINT NOT NULL DEFAULT 0,
    ticket_id BIGINT,
    ticket_no VARCHAR(32),
    latency_ms INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_msg_session (session_id)
) ENGINE = InnoDB COMMENT 'AI 消息';

CREATE TABLE t_ai_tool (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    tool_key VARCHAR(64) NOT NULL UNIQUE COMMENT '与 @Tool name 一致',
    display_name VARCHAR(64) NOT NULL,
    description VARCHAR(255),
    service_name VARCHAR(32) COMMENT '所属微服务',
    params_hint VARCHAR(255),
    enabled TINYINT NOT NULL DEFAULT 1,
    whitelisted TINYINT NOT NULL DEFAULT 1,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE = InnoDB COMMENT 'Function Calling 工具白名单配置';

CREATE TABLE t_ai_tool_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    session_id BIGINT,
    tool_key VARCHAR(64) NOT NULL,
    arguments VARCHAR(1000),
    result TEXT,
    success TINYINT NOT NULL DEFAULT 1,
    duration_ms INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_toollog_tenant (tenant_id)
) ENGINE = InnoDB COMMENT '工具调用日志';

-- ---------------- 业务（订单/课程） ----------------
CREATE TABLE t_biz_order (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_no VARCHAR(32) NOT NULL UNIQUE,
    tenant_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    product_name VARCHAR(200) NOT NULL,
    amount DECIMAL(10, 2) NOT NULL,
    status VARCHAR(20) NOT NULL,
    logistics VARCHAR(255),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_order_tenant (tenant_id)
) ENGINE = InnoDB COMMENT '模拟订单';

CREATE TABLE t_biz_course (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    category VARCHAR(32),
    teacher VARCHAR(32),
    price DECIMAL(10, 2) NOT NULL,
    stock INT NOT NULL DEFAULT 0,
    status VARCHAR(16) NOT NULL DEFAULT 'ON_SALE' COMMENT 'ON_SALE/SOLD_OUT/OFF_SHELF',
    description VARCHAR(500),
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_course_tenant (tenant_id)
) ENGINE = InnoDB COMMENT '模拟课程与库存';

-- ---------------- 工单（人工兜底状态机） ----------------
CREATE TABLE t_ticket (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    ticket_no VARCHAR(32) NOT NULL UNIQUE,
    tenant_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    username VARCHAR(64),
    session_id BIGINT,
    message_id BIGINT,
    source VARCHAR(20) NOT NULL DEFAULT 'USER_MANUAL' COMMENT 'AI_FALLBACK/USER_MANUAL/AGENT_TOOL',
    subject VARCHAR(200) NOT NULL,
    description TEXT,
    priority VARCHAR(16) NOT NULL DEFAULT 'MEDIUM' COMMENT 'LOW/MEDIUM/HIGH',
    status VARCHAR(20) NOT NULL DEFAULT 'CREATED' COMMENT 'CREATED/ASSIGNED/PROCESSING/RESOLVED/CLOSED',
    assignee_id BIGINT,
    assignee_name VARCHAR(64),
    resolution TEXT,
    satisfied TINYINT COMMENT '回访满意度：1满意 0不满意',
    follow_up_remark VARCHAR(500),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    assigned_at DATETIME,
    resolved_at DATETIME,
    closed_at DATETIME,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_ticket_tenant (tenant_id),
    KEY idx_ticket_status (status)
) ENGINE = InnoDB COMMENT '人工工单';

CREATE TABLE t_ticket_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    ticket_id BIGINT NOT NULL,
    action VARCHAR(20) NOT NULL COMMENT 'CREATE/ASSIGN/START/RESOLVE/FOLLOW_UP',
    from_status VARCHAR(20),
    to_status VARCHAR(20),
    operator_id BIGINT,
    operator_name VARCHAR(64),
    remark VARCHAR(500),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_ticketlog_ticket (ticket_id)
) ENGINE = InnoDB COMMENT '工单流转日志';

-- ---------------- 评测与反馈闭环 ----------------
CREATE TABLE t_eval_dataset (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    kb_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE = InnoDB COMMENT '评测数据集';

CREATE TABLE t_eval_qa (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    dataset_id BIGINT NOT NULL,
    tenant_id BIGINT NOT NULL,
    question VARCHAR(500) NOT NULL,
    expected_answer VARCHAR(1000),
    expected_doc_names VARCHAR(500) COMMENT 'JSON 数组：标准答案所在文档名',
    expected_keywords VARCHAR(500) COMMENT 'JSON 数组：答案应包含的关键词',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_qa_dataset (dataset_id)
) ENGINE = InnoDB COMMENT '评测问答对';

CREATE TABLE t_eval_run (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    dataset_id BIGINT NOT NULL,
    kb_id BIGINT NOT NULL,
    name VARCHAR(120) NOT NULL,
    embedding_model VARCHAR(64) NOT NULL,
    chunk_strategy VARCHAR(32) NOT NULL,
    chunk_size INT NOT NULL,
    chunk_overlap INT NOT NULL,
    top_k INT NOT NULL DEFAULT 5,
    mode VARCHAR(16) NOT NULL DEFAULT 'hybrid' COMMENT 'hybrid/vector/keyword',
    vector_weight DECIMAL(4, 2) NOT NULL DEFAULT 0.60,
    chunk_count INT NOT NULL DEFAULT 0,
    qa_count INT NOT NULL DEFAULT 0,
    recall_at_k DECIMAL(5, 4),
    hit_rate DECIMAL(5, 4),
    mrr DECIMAL(5, 4),
    keyword_hit_rate DECIMAL(5, 4),
    avg_latency_ms INT,
    status VARCHAR(16) NOT NULL DEFAULT 'DONE',
    error_msg VARCHAR(500),
    detail LONGTEXT COMMENT 'JSON 每题检索明细',
    created_by BIGINT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_run_tenant (tenant_id),
    KEY idx_run_dataset (dataset_id)
) ENGINE = InnoDB COMMENT '评测运行记录';

CREATE TABLE t_feedback (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    message_id BIGINT NOT NULL,
    session_id BIGINT,
    user_id BIGINT,
    username VARCHAR(64),
    type VARCHAR(8) NOT NULL COMMENT 'UP/DOWN',
    reason VARCHAR(200),
    comment VARCHAR(500),
    corrected_answer TEXT,
    question TEXT,
    answer TEXT,
    status VARCHAR(16) NOT NULL DEFAULT 'NEW' COMMENT 'NEW/PROMOTED/IGNORED',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_feedback_msg_user (message_id, user_id),
    KEY idx_feedback_tenant (tenant_id)
) ENGINE = InnoDB COMMENT '回答反馈（赞/踩 + 纠错）';

CREATE TABLE t_pending_qa (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    kb_id BIGINT,
    question VARCHAR(500) NOT NULL,
    answer TEXT NOT NULL,
    source_feedback_id BIGINT,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/CONVERTED/REJECTED',
    converted_doc_id BIGINT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_pendingqa_tenant (tenant_id)
) ENGINE = InnoDB COMMENT '待补充问答（反馈沉淀）';

-- ===========================================================
-- 种子数据
-- ===========================================================
-- 密码明文均为 123456（BCrypt）
INSERT INTO t_tenant (id, name, code) VALUES (1, '星辰科技', 'XC'), (2, '云帆教育', 'YF');

INSERT INTO t_user (id, tenant_id, username, password, nickname, role) VALUES
(1, 1, 'admin', '$2a$10$9RsdNSuxgbHG4RUZWuNnaO148HvVUWQkEfCJWgiNaiyLDFUnSmaqC', '管理员', 'ADMIN'),
(2, 1, 'agent1', '$2a$10$9RsdNSuxgbHG4RUZWuNnaO148HvVUWQkEfCJWgiNaiyLDFUnSmaqC', '客服小艾', 'AGENT'),
(3, 1, 'user1', '$2a$10$9RsdNSuxgbHG4RUZWuNnaO148HvVUWQkEfCJWgiNaiyLDFUnSmaqC', '张三', 'USER'),
(4, 1, 'agent2', '$2a$10$9RsdNSuxgbHG4RUZWuNnaO148HvVUWQkEfCJWgiNaiyLDFUnSmaqC', '客服小北', 'AGENT'),
(5, 2, 'admin2', '$2a$10$9RsdNSuxgbHG4RUZWuNnaO148HvVUWQkEfCJWgiNaiyLDFUnSmaqC', '云帆管理员', 'ADMIN'),
(6, 2, 'user2', '$2a$10$9RsdNSuxgbHG4RUZWuNnaO148HvVUWQkEfCJWgiNaiyLDFUnSmaqC', '李四', 'USER');

INSERT INTO t_knowledge_base (id, tenant_id, name, description, embedding_model, chunk_strategy, chunk_size, chunk_overlap, created_by) VALUES
(1, 1, '产品与课程知识库', '星辰科技产品手册、售后服务、课程信息、订单物流、会员积分等制度文档', 'text-embedding-v3', 'recursive', 500, 80, 1),
(2, 2, '云帆学员服务知识库', '云帆教育学员服务制度（用于演示多租户隔离）', 'text-embedding-v3', 'recursive', 500, 80, 5);

INSERT INTO t_ai_tool (tool_key, display_name, description, service_name, params_hint, enabled, whitelisted) VALUES
('query_order', '查订单', '根据订单号查询订单状态、商品、金额与物流信息', 'ka-biz', 'orderNo', 1, 1),
('query_course_stock', '查库存/课程', '按关键词查询课程价格、讲师与剩余名额（库存）', 'ka-biz', 'keyword', 1, 1),
('create_ticket', '建工单', '用户明确要求人工服务或问题无法解决时创建人工客服工单', 'ka-ticket', 'subject, description, priority', 1, 1),
('search_knowledge', '查知识库', '在知识库中做混合检索，返回最相关的原文片段', 'ka-knowledge', 'query', 1, 1);

INSERT INTO t_biz_order (order_no, tenant_id, user_id, product_name, amount, status, logistics, created_at) VALUES
('ORD20260001', 1, 3, 'KnowBox Pro 智能网关', 399.00, '已发货', '顺丰速运 SF1234567890，预计明日送达', '2026-12-20 10:15:00'),
('ORD20260002', 1, 3, 'Java全栈就业班', 4999.00, '已完成', '虚拟课程，学习账号已开通', '2026-12-01 09:30:00'),
('ORD20260003', 1, 3, '降噪蓝牙耳机', 299.00, '待发货', '仓库备货中，支付后48小时内发货', '2026-12-25 20:05:00'),
('ORD20260004', 1, 4, 'Python数据分析实战', 1999.00, '已支付', '虚拟课程，待班主任开通账号', '2026-12-24 14:20:00'),
('ORD20260005', 1, 3, 'KnowBox Pro 智能网关', 399.00, '退款中', '退货已签收，退款审核中，预计1-3个工作日到账', '2026-12-10 11:00:00'),
('ORD20260006', 2, 6, '云帆AI入门课', 199.00, '已签收', '虚拟课程，已开通', '2026-12-18 16:40:00');

INSERT INTO t_biz_course (tenant_id, name, category, teacher, price, stock, status, description) VALUES
(1, 'Java全栈就业班', '编程开发', '张老师', 4999.00, 12, 'ON_SALE', '周期16周，从Java基础到Spring Cloud微服务，含项目实战'),
(1, 'Python数据分析实战', '数据分析', '李老师', 1999.00, 5, 'ON_SALE', '周期8周，pandas、数据可视化与实战案例，需Python基础语法'),
(1, 'AI Agent 开发实战', '人工智能', '王老师', 2999.00, 0, 'SOLD_OUT', '周期10周，FastAPI+LangGraph+Milvus多Agent企业级项目，当前名额已满可登记候补'),
(1, 'Vue3 前端工程化实战', '前端开发', '陈老师', 1299.00, 30, 'ON_SALE', '周期6周，Vue3+Vite+Pinia+Element Plus'),
(1, '软件测试基础班', '测试', '赵老师', 999.00, 8, 'ON_SALE', '周期4周，功能测试+接口自动化+性能测试入门'),
(2, '云帆AI入门课', '人工智能', '李老师', 199.00, 100, 'ON_SALE', '云帆教育AI通识入门课程');

-- 评测数据集（KB1，30 条 QA）
INSERT INTO t_eval_dataset (id, tenant_id, kb_id, name, description) VALUES
(1, 1, 1, '产品与课程知识库 QA 评测集', '30 条问答，覆盖售后服务、产品手册、课程选课、订单物流、会员积分、报销IT、公司简介');

INSERT INTO t_eval_qa (dataset_id, tenant_id, question, expected_answer, expected_doc_names, expected_keywords) VALUES
(1, 1, '无理由退货的期限是多久？', '自签收次日起7个自然日内可无理由退货', '["售后服务政策.md"]', '["7","自然日","无理由"]'),
(1, 1, '智能硬件整机保修多久？', 'KnowBox 系列整机保修1年', '["售后服务政策.md"]', '["1 年","整机"]'),
(1, 1, '退款审核通过后多久到账？', '银行卡1-3个工作日，微信支付宝1-7个工作日', '["售后服务政策.md"]', '["1-3","工作日"]'),
(1, 1, '无理由退货的运费由谁承担？', '由买家承担，运费险最高赔付12元', '["售后服务政策.md"]', '["买家","运费险"]'),
(1, 1, '哪些商品不支持无理由退货？', '已激活的虚拟课程、已拆封的软件授权、定制类商品', '["售后服务政策.md"]', '["课程","软件","定制"]'),
(1, 1, '售后服务热线是多少？', '400-800-2026', '["售后服务政策.md"]', '["400-800-2026"]'),
(1, 1, 'KnowBox Pro 配网时长按 Reset 键几秒？', '长按 Reset 键 5 秒', '["产品使用手册.md"]', '["5 秒"]'),
(1, 1, 'KnowBox Pro 支持 5GHz WiFi 吗？', '不支持，仅支持 2.4GHz WiFi', '["产品使用手册.md"]', '["2.4GHz","不支持"]'),
(1, 1, 'KnowBox Pro 指示灯蓝色常亮代表什么？', '设备已联网，工作正常', '["产品使用手册.md"]', '["已联网"]'),
(1, 1, '如何恢复 KnowBox Pro 的出厂设置？', '长按 Reset 键 10 秒至红灯常亮后松开', '["产品使用手册.md"]', '["10 秒","Reset"]'),
(1, 1, '固件升级期间需要注意什么？', '升级约3-5分钟，期间不可断电', '["产品使用手册.md"]', '["断电"]'),
(1, 1, 'KnowBox Pro 的语音唤醒词是什么？', '你好 KnowAct', '["产品使用手册.md"]', '["你好 KnowAct"]'),
(1, 1, 'Java全栈就业班的学费和周期是多少？', '4999元，周期16周', '["课程介绍与选课指南.md"]', '["4999","16 周"]'),
(1, 1, 'AI Agent 开发实战课由哪位老师授课，还有名额吗？', '王老师授课，当前剩余名额为0已售罄，可登记候补', '["课程介绍与选课指南.md"]', '["王老师","售罄","候补"]'),
(1, 1, 'Python数据分析实战需要什么基础？', '需要具备 Python 基础语法知识', '["课程介绍与选课指南.md"]', '["Python 基础"]'),
(1, 1, '开课后几天内可以申请全额退课？', '开课后 7 天内可全额退款', '["课程介绍与选课指南.md"]', '["7 天","全额"]'),
(1, 1, '课程有效期多久，可以免费重读吗？', '有效期1年，有效期内可免费重读一次', '["课程介绍与选课指南.md"]', '["1 年","重读"]'),
(1, 1, '实物商品支付成功后多久发货？', '48小时内发货，节假日顺延', '["订单与物流说明.md"]', '["48 小时"]'),
(1, 1, '订单号是以什么开头的？', '订单号以 ORD 开头', '["订单与物流说明.md"]', '["ORD"]'),
(1, 1, '发货前可以修改收货地址吗，能改几次？', '发货前可修改，每笔订单仅可修改一次', '["订单与物流说明.md"]', '["发货前","一次"]'),
(1, 1, '订单完成后多久内可以申请电子发票？', '订单完成后 30 天内可申请', '["订单与物流说明.md"]', '["30 天"]'),
(1, 1, '金卡会员需要累计消费多少？', '累计消费满 5000 元', '["会员与积分规则.md"]', '["5000"]'),
(1, 1, '积分如何抵扣，最多抵扣多少？', '100积分抵1元，单笔最多抵扣订单金额的20%', '["会员与积分规则.md"]', '["100 积分","20%"]'),
(1, 1, '积分有效期是多久？', '自获得之日起 24 个月，过期自动清零', '["会员与积分规则.md"]', '["24 个月"]'),
(1, 1, '黑金会员有哪些权益？', '88折、专属客服、全场免运费', '["会员与积分规则.md"]', '["88 折","专属客服","免运费"]'),
(1, 1, '差旅住宿报销标准是多少？', '一线城市500元/晚，其他城市350元/晚', '["员工报销与IT指南.docx"]', '["500","350"]'),
(1, 1, '报销单每周几统一打款？', '每周五统一打款', '["员工报销与IT指南.docx"]', '["周五"]'),
(1, 1, '电子发票的抬头和税号是什么？', '抬头星辰科技有限公司，税号91310000MA1K2026XX', '["员工报销与IT指南.docx"]', '["星辰科技有限公司","税号"]'),
(1, 1, 'IT 紧急问题拨打哪个分机？', '拨打分机 8000', '["员工报销与IT指南.docx"]', '["8000"]'),
(1, 1, '公司客服热线和办公地址是什么？', '客服热线400-800-2026，地址上海市浦东新区张江路88号星辰大厦12层', '["公司简介与联系方式.pdf","售后服务政策.md"]', '["400-800-2026","张江路"]');
