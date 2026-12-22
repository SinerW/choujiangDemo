package com.example.lottery.model;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * 奖品员工关联详情（un_prize_people 联表 prize 的查询视图，非表实体）。
 * /my 查自己的参与票号接口的返回结构：分配行本体 + 所属奖品的展示字段。
 * 仅 selectByPeopleCode 联表查询使用（映射见 resources/mapper/UnPrizePeopleMapper.xml 的 DetailResultMap），
 * 不参与票号分配/开奖回填的写入链路。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
public class UnPrizePeopleDetail extends UnPrizePeople {

    /** 奖品名称（联表 prize.PrizeName），展示用 */
    private String prizeName;

    /** 奖品剩余份数（联表 prize.PrizeNum），展示用：多轮开奖下每开一轮减 1，0 即已抽完 */
    private Integer prizeNum;

    /** 奖品启用状态（联表 prize.Enable，别名 PrizeEnable 防与关联表 Enable 列冲突）：多轮开奖下 false 即份数已抽完（或管理端手动禁用），前端据此标"已开奖未中奖" */
    private Boolean prizeEnable;
}
