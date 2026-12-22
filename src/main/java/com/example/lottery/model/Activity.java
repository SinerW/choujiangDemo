package com.example.lottery.model;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 活动实体（纯 POJO，映射见 resources/mapper/ActivityMapper.xml，表 activity）。
 * 抽奖活动的时间窗口与启用状态由本表维护，奖项（Award）在活动下开展。
 */
@Data
@NoArgsConstructor
public class Activity {

    /** 活动类型：普通活动 */
    public static final int TYPE_NORMAL = 0;
    /** 活动类型：问卷活动 */
    public static final int TYPE_QUESTIONNAIRE = 1;
    /** 活动类型：抽奖活动 */
    public static final int TYPE_LOTTERY = 2;

    /** 主键，列 Id */
    private Long id;

    /** 活动编码，列 ActivityCode（有 idx_1 索引；新建未传时后端自动生成，前缀 ACT） */
    private String activityCode;

    /** 活动名称，列 ActivityName */
    private String activityName;

    /** 活动开始时间，列 BeginTime */
    private LocalDateTime beginTime;

    /** 活动结束时间，列 EndTime */
    private LocalDateTime endTime;

    /** 是否启用：true 启用 / false 禁用，列 Enable（bit(1)，MyBatis 自动映射 Boolean） */
    private Boolean enable;

    /** 活动类型 0：普通活动；1：问卷活动；2：抽奖活动，列 ActivityType（可空，见 TYPE_ 常量） */
    private Integer activityType;

    /** 开奖方式：true 自动 / false 手动，列 Auto（bit(1)，MyBatis 自动映射 Boolean；新增不传默认手动） */
    private Boolean auto;

    /** 绑定的奖品列表（非表列，resultMap 不映射；仅活动列表接口对 ActivityType=2 抽奖活动按 ActivityCode 反查 prize 填充，其余场景为 null） */
    private List<Prize> prizes;

}
