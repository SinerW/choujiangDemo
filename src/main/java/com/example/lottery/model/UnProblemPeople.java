package com.example.lottery.model;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 问题人员关联实体（纯 POJO，映射见 resources/mapper/UnProblemPeopleMapper.xml，表 un_problem_people）。
 * 问卷答题记录：记录谁（AnswerPeople）对哪道题（ProblemCode）提交了什么答案（ProblemAnswer）。
 * ProblemCode 关联 un_activity_problem.ProblemCode；关联键 ProblemCode + AnswerPeople 组合防重，防重逻辑在 Service 层。
 */
@Data
@NoArgsConstructor
public class UnProblemPeople {

    /** 主键，列 Id */
    private Long id;

    /** 答案编码（关联 un_activity_problem.ProblemCode），列 ProblemCode */
    private String problemCode;

    /** 问题答案，列 ProblemAnswer */
    private String problemAnswer;

    /** 答复人（人员编码/标识，原样存储），列 AnswerPeople */
    private String answerPeople;

    /** 是否启用：true 启用 / false 禁用，列 Enable（bit(1)，MyBatis 自动映射 Boolean） */
    private Boolean enable;

    /** 创建时间，列 AddTime（由 Service 在新增时写入，不允许通过更新接口改动） */
    private LocalDateTime addTime;

    /** 最近修改时间，列 UpdateTime（由 Service 在新增/更新时刷新） */
    private LocalDateTime updateTime;
}
