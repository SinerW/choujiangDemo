package com.example.lottery.model;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 活动人员关联实体（纯 POJO，映射见 resources/mapper/UnActivityPeopleMapper.xml，表 un_activity_people）。
 * activity 与 people 的多对多关联：记录谁参加了哪个活动，以及关联状态（启用/签到）。
 * 关联键 ActivityCode + PeopleCode 组合防重，防重逻辑在 Service 层。
 */
@Data
@NoArgsConstructor
public class UnActivityPeople {

    /** 主键，列 Id */
    private Long id;

    /** 关联编码（外部传入，可空），列 UnCode（有 idx_1 索引） */
    private String unCode;

    /** 活动编码（关联 activity.ActivityCode），列 ActivityCode */
    private String activityCode;

    /** 员工编码（关联 people.PeopleCode），列 PeopleCode */
    private String peopleCode;

    /** 是否启用：true 启用 / false 禁用，列 Enable（bit(1)，MyBatis 自动映射 Boolean） */
    private Boolean enable;

    /** 签到：true 已签到 / false 未签到，列 Sign（bit(1)，MyBatis 自动映射 Boolean） */
    private Boolean sign;

    /** 创建时间，列 CreateTime（由 Service 在新增时写入，不允许通过更新接口改动） */
    private LocalDateTime createTime;
}
