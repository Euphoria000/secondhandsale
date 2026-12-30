-- 本地示例数据；不得用于正式部署。仅在空库里执行一次。
INSERT INTO sys_user(student_no,nickname,password,role) VALUES
('admin','运营中心','$2a$10$FO8fCCREeY92EE21GKKSyOuI0J/nj449hNfgHOQv8z7bbkNv1aS4e',1),
('20220001','林小满','$2a$10$bDrKXaIWuWeIyyBnFQHqyODCZ0W2H7j6L7xuoacCiwq0.CaFt45c6',0),
('20220002','阿岚','$2a$10$J2VJkehD.7ABZQaBEidd7OaqwJorDHvPZPyqEdw8kuqdLsR6kknSO',0),
('20220003','远川','$2a$10$JxFvuXIy0/ALPqHbWUM2vO2B2RnVFWBisKic2Y5lG/1AsyUEQ.koa',0),
('20220004','好晴天','$2a$10$W9QH1XFHh7Czv4cBPmJB1ORkEGNj7/W9ReibSne005iy1AeMRLSmC',0),
('20220005','橘子汽水','$2a$10$Kx51OX7Qo4FLZ8Q/HmdNkuP9cl/LdDi29r26Lj9jIExpJpaOplmZe',0),
('20220006','行舟','$2a$10$GxaCpsFNctR3ZEsnM3Yqxu7hZwxP6TE3Wbn9WobKt8SQUapKwqYZW',0),
('20220007','陈老师','$2a$10$SR5pzUUJaVoDsuZxApJFg.APFLKxDEmn4aPAUtXjGvBVNaGMriL2W',0);
INSERT INTO goods_category(name,sort) VALUES ('手机通讯',1),('摄影器材',2),('音频设备',3),('电脑平板',4),('智能穿戴',5),('外设与游戏',6);
INSERT INTO goods_info(user_id,category_id,title,description,images,original_price,price,status,view_count,create_time) VALUES
(2,1,'星海 S12 · 256GB 雾松绿','自用一年，边框有轻微使用痕迹。电池健康度 91%，含原装充电线与保护壳。','["/catalog/phone-1.svg"]',3699,2000,0,382,NOW()-INTERVAL 4 HOUR),
(4,2,'银黑微单相机 · 16–50mm 套机','平时拍街景用，快门约八千次，含镜头盖、相机带和两块电池。','["/catalog/camera-1.svg"]',5499,3290,0,365,NOW()-INTERVAL 9 HOUR),
(5,3,'云雾灰头戴式降噪耳机','耳罩去年换新，收纳盒略有磨痕，通勤时降噪和蓝牙连接都很稳定。','["/catalog/headset-1.svg"]',1599,780,0,348,NOW()-INTERVAL 14 HOUR),
(6,4,'14 英寸轻薄本 · 16GB+512GB','办公备用机，接口和键盘正常，右下角有一处小磕碰，附原装电源。','["/catalog/computer-1.svg"]',6899,3599,0,331,NOW()-INTERVAL 19 HOUR),
(7,5,'户外运动腕表 · 45mm','夜跑时使用，表带有少许磨损，附两条替换表带及充电座。','["/catalog/watch-1.svg"]',1899,899,0,314,NOW()-INTERVAL 24 HOUR),
(8,6,'浅沙色机械键盘 · 茶轴','使用了三个月，已经清理键帽，附数据线和拔键器。','["/catalog/keyboard-1.svg"]',599,269,0,297,NOW()-INTERVAL 29 HOUR),
(2,4,'墨水屏阅读器 · 32GB','屏幕无明显划痕，带磁吸保护套。适合通勤阅读。','["/catalog/reader-1.svg"]',1099,540,0,280,NOW()-INTERVAL 34 HOUR),
(4,3,'双单元桌面蓝牙音箱','桌面听音乐使用，低音清晰，旋钮顺滑，附电源线。','["/catalog/speaker-1.svg"]',1299,620,0,263,NOW()-INTERVAL 39 HOUR),
(5,4,'11 英寸平板 · 含手写笔','一直贴膜使用，背面有轻微痕迹，手写笔可正常吸附充电。','["/catalog/tablet-1.svg"]',3599,1960,0,246,NOW()-INTERVAL 44 HOUR),
(6,6,'便携掌机 · 512GB','搬家整理，附赠收纳包，摇杆无漂移，已恢复出厂设置。','["/catalog/console-1.svg"]',2899,1499,0,229,NOW()-INTERVAL 49 HOUR),
(7,1,'曜石手机 · 128GB 双卡版','自用备用机，玻璃背板完整，带充电器，包装盒还在。','["/catalog/phone-2.svg"]',2999,1380,0,212,NOW()-INTERVAL 54 HOUR),
(8,2,'旅行相机 · 定焦 35mm','体积小适合随身携带，镜头干净，配皮套和腕带。','["/catalog/camera-2.svg"]',4599,2790,0,195,NOW()-INTERVAL 59 HOUR),
(2,3,'深海蓝无线耳机 · 轻量款','在家看电影使用，带可拆卸音频线，已清洁。','["/catalog/headset-2.svg"]',999,469,0,178,NOW()-INTERVAL 64 HOUR),
(4,4,'13 英寸商务本 · 1TB 固态','键盘无油光，屏幕边缘轻微划痕，不影响使用。','["/catalog/computer-2.svg"]',7999,3980,0,161,NOW()-INTERVAL 69 HOUR),
(5,5,'智能腕表 · 蜜橙表带','续航约三天，附磁吸充电线和黑色替换表带。','["/catalog/watch-2.svg"]',1399,660,0,144,NOW()-INTERVAL 74 HOUR),
(6,6,'无线双模键盘 · 静音轴','手感轻，适合办公室，接收器与替换键帽齐全。','["/catalog/keyboard-2.svg"]',499,218,0,127,NOW()-INTERVAL 79 HOUR),
(7,4,'7 英寸电子书阅读器','物理翻页键，带暖光阅读灯，外壳无磕碰。','["/catalog/reader-2.svg"]',1299,648,0,110,NOW()-INTERVAL 84 HOUR),
(8,3,'便携蓝牙音箱 · 复古款','适合露营，附带充电线，外壳有一点磨损。','["/catalog/speaker-2.svg"]',699,320,0,93,NOW()-INTERVAL 89 HOUR),
(2,4,'绘图平板 · 256GB','画画用的，笔尖刚换新。附支架和磨砂膜。','["/catalog/tablet-2.svg"]',4599,2399,0,76,NOW()-INTERVAL 94 HOUR),
(4,6,'掌上游戏机 · 轻享版','带保护壳，贴膜完整，所有按键均可正常使用。','["/catalog/console-2.svg"]',1699,860,0,59,NOW()-INTERVAL 99 HOUR);
