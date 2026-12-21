package com.example.lottery.mapper;

import com.example.lottery.model.PrizeFactor;

import java.util.List;

/**
 * 抽奖因子 Mapper：SQL 见 resources/mapper/PrizeFactorMapper.xml。
 * 查不到时直接返回 null/空列表，由 Service 层做空值判断。
 * 注意：本表暂不暴露给抽奖流程，仅管理端配置 CRUD，抽奖消费待后续接入。
 */
public interface PrizeFactorMapper {

    /** 新增，主键回填到 factor.id */
    int insert(PrizeFactor factor);

    /** 按 id 更新（部分更新，null 字段不覆盖；PrizeCode 关联键不参与更新） */
    int updateById(PrizeFactor factor);

    /** 删除 */
    int deleteById(Long id);

    /** 按 id 查 */
    PrizeFactor selectById(Long id);

    /** 全量列表（按 id 倒序，新配置在前） */
    List<PrizeFactor> selectAll();

    /** 按启用状态查 */
    List<PrizeFactor> selectByEnable(Boolean enable);

    /** 按因子编码查 */
    PrizeFactor selectByCode(String factorCode);

    /** 因子编码计数（防重校验用） */
    int countByCode(String factorCode);

    /** 按奖品编码查因子列表（奖项配置因子场景最常用） */
    List<PrizeFactor> selectByPrizeCode(String prizeCode);
}
