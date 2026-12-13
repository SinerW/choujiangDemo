package com.example.lottery.mapper;

import com.example.lottery.model.Prize;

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

    /** 编码计数（>0 即已存在，用于新增/改码防重） */
    int countByCode(String prizeCode);
}
