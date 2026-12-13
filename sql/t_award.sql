-- t_award 建表脚本
-- 背景：持久层已由 JPA 换为 MyBatis，不再有 ddl-auto 自动建表，需在 chexing-dev 库手动执行。
-- 列名与 resources/mapper/AwardMapper.xml 的 resultMap 一一对应，勿随意改名。

CREATE TABLE IF NOT EXISTS `t_award` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `name` varchar(64) NOT NULL COMMENT '奖项名称，如一等奖',
  `description` varchar(255) DEFAULT NULL COMMENT '奖项描述/奖品说明',
  `status` varchar(16) NOT NULL DEFAULT 'IDLE' COMMENT 'IDLE-未开始 DRAWING-进行中 FINISHED-已抽完',
  `createTime` datetime DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='抽奖奖项表';
