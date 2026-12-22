package com.example.lottery.model;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 奖品实体（纯 POJO，映射见 resources/mapper/PrizeMapper.xml，表 prize）。
 * 奖项（Award）抽中后对应发放的实物即本表记录，PrizeCode 与 Award 模块解耦、独立编码。
 */
@Data
@NoArgsConstructor
public class Prize {

    /** 主键，列 Id */
    private Long id;

    /** 奖品编码，列 PrizeCode（有 idx_1 索引；新建未传时后端自动生成，前缀 PZ） */
    private String prizeCode;

    /** 奖品名称，列 PrizeName */
    private String prizeName;

    /** 奖品数量，列 PrizeNum */
    private Integer prizeNum;

    /** 绑定的活动编码，列 ActivityCode（可空=未绑定；同一奖品同一时间只挂在一个活动下，改绑需业务层冲突检查） */
    private String activityCode;

    /** 是否启用：true 启用 / false 禁用，列 Enable（bit(1)，MyBatis 自动映射 Boolean） */
    private Boolean enable;

    /** 是否启用抽奖因子：true 走 prize_factor 因子配置抽奖 / false 普通抽奖，列 Factor（bit(1)，DDL 默认 NULL，应用层新增未传时默认 false 避免 NULL 三态） */
    private Boolean factor;

    /** 创建时间，列 AddTime（由 Service 在新增时写入，业务层不暴露修改入口） */
    private LocalDateTime addTime;

    /** 最近修改时间，列 UpdateTime（由 Service 在新增/更新时刷新） */
    private LocalDateTime updateTime;
}
