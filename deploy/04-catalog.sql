-- 新库只预置分类，不导入演示用户、管理员或交易记录。
INSERT INTO goods_category(name, sort) VALUES
    ('手机通讯', 1), ('摄影器材', 2), ('音频设备', 3),
    ('电脑平板', 4), ('智能穿戴', 5), ('外设与游戏', 6);

-- MySQL 官方镜像会授予 MYSQL_USER 整库权限；应用只需要读写数据。
REVOKE ALL PRIVILEGES ON `yanxiang`.* FROM 'yanxiang'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON `yanxiang`.* TO 'yanxiang'@'%';
