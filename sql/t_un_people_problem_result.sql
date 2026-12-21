-- un_people_problem_result 建表脚本
-- 列名与 resources/mapper/UnPeopleProblemResultMapper.xml 的 resultMap 一一对应（PascalCase），勿随意改名。
-- 建库/建表均显式 utf8mb4：库默认 latin1 时中文插入会报 1366。
-- 注意：utf8mb4_0900_ai_ci 为 MySQL 8.0 专属排序规则，5.7 及以下不支持；
--       若需在远程库执行，请将排序规则改为 utf8mb4_general_ci。
-- 与原始 DDL 的差异：
--   1. 表名由建表时的 un_people_problem_resullt（resullt 双写）改名而来；
--   2. ResultCount 由 int(11) 改为 varchar(255)——得票存储格式与投票记录一致，按名次 || 拼接。
-- 业务语义：问卷人员得票数 —— 问卷关闭时统计，每行 = 某员工在某题上的得票情况，
--   ResultCount 为 "第一名票数||第二名票数||第三名票数…"（名次数以题目 ProblemNum 为准）。
-- 本表不暴露 CRUD 接口，仅由问卷关闭统计流程写入/查询。

CREATE TABLE IF NOT EXISTS `un_people_problem_result` (
  `Id` bigint(20) NOT NULL AUTO_INCREMENT,
  `PeopleCode` varchar(255) NOT NULL COMMENT '员工编码',
  `ProblemCode` varchar(255) NOT NULL COMMENT '问题编码',
  `ActivityCode` varchar(255) NOT NULL COMMENT '活动编码',
  `ResultCount` varchar(255) DEFAULT NULL COMMENT '投票数量（各名次得票数按||拼接：第一名||第二名||第三名…，与投票记录风格一致）',
  `AddTime` datetime DEFAULT NULL COMMENT '创建时间',
  `UpdateTime` datetime DEFAULT NULL COMMENT '最近修改时间',
  `Enable` bit(1) DEFAULT NULL COMMENT '是否启用 true-启用   false-禁用',
  PRIMARY KEY (`Id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='问卷人员得票数';
