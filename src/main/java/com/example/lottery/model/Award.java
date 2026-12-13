package com.example.lottery.model;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 奖项实体（纯 POJO，映射见 resources/mapper/AwardMapper.xml，表 t_award）。
 */
@Data
@NoArgsConstructor
public class Award {

    /** 主键，列 id */
    private Long id;

    /** 奖项名称，如"一等奖"，列 name */
    private String name;

    /** 奖项描述 / 奖品说明，列 description */
    private String description;

    /** IDLE-未开始 DRAWING-进行中 FINISHED-已抽完，列 status */
    private String status = "IDLE";

    /** 创建时间，列 createTime */
    private LocalDateTime createTime = LocalDateTime.now();
}
