-- MySQL 8.0.16+ · V2 -> QMS 凭证管理。停止写入后执行一次。新库先执行 inspection-v2.sql。
-- 不改报告原件、历史审核结果、交易快照或资金。存量版本按原提交顺序编号。
ALTER TABLE goods_inspection
    ADD COLUMN version_no INT NULL,
    ADD COLUMN previous_report_id BIGINT NULL,
    ADD COLUMN published TINYINT NOT NULL DEFAULT 0 COMMENT '当前公示，含已过期的历史参考',
    ADD COLUMN channel VARCHAR(24) NOT NULL DEFAULT 'LEGACY',
    ADD COLUMN change_type VARCHAR(16) NOT NULL DEFAULT 'LEGACY',
    ADD COLUMN item_title VARCHAR(255) NULL COMMENT '登记时商品标题，历史未知不回填',
    ADD COLUMN review_basis VARCHAR(300) NULL COMMENT '审核依据，管理端可见';

UPDATE goods_inspection i JOIN (
    SELECT report_id, ROW_NUMBER() OVER (PARTITION BY goods_id ORDER BY report_id) AS seq,
           LAG(report_id) OVER (PARTITION BY goods_id ORDER BY report_id) AS prev_id,
           MAX(report_id) OVER (PARTITION BY goods_id) AS latest_id
    FROM goods_inspection
) v ON i.report_id=v.report_id
SET i.version_no=v.seq, i.previous_report_id=v.prev_id,
    i.published=(i.report_id=v.latest_id AND i.status='APPROVED');

ALTER TABLE goods_inspection
    MODIFY version_no INT NOT NULL,
    ADD COLUMN public_goods BIGINT GENERATED ALWAYS AS (IF(published=1,goods_id,NULL)) STORED,
    ADD COLUMN pending_goods BIGINT GENERATED ALWAYS AS (IF(status='PENDING',goods_id,NULL)) STORED,
    ADD UNIQUE KEY uk_qms_version(goods_id,version_no),
    ADD UNIQUE KEY uk_qms_public(public_goods),
    ADD UNIQUE KEY uk_qms_pending(pending_goods),
    ADD CONSTRAINT fk_qms_previous FOREIGN KEY(previous_report_id) REFERENCES goods_inspection(report_id),
    ADD CONSTRAINT ck_qms_public CHECK (published=0 OR (published=1 AND status='APPROVED')),
    ADD CONSTRAINT ck_qms_version CHECK (version_no>0);

CREATE TABLE inspection_event (
    event_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    report_id BIGINT NOT NULL,
    event_type VARCHAR(32) NOT NULL,
    actor_id BIGINT NOT NULL,
    actor_role VARCHAR(16) NOT NULL,
    detail VARCHAR(600) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_qms_trace(report_id,event_id),
    CONSTRAINT fk_qms_event_report FOREIGN KEY(report_id) REFERENCES goods_inspection(report_id),
    CONSTRAINT fk_qms_event_actor FOREIGN KEY(actor_id) REFERENCES sys_user(user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='凭证事件，只追加；升级前不推测往事';
