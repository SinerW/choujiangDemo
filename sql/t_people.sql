-- people 建表脚本
-- 列名与 resources/mapper/PeopleMapper.xml 的 resultMap 一一对应（PascalCase），勿随意改名。
-- 建库/建表均显式 utf8mb4：库默认 latin1 时中文插入会报 1366。

CREATE TABLE IF NOT EXISTS `people` (
  `Id` bigint(20) NOT NULL AUTO_INCREMENT,
  `PeopleCode` varchar(32) NOT NULL COMMENT '员工编码',
  `PeopleName` varchar(64) NOT NULL COMMENT '员工姓名',
  `PeopleType` int(11) NOT NULL DEFAULT '0' COMMENT '0：员工 1：访客',
  `PeopleCom` int(11) DEFAULT NULL COMMENT '部门：0研发部 1商务部 2财务部 4总经办',
  `PeopleOpenId` varchar(64) DEFAULT NULL COMMENT '员工openId（小程序登录态关联字段）',
  PRIMARY KEY (`Id`) USING BTREE,
  KEY `idx_1` (`PeopleCode`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='抽奖参与人员表';
