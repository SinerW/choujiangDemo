package com.example.lottery.model;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 奖品员工关联实体（纯 POJO，映射见 resources/mapper/UnPrizePeopleMapper.xml，表 un_prize_people）。
 * 记录某活动某奖项下每个员工分到的抽奖票号（PrizeNumber 用 || 分隔拼接多人多号），
 * 多轮开奖：中奖后回填 WinPrize/WinNumber/WinRound 并置 Enable=false（票号退出后续轮次号码池）；票号分配阶段不写（NULL=未开奖）。
 */
@Data
@NoArgsConstructor
public class UnPrizePeople {

    /** 主键，列 Id */
    private Long id;

    /** 奖品编码（关联 prize.PrizeCode），列 PrizeCode */
    private String prizeCode;

    /** 员工编码（关联 people.PeopleCode），列 PeopleCode */
    private String peopleCode;

    /** 活动编码（关联 activity.ActivityCode），列 ActivityCode */
    private String activityCode;

    /** 奖项参与号码：该员工分到的票号按 || 拼接（如 "12||5||33"），列 PrizeNumber */
    private String prizeNumber;

    /** 是否中奖：true 中奖 / false 未中奖，列 WinPrize（bit(1)，分配阶段不写=未开奖） */
    private Boolean winPrize;

    /** 中奖号码，仅中奖时有值，列 WinNumber（分配阶段不写） */
    private String winNumber;

    /** 中奖轮次：该奖品第几次开奖（1 起），列 WinRound（仅中奖行回填；未中奖/未开奖为 NULL） */
    private Integer winRound;

    /** 是否启用：true 启用 / false 禁用，列 Enable（bit(1)，MyBatis 自动映射 Boolean） */
    private Boolean enable;

    /** 创建时间，列 AddTime（由 Service 在分配票号时写入） */
    private LocalDateTime addTime;

    /** 最近修改时间，列 UpdateTime（开奖回填 WinPrize/WinNumber 时刷新，分配阶段不写） */
    private LocalDateTime updateTime;
}
