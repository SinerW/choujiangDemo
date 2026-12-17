-- un_problem_people 建表脚本
-- 列名与 resources/mapper/UnProblemPeopleMapper.xml 的 resultMap 一一对应（PascalCase），勿随意改名。
-- 建库/建表均显式 utf8mb4：库默认 latin1 时中文插入会报 1366。
-- 注意：utf8mb4_0900_ai_ci 为 MySQL 8.0 专属排序规则，5.7 及以下不支持；
--       若需在远程库执行，请将排序规则改为 utf8mb4_general_ci。
-- 与原始 DDL 的差异：无（按原始 DDL 原样落库）。
-- 业务语义：问卷答题记录 —— 记录谁（AnswerPeople）对哪道题（ProblemCode）提交了什么答案（ProblemAnswer），
--           是问卷统计（配合 un_activity_problem.ProblemSignCode）的数据源。
-- 建议（未加，待业务确认）：若"一人一题一条答案"，可加唯一索引兜底并发重复提交：
--   UNIQUE KEY `uk_problem_people` (`ProblemCode`, `AnswerPeople`)
--   （当前 Service 层已做组合防重，加索引是把防线下沉到库层）

CREATE TABLE IF NOT EXISTS `un_problem_people` (
  `Id` bigint(20) NOT NULL AUTO_INCREMENT,
  `ProblemCode` varchar(255) NOT NULL COMMENT '答案编码（关联 un_activity_problem.ProblemCode）',
  `ProblemAnswer` varchar(500) DEFAULT NULL COMMENT '问题答案',
  `AnswerPeople` varchar(255) DEFAULT NULL COMMENT '答复人',
  `Enable` bit(1) NOT NULL DEFAULT b'1' COMMENT '是否启用：1启用 0禁用',
  `AddTime` datetime DEFAULT NULL COMMENT '创建时间',
  `UpdateTime` datetime DEFAULT NULL COMMENT '最近修改时间',
  PRIMARY KEY (`Id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='问题人员关联表';
