-- activity 建表脚本
-- 列名与 resources/mapper/ActivityMapper.xml 的 resultMap 一一对应（PascalCase），勿随意改名。
-- 建库/建表均显式 utf8mb4：库默认 latin1 时中文插入会报 1366。
-- 注意：utf8mb4_0900_ai_ci 为 MySQL 8.0 专属排序规则，5.7 及以下不支持；
--       若需在远程库执行，请将排序规则改为 utf8mb4_general_ci。
-- 与原始 DDL 的差异：
--   1. AcitivityName -> ActivityName（修正拼写）
--   2. Enable bit NULL -> bit(1) NOT NULL DEFAULT b'1'（与 prize 表约定一致，避免 bit 存 NULL 三态）
--   3. 新增 ActivityType 列（0：普通活动；1：问卷活动；2：抽奖活动，可空）
--   4. 新增 Auto 列（bit(1) NOT NULL DEFAULT b'0'：1 自动 / 0 手动，默认手动）
-- 本地表已建过的环境，直接执行下方 ALTER 语句补列：
-- ALTER TABLE `activity` ADD COLUMN `ActivityType` int(11) DEFAULT NULL COMMENT '活动类型：0普通活动 1问卷活动 2抽奖活动' AFTER `Enable`;
-- ALTER TABLE `activity` ADD COLUMN `Auto` bit(1) NOT NULL DEFAULT b'0' COMMENT '开奖方式：1自动 0手动' AFTER `ActivityType`;

CREATE TABLE IF NOT EXISTS `activity` (
  `Id` bigint(20) NOT NULL AUTO_INCREMENT,
  `ActivityCode` varchar(32) NOT NULL COMMENT '活动编码（新建未传时后端自动生成，前缀 ACT）',
  `ActivityName` varchar(64) NOT NULL COMMENT '活动名称',
  `BeginTime` datetime DEFAULT NULL COMMENT '活动开始时间',
  `EndTime` datetime DEFAULT NULL COMMENT '活动结束时间',
  `Enable` bit(1) NOT NULL DEFAULT b'1' COMMENT '是否启用：1启用 0禁用',
  `ActivityType` int(11) DEFAULT NULL COMMENT '活动类型：0普通活动 1问卷活动 2抽奖活动',
  `Auto` bit(1) NOT NULL DEFAULT b'0' COMMENT '开奖方式：1自动 0手动',
  PRIMARY KEY (`Id`) USING BTREE,
  KEY `idx_1` (`ActivityCode`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='活动表';
