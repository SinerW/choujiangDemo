-- un_activity_problem 建表脚本
-- 列名与 resources/mapper/UnActivityProblemMapper.xml 的 resultMap 一一对应（PascalCase），勿随意改名。
-- 建库/建表均显式 utf8mb4：库默认 latin1 时中文插入会报 1366。
-- 注意：utf8mb4_0900_ai_ci 为 MySQL 8.0 专属排序规则，5.7 及以下不支持；
--       若需在远程库执行，请将排序规则改为 utf8mb4_general_ci。
-- 本版相对上一版的差异（2026-12 表结构调整）：
--   1. 删除 IsRadio 列（是否单选/多选）：题型概念取消，代码已同步移除该字段的映射与默认值逻辑
--   2. ProblemSignCode 列位置挪到表尾（列位置不影响代码，仅 DDL 展示顺序变化）
--   3. ProblemNum varchar(5000) -> int(11)：语义确认为"问题答案数量"，数字类型，代码实体已同步改 Integer
-- 存量库升级：已按旧结构建过表的环境，依次执行下方 ALTER 语句
-- ALTER TABLE `un_activity_problem` DROP COLUMN `IsRadio`;
-- ALTER TABLE `un_activity_problem` MODIFY COLUMN `ProblemNum` int(11) DEFAULT NULL COMMENT '问题答案数量';

CREATE TABLE IF NOT EXISTS `un_activity_problem` (
  `Id` bigint(20) NOT NULL AUTO_INCREMENT,
  `ProblemCode` varchar(255) NOT NULL COMMENT '答案编码（新建未传时后端自动生成，前缀 UNPR，走 idx_1 索引）',
  `ActivityCode` varchar(255) NOT NULL COMMENT '活动编码（关联 activity.ActivityCode，限问卷活动）',
  `ProblemName` varchar(255) DEFAULT NULL COMMENT '问题名称（题干，新增必填由应用层校验）',
  `ProblemNum` int(11) DEFAULT NULL COMMENT '问题答案数量（可空，不能为负由应用层校验）',
  `ProblemNo` int(11) DEFAULT NULL COMMENT '问题顺序（按活动查题目时按此字段升序）',
  `Enable` bit(1) NOT NULL DEFAULT b'1' COMMENT '是否启用：1启用 0禁用',
  `AddTime` datetime DEFAULT NULL COMMENT '创建时间',
  `UpdateTime` datetime DEFAULT NULL COMMENT '最近修改时间',
  `ProblemSignCode` varchar(255) DEFAULT NULL COMMENT '问题标识码，用于统计使用（未传时后端自动生成，前缀 UNS，同码允许多条）',
  PRIMARY KEY (`Id`) USING BTREE,
  KEY `idx_1` (`ProblemCode`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='问卷活动答案配置';
