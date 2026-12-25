package com.example.lottery.mapper;

import com.example.lottery.model.UnPrizePeopleDetail;
import com.example.lottery.model.UnPrizePeople;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 奖品员工关联 Mapper：SQL 见 resources/mapper/UnPrizePeopleMapper.xml。
 * 写侧服务"构建抽奖人数"时的票号分配（先清后插，PrizeNumberService 编排）；
 * 查询侧供小程序反查自己的参与票号（UnPrizePeopleService）与开奖取号码池（PrizeNumberService）。
 */
public interface UnPrizePeopleMapper {

    /** 新增，主键回填到 unPrizePeople.id */
    int insert(UnPrizePeople unPrizePeople);

    /** 重复构建清旧分配（先清后插，以最后一次构建为准）：只删未中奖行（WinPrize 非 true），
     *  历史中奖行保留——多轮开奖下重建（补人/改票数）不得抹掉已开出的中奖记录 */
    int deleteNotWinByActivityAndPrize(@Param("activityCode") String activityCode,
                                       @Param("prizeCode") String prizeCode);

    /** 按 id 部分更新（仅覆盖非空字段：开奖回填 WinPrize/WinNumber/WinRound 并置中奖行 Enable=false 用） */
    int updateById(UnPrizePeople unPrizePeople);

    /** 开奖后批量标记未中奖：该奖品下 Enable=true 且 WinPrize 仍为 NULL 的行置 false（WinNumber 不写保持 NULL），返回标记行数 */
    int markNotWinByPrize(@Param("prizeCode") String prizeCode,
                          @Param("updateTime") LocalDateTime updateTime);

    /** 中奖者跨活动禁用：把人员在指定活动集合里仍启用的分配行（Enable=1，含未开奖 WinPrize=NULL 行）
     *  置 Enable=false——票号立即退出这些活动各奖品已构建的号码池（号码池直接取自分配行，先建号后开奖也生效）；
     *  中奖行已被回填置 Enable=false 自然排除，已禁用行幂等；返回受影响行数，空集合由调用方守卫 */
    int disableByActivityCodes(@Param("peopleCode") String peopleCode,
                               @Param("activityCodes") List<String> activityCodes,
                               @Param("updateTime") LocalDateTime updateTime);

    /** 按奖品编码查票号分配列表；enable 可选过滤启用状态，null 查全部（开奖取号码池用 enable=true） */
    List<UnPrizePeople> selectByPrize(@Param("prizeCode") String prizeCode,
                                      @Param("enable") Boolean enable);

    /**
     * 按员工编码查自己的参与票号（联表 prize 带奖品信息，返回 UnPrizePeopleDetail）。
     * 过滤：仅启用（Enable=1）且自己未中奖（WinNumber IS NULL）的分配行——中奖的行不在此返回，
     * 中奖信息走开奖时的 PRIZE_WIN 定向推送；一人可能多行（每个奖项一行），查不到返回空列表。
     */
    List<UnPrizePeopleDetail> selectByPeopleCode(@Param("peopleCode") String peopleCode);

    /**
     * 按员工编码查自己的参与记录（/my/history，已定局的行，联表 prize 带奖品信息）。
     * 范围 = 中奖行（WinNumber 非空，含多轮开奖中途已开出的中奖）∪ 已结束奖项的未中奖行（prize.Enable=0），
     * 与 selectByPeopleCode（进行中票号）互斥不重叠；同一奖项多轮中奖一人多行，
     * 按最近动态倒序（中奖时间/标记未中奖时间），查不到返回空列表。
     */
    List<UnPrizePeopleDetail> selectHistoryByPeopleCode(@Param("peopleCode") String peopleCode);

    /**
     * 按活动编码查票号分配/中奖记录（管理端"人员配置"抽屉用，联表 prize 带奖品信息）。
     * 不过滤行状态：分配行（未开奖）与中奖行（WinNumber 非空）都返回，消费方按 winNumber 区分——
     * 前端只取中奖行按 peopleCode 把中奖奖项标记到成员列表；一人可能多行（每个奖项一行），查不到返回空列表。
     */
    List<UnPrizePeopleDetail> selectByActivity(@Param("activityCode") String activityCode);
}
