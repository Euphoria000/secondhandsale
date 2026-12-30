-- 验享购 · MySQL 8 新库结构。先选择空数据库；存量旧库请按迁移说明复制数据。
-- sys_user (用户表)
CREATE TABLE `sys_user` (
  `user_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  `student_no` VARCHAR(50) NOT NULL COMMENT '登录账号',
  `nickname` VARCHAR(100) NOT NULL COMMENT '昵称',
  `password` VARCHAR(255) NOT NULL COMMENT '密码',
  `phone` VARCHAR(20) DEFAULT NULL COMMENT '手机号',
  `avatar` VARCHAR(500) DEFAULT NULL COMMENT '头像',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态(0-禁用, 1-正常)',
  `role` TINYINT NOT NULL DEFAULT 0 COMMENT '角色(0-普通用户, 1-管理员)',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '注册时间',
  PRIMARY KEY (`user_id`),
  UNIQUE KEY `uk_student_no` (`student_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- goods_category (商品分类表)
CREATE TABLE `goods_category` (
  `category_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '分类ID',
  `name` VARCHAR(100) NOT NULL COMMENT '分类名称',
  `parent_id` BIGINT NOT NULL DEFAULT 0 COMMENT '父级ID(0为顶级分类)',
  `sort` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态(0-禁用, 1-正常)',
  PRIMARY KEY (`category_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品分类表';

-- goods_info (商品信息表)
CREATE TABLE `goods_info` (
  `goods_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '商品ID',
  `user_id` BIGINT NOT NULL COMMENT '发布者ID',
  `category_id` BIGINT NOT NULL COMMENT '分类ID',
  `title` VARCHAR(255) NOT NULL COMMENT '标题',
  `description` TEXT NOT NULL COMMENT '详情描述',
  `images` JSON DEFAULT NULL COMMENT '图片列表(JSON数组)',
  `original_price` DECIMAL(10,2) DEFAULT NULL COMMENT '原价',
  `price` DECIMAL(10,2) NOT NULL COMMENT '售价',
  `status` TINYINT NOT NULL DEFAULT 0 COMMENT '0在售 1已售 2下架 4交易锁定',
  `view_count` INT NOT NULL DEFAULT 0 COMMENT '浏览量',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发布时间',
  PRIMARY KEY (`goods_id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_category_id` (`category_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品信息表';

-- goods_order (交易订单表)
CREATE TABLE `goods_order` (
  `order_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '订单ID',
  `order_no` VARCHAR(50) NOT NULL COMMENT '订单编号',
  `buyer_id` BIGINT NOT NULL COMMENT '买家ID',
  `seller_id` BIGINT NOT NULL COMMENT '卖家ID',
  `goods_id` BIGINT NOT NULL COMMENT '商品ID',
  `amount` DECIMAL(10,2) NOT NULL COMMENT '交易金额',
  `trade_type` TINYINT NOT NULL DEFAULT 0 COMMENT '仅普通购买 0',
  `status` TINYINT NOT NULL COMMENT '2完成 3取消或退款 5交易中',
  `trade_stage` VARCHAR(32) NOT NULL DEFAULT 'WAIT_PAYMENT' COMMENT '交易阶段，见 trade-v2.sql',
  `held_amount` DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  `settled_amount` DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  `refunded_amount` DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  `settlement_deadline` DATETIME NULL,
  `version_no` INT NOT NULL DEFAULT 0,
  KEY `idx_settlement_due` (`trade_stage`, `status`, `settlement_deadline`),
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`order_id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  KEY `idx_buyer_id` (`buyer_id`),
  KEY `idx_seller_id` (`seller_id`),
  KEY `idx_goods_id` (`goods_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='交易订单表';

-- goods_comment (留言表)
CREATE TABLE `goods_comment` (
  `comment_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '留言ID',
  `goods_id` BIGINT NOT NULL COMMENT '商品ID',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `content` VARCHAR(1000) NOT NULL COMMENT '留言内容',
  `parent_id` BIGINT DEFAULT NULL COMMENT '父级留言ID(用于回复)',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '留言时间',
  PRIMARY KEY (`comment_id`),
  KEY `idx_goods_id` (`goods_id`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='留言表';

-- user_favorite (收藏表)
CREATE TABLE `user_favorite` (
  `favorite_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '收藏ID',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `goods_id` BIGINT NOT NULL COMMENT '商品ID',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
  PRIMARY KEY (`favorite_id`),
  UNIQUE KEY `uk_user_goods` (`user_id`, `goods_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='收藏表';

CREATE TABLE settlement_record (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    record_no VARCHAR(40) NOT NULL,
    record_type VARCHAR(24) NOT NULL COMMENT 'HOLD, RELEASE, REFUND, COMPENSATION',
    amount DECIMAL(10,2) NOT NULL,
    receiver_type VARCHAR(16) NOT NULL COMMENT 'PLATFORM, SELLER, BUYER',
    receiver_id BIGINT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'SUCCESS' COMMENT 'PENDING, SUCCESS, FAILED',
    remark VARCHAR(255) NULL,
    created_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_settlement_record_no (record_no),
    KEY idx_settlement_order_time (order_id, created_time),
    CONSTRAINT fk_settlement_order FOREIGN KEY (order_id) REFERENCES goods_order(order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Append-only simulated settlement ledger';

CREATE TABLE order_event (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    actor_id BIGINT NULL,
    actor_role VARCHAR(24) NOT NULL COMMENT 'BUYER, SELLER, ADMIN, SYSTEM',
    event_type VARCHAR(40) NOT NULL,
    from_stage VARCHAR(32) NULL,
    to_stage VARCHAR(32) NOT NULL,
    detail VARCHAR(500) NULL,
    created_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_order_event_order_time (order_id, created_time),
    CONSTRAINT fk_order_event_order FOREIGN KEY (order_id) REFERENCES goods_order(order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Auditable order stage transition history';

CREATE TABLE after_sale_case (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    applicant_id BIGINT NOT NULL,
    case_type VARCHAR(24) NOT NULL COMMENT 'RETURN_REFUND, COMPENSATION',
    reason VARCHAR(500) NOT NULL,
    requested_amount DECIMAL(10,2) NULL,
    decision VARCHAR(24) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING, APPROVED, REJECTED',
    decision_amount DECIMAL(10,2) NULL,
    reviewer_id BIGINT NULL,
    review_remark VARCHAR(500) NULL,
    created_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_time DATETIME NULL,
    PRIMARY KEY (id),
    KEY idx_after_sale_order (order_id),
    CONSTRAINT fk_after_sale_order FOREIGN KEY (order_id) REFERENCES goods_order(order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='After-sale and dispute decisions';
