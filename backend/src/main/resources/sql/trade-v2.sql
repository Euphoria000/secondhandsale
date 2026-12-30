-- 验享购 V2 · 仅在新的 MySQL 8 空库中运行一次，先导入基础 schema.sql。
-- 此脚本不迁移旧单，不依赖 inspection_report，保留原有金额字段、事件、流水和售后表。
ALTER TABLE goods_order
    MODIFY COLUMN trade_type TINYINT NOT NULL DEFAULT 0 COMMENT '0 普通购买',
    MODIFY COLUMN status TINYINT NOT NULL COMMENT '5 进行中，2 完成，3 已取消或退款',
    MODIFY COLUMN trade_stage VARCHAR(32) NOT NULL DEFAULT 'WAIT_PAYMENT'
        COMMENT 'WAIT_PAYMENT, WAIT_SHIP, SHIPPED, SIGNED, RETENTION, COMPLETED, CANCELLED, REFUNDED',
    MODIFY COLUMN settlement_deadline DATETIME NULL COMMENT '保留期内下一笔待结算时间，终态为空',
    ADD COLUMN pay_deadline DATETIME NOT NULL COMMENT '下单后 30 分钟，达到时刻即失效',
    ADD COLUMN tracking_no VARCHAR(64) NULL COMMENT '卖家发货的物流单号',
    ADD COLUMN accepted_at DATETIME NULL COMMENT '买家验收时刻，结算计划的统一起点',
    ADD KEY idx_order_payment_due (trade_stage, status, pay_deadline, order_id);

CREATE TABLE order_snapshot (
    order_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    price DECIMAL(10,2) NOT NULL,
    description TEXT NULL,
    images JSON NULL COMMENT '商品图片路径数组，API 保持与商品一致的 JSON 字符串',
    inspection JSON NOT NULL COMMENT '下单时公开质检摘要，不含私有审核信息',
    PRIMARY KEY (order_id),
    CONSTRAINT fk_snapshot_order FOREIGN KEY (order_id) REFERENCES goods_order(order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='只写一次的订单商品快照';

CREATE TABLE payment_record (
    order_id BIGINT NOT NULL,
    payment_no VARCHAR(40) NOT NULL,
    amount DECIMAL(10,2) NOT NULL,
    paid_at DATETIME NOT NULL,
    PRIMARY KEY (order_id),
    UNIQUE KEY uk_payment_no (payment_no),
    CONSTRAINT ck_payment_positive CHECK (amount > 0),
    CONSTRAINT fk_payment_order FOREIGN KEY (order_id) REFERENCES goods_order(order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='模拟支付成功凭据，退款不覆盖原始付款';

CREATE TABLE settlement_plan (
    order_id BIGINT NOT NULL,
    stage_no TINYINT NOT NULL COMMENT '期号，从 1 开始',
    ratio TINYINT NOT NULL COMMENT '整数百分比',
    amount DECIMAL(10,2) NOT NULL COMMENT '计划金额，末期吸收分币尾差',
    delay_hours INT NOT NULL COMMENT '相对验收时间的小时数',
    due_at DATETIME NULL,
    status VARCHAR(16) NOT NULL COMMENT 'WAITING, PENDING, EXECUTED, CANCELLED',
    executed_at DATETIME NULL,
    PRIMARY KEY (order_id, stage_no),
    KEY idx_plan_due (status, due_at, order_id),
    CONSTRAINT ck_plan_range CHECK (stage_no > 0 AND ratio BETWEEN 1 AND 100 AND amount >= 0 AND delay_hours >= 0),
    CONSTRAINT ck_plan_status CHECK (status IN ('WAITING','PENDING','EXECUTED','CANCELLED')),
    CONSTRAINT fk_plan_order FOREIGN KEY (order_id) REFERENCES goods_order(order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='付款时固定的分阶段结算计划';
