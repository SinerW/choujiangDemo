-- prize_factor 增量 DDL
-- 注意：本表基准建表 DDL 未纳入版本库（其余表见同目录 t_*.sql），
--       基准列以 resources/mapper/PrizeFactorMapper.xml 的 resultMap 为准：
--       Id / FactorCode / PrizeCode / FactorName / FactorType / Enable / FoctorContent（列名拼写笔误，勿改）。
--       建表须显式 utf8mb4：库默认 latin1 时中文插入会报 1366。

-- 2026-12-21 新增因子业务字段（抽奖人数构建 buildPrizeNumber 用）：
--   FactorBusiness   因子业务："START"=入职时间；"All"=总票数；"PEOPLE"=个人得票数
--   FormActivityCode 因子来源活动编码（列名按原始需求 Form 拼写，勿改）
ALTER TABLE `prize_factor` ADD COLUMN `FactorBusiness` varchar(255) CHARACTER SET utf8mb4 DEFAULT NULL COMMENT '因子业务 "START":入职时间；"All"：总票数；"PEOPLE"：个人得票数' AFTER `Enable`;
ALTER TABLE `prize_factor` ADD COLUMN `FormActivityCode` varchar(100) CHARACTER SET utf8mb4 DEFAULT NULL COMMENT '因子来源活动编码' AFTER `FactorBusiness`;
