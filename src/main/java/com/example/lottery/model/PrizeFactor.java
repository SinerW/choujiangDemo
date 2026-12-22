package com.example.lottery.model;

import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 抽奖因子实体（纯 POJO，映射见 resources/mapper/PrizeFactorMapper.xml，表 prize_factor）。
 * 奖项启用抽奖因子（prize.Factor=true）后，按本表配置影响该奖品相关抽奖的概率/梯度。
 * 注意：
 *   1. 本表 DDL 没有 AddTime/UpdateTime 列，实体不含时间字段；
 *   2. 列名 FoctorContent 是建表时的拼写笔误（应为 FactorContent），按实际列名映射，Java 属性名用正确拼写。
 */
@Data
@NoArgsConstructor
public class PrizeFactor {

    /** 主键，列 Id */
    private Long id;

    /** 因子编码，列 FactorCode（新建未传时后端自动生成，前缀 PZF） */
    private String factorCode;

    /** 奖品编码（关联 prize.PrizeCode），列 PrizeCode（关联键，不支持更新换绑，换绑走删除+重新创建） */
    private String prizeCode;

    /** 因子名称，列 FactorName（新增必填） */
    private String factorName;

    /** 因子类型：0 时间类型 / 1 数字类型，列 FactorType（可空，由应用层校验取值） */
    private Integer factorType;

    /** 是否启用：true 启用 / false 禁用，列 Enable（bit(1)，DDL 默认 1，应用层新增未传时默认 true） */
    private Boolean enable;

    /** 因子业务，列 FactorBusiness（可空；"START"=入职时间 / "All"=总票数 / "PEOPLE"=个人得票数，取值常量后续随人数构建逻辑补充） */
    private String factorBusiness;

    /** 因子来源活动编码，列 FormActivityCode（可空；列名按原始 DDL 的 Form 拼写映射，勿改，同 FoctorContent 先例） */
    private String formActivityCode;

    /** 因子占比，列 FoctorContent（varchar：使用 || 分割、按梯度排列；段语义随因子类型而定，暂只做非空段校验） */
    private String factorContent;
}
