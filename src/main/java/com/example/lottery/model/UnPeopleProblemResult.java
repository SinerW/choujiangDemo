package com.example.lottery.model;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 问卷人员得票数实体（纯 POJO，映射见 resources/mapper/UnPeopleProblemResultMapper.xml，表 un_people_problem_result）。
 * 问卷关闭后统计出的得票结果：每行 = 某员工在某题上的得票情况。
 * ResultCount 与投票记录（un_problem_people.ProblemAnswer）风格一致，按名次 || 拼接：
 * "第一名票数||第二名票数||第三名票数…"，名次数以题目 ProblemNum 为准。
 */
@Data
@NoArgsConstructor
public class UnPeopleProblemResult {

    /** 主键，列 Id */
    private Long id;

    /** 员工编码（关联 people.PeopleCode），列 PeopleCode */
    private String peopleCode;

    /** 问题编码（关联 un_activity_problem.ProblemCode），列 ProblemCode */
    private String problemCode;

    /** 活动编码（关联 activity.ActivityCode），列 ActivityCode */
    private String activityCode;

    /** 投票数量：各名次得票数按 || 拼接（"第一名||第二名||第三名…"），列 ResultCount（varchar） */
    private String resultCount;

    /** 创建时间，列 AddTime（落库时由 Service 写入，前端只读） */
    private LocalDateTime addTime;

    /** 最近修改时间，列 UpdateTime（落库时由 Service 写入，前端只读） */
    private LocalDateTime updateTime;

    /** 是否启用：true 启用 / false 禁用，列 Enable（bit(1)） */
    private Boolean enable;
}
