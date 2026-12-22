-- prize 建表脚本
-- 列名与 resources/mapper/PrizeMapper.xml 的 resultMap 一一对应（PascalCase），勿随意改名。
-- Enable 用 bit(1)，MyBatis 自动映射 Boolean；PrizeCode 新建未传时后端自动生成（前缀 PZ），故允许为空。
-- 与原始 DDL 的差异：
--   1. 新增 ActivityCode 列（绑定的活动编码，可空=未绑定；同一奖品同一时间只挂在一个活动下）
-- 本地表已建过的环境，直接执行下方 ALTER 语句补列：
-- ALTER TABLE `prize` ADD COLUMN `ActivityCode` varchar(32) CHARACTER SET utf8mb4 DEFAULT NULL COMMENT '绑定的活动编码（可空=未绑定，关联 activity.ActivityCode）' AFTER `PrizeNum`;

CREATE TABLE IF NOT EXISTS `prize` (
  `Id` bigint(20) NOT NULL AUTO_INCREMENT,
  `PrizeCode` varchar(32) DEFAULT NULL COMMENT '奖品编码（后端自动生成，前缀 PZ）',
  `PrizeName` varchar(64) NOT NULL COMMENT '奖品名称',
  `PrizeNum` int(11) NOT NULL DEFAULT '0' COMMENT '奖品数量',
  `ActivityCode` varchar(32) CHARACTER SET utf8mb4 DEFAULT NULL COMMENT '绑定的活动编码（可空=未绑定，关联 activity.ActivityCode）',
  `Enable` bit(1) NOT NULL DEFAULT b'1' COMMENT '是否启用：1启用 0禁用',
  `AddTime` datetime DEFAULT NULL COMMENT '创建时间',
  `UpdateTime` datetime DEFAULT NULL COMMENT '最近修改时间',
  PRIMARY KEY (`Id`) USING BTREE,
  KEY `idx_1` (`PrizeCode`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='奖品表';
