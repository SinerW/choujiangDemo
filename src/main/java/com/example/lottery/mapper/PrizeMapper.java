package com.example.lottery.mapper;

import com.example.lottery.model.Prize;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 奖品 Mapper：SQL 见 resources/mapper/PrizeMapper.xml。
 * 查不到时直接返回 null，由 Service 层做空值判断。
 */
public interface PrizeMapper {

    /** 新增，主键回填到 prize.id */
    int insert(Prize prize);

    /** 按 id 部分更新（仅覆盖非空字段，AddTime 不允许改） */
    int updateById(Prize prize);

    /** 开奖占用一份：PrizeNum 原子递减 1（SQL 层带 PrizeNum > 0 条件防负数），UpdateTime 同步刷新；返回 0 = 已无剩余份数 */
    int decreasePrizeNum(@Param("id") Long id, @Param("updateTime") LocalDateTime updateTime);

    /** 按 id 删除 */
    int deleteById(Long id);

    /** 按 id 查 */
    Prize selectById(Long id);

    /** 全量列表 */
    List<Prize> selectAll();

    /** 按启用状态查：true 启用 / false 禁用 */
    List<Prize> selectByEnable(Boolean enable);

    /** 按奖品编码查（走 idx_1 索引） */
    Prize selectByCode(String prizeCode);

    /** 按绑定的活动编码查奖品列表（走 ActivityCode 列；无绑定返回空列表） */
    List<Prize> selectByActivityCode(String activityCode);

    /** 按剩余份数查仍有库存的奖品（PrizeNum 不为 0；NULL 按 drawOne 的 1 份口径视为有剩余）：中奖者跨活动禁用用 */
    List<Prize> selectByPrizeNumNotZero();

    /** 编码计数（>0 即已存在，用于新增/改码防重） */
    int countByCode(String prizeCode);
}
