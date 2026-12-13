package com.example.lottery.model;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 问卷活动问题实体（纯 POJO，映射见 resources/mapper/UnActivityProblemMapper.xml，表 un_activity_problem）。
 * 问卷类活动的题目配置：题干、答案/选项内容、题目顺序、单选/多选。
 * ProblemCode 独立编码（前缀 UNPR），通过 ActivityCode 与 activity 表关联。
 */
@Data
@NoArgsConstructor
public class UnActivityProblem {

    /** 主键，列 Id */
    private Long id;

    /** 问题编码，列 ProblemCode（有 idx_1 索引；新建未传时后端自动生成，前缀 UNPR） */
    private String problemCode;

    /** 问题标识码（用于统计），列 ProblemSignCode（新建未传时后端自动生成，前缀 UNS；同码允许多条，无防重） */
    private String problemSignCode;

    /** 活动编码（关联 activity.ActivityCode，限问卷活动），列 ActivityCode */
    private String activityCode;

    /** 问题名称（题干），列 ProblemName（新增必填，由应用层校验） */
    private String problemName;

    /** 问题答案/选项配置内容，列 ProblemNum（列名为历史命名，语义待业务确认） */
    private String problemNum;

    /** 问题顺序，列 ProblemNo（按活动查题目时按此字段升序排列） */
    private Integer problemNo;

    /** 是否单选：true 单选 / false 多选，列 IsRadio（bit(1)，MyBatis 自动映射 Boolean；新建未传默认单选） */
    private Boolean isRadio;

    /** 是否启用：true 启用 / false 禁用，列 Enable（bit(1)，MyBatis 自动映射 Boolean） */
    private Boolean enable;

    /** 创建时间，列 AddTime（由 Service 在新增时写入，业务层不暴露修改入口） */
    private LocalDateTime addTime;

    /** 最近修改时间，列 UpdateTime（由 Service 在新增/更新时刷新） */
    private LocalDateTime updateTime;
}
