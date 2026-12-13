-- un_activity_problem 建表脚本
-- 列名与 resources/mapper/UnActivityProblemMapper.xml 的 resultMap 一一对应（PascalCase），勿随意改名。
-- 建库/建表均显式 utf8mb4：库默认 latin1 时中文插入会报 1366。
-- 注意：utf8mb4_0900_ai_ci 为 MySQL 8.0 专属排序规则，5.7 及以下不支持；
--       若需在远程库执行，请将排序规则改为 utf8mb4_general_ci。
-- 与原始 DDL 的差异：
--   1. isRadio -> IsRadio（列名统一 PascalCase；原小驼峰与其余列风格不一致）
--   2. isRadio bit NULL -> bit(1) NOT NULL DEFAULT b'1'（默认单选，避免 bit 存 NULL 三态；多选题显式传 0）
--   3. ActivityCode varchar(255) -> varchar(32)（与 activity.ActivityCode 关联字段长度对齐）
--   4. ProblemCode varchar(255) -> varchar(64)（CodeGenerator 生成的编码最长 20 位，64 够用且风格统一）
--   5. ProblemNum varchar(5000) 沿用原样：列名叫"答案数量"实为长文本，按"答案/选项配置内容"接入，语义待业务确认
--   6. 新增 ProblemSignCode 列（问题标识码，统计用；未传时后端自动生成，前缀 UNS，同码允许多条）
-- 本地表已建过的环境，直接执行下方 ALTER 语句补列：
-- ALTER TABLE `un_activity_problem` ADD COLUMN `ProblemSignCode` varchar(64) DEFAULT NULL COMMENT '问题标识码（统计用，未传时后端自动生成，前缀 UNS）' AFTER `ProblemCode`;

CREATE TABLE IF NOT EXISTS `un_activity_problem` (
  `Id` bigint(20) NOT NULL AUTO_INCREMENT,
  `ProblemCode` varchar(64) NOT NULL COMMENT '问题编码（新建未传时后端自动生成，前缀 UNPR）',
  `ProblemSignCode` varchar(64) DEFAULT NULL COMMENT '问题标识码（统计用，未传时后端自动生成，前缀 UNS）',
  `ActivityCode` varchar(32) NOT NULL COMMENT '活动编码（关联 activity.ActivityCode，限问卷活动）',
  `ProblemName` varchar(255) DEFAULT NULL COMMENT '问题名称（题干，新增必填由应用层校验）',
  `ProblemNum` varchar(5000) DEFAULT NULL COMMENT '问题答案/选项配置内容（列名沿用原始 DDL，语义待业务确认）',
  `ProblemNo` int(11) DEFAULT NULL COMMENT '问题顺序（按活动查题目时按此字段升序）',
  `IsRadio` bit(1) NOT NULL DEFAULT b'1' COMMENT '是否单选：1单选 0多选',
  `Enable` bit(1) NOT NULL DEFAULT b'1' COMMENT '是否启用：1启用 0禁用',
  `AddTime` datetime DEFAULT NULL COMMENT '创建时间',
  `UpdateTime` datetime DEFAULT NULL COMMENT '最近修改时间',
  PRIMARY KEY (`Id`) USING BTREE,
  KEY `idx_1` (`ProblemCode`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='问卷活动问题配置';
