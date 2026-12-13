-- un_activity_people 建表脚本
-- 列名与 resources/mapper/UnActivityPeopleMapper.xml 的 resultMap 一一对应（PascalCase），勿随意改名。
-- 建库/建表均显式 utf8mb4：库默认 latin1 时中文插入会报 1366。
-- 注意：utf8mb4_0900_ai_ci 为 MySQL 8.0 专属排序规则，5.7 及以下不支持；
--       若需在远程库执行，请将排序规则改为 utf8mb4_general_ci。
-- 与原始 DDL 的差异：
--   1. Enable bit(1) NULL -> NOT NULL DEFAULT b'1'（与 activity/prize 表约定一致，避免 bit 存 NULL 三态）
--   2. Sign bit NULL -> bit(1) NOT NULL DEFAULT b'0'（新关联默认未签到；NULL 三态会让签到统计漏人）
--   3. CreateTime TIMESTAMP -> datetime（与项目其他表时间列类型统一；TIMESTAMP 时区敏感且有 2038 上限）
-- 建议（未加，待业务确认）：若"一人一活动一条记录"，可加唯一索引
--   UNIQUE KEY `uk_act_people` (`ActivityCode`, `PeopleCode`) 兜底并发重复插入。

CREATE TABLE IF NOT EXISTS `un_activity_people` (
  `Id` bigint(20) NOT NULL AUTO_INCREMENT,
  `UnCode` varchar(100) DEFAULT NULL COMMENT '关联编码（外部传入，走 idx_1 索引）',
  `ActivityCode` varchar(32) NOT NULL COMMENT '活动编码（关联 activity.ActivityCode）',
  `PeopleCode` varchar(32) NOT NULL COMMENT '员工编码（关联 people.PeopleCode）',
  `Enable` bit(1) NOT NULL DEFAULT b'1' COMMENT '是否启用：1启用 0禁用',
  `Sign` bit(1) NOT NULL DEFAULT b'0' COMMENT '签到：1已签到 0未签到',
  `CreateTime` datetime DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`Id`) USING BTREE,
  KEY `idx_1` (`UnCode`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='活动人员关联表';
