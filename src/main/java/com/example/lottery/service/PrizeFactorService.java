package com.example.lottery.service;

import com.example.lottery.common.CodeGenerator;
import com.example.lottery.mapper.PrizeFactorMapper;
import com.example.lottery.model.PrizeFactor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 抽奖因子服务：CRUD + 按 code/prize/enable 查询（奖项配置因子，类似问卷活动配置题目）。
 * 业务异常抛 IllegalArgumentException/IllegalStateException，由 controller 统一转 ApiResult.fail。
 * 约定：FactorCode 未传自动生成（PZF 前缀）且防重；PrizeCode 关联的奖品必须真实存在，
 *       关联键不支持更新换绑（换绑走删除+重新创建）；Enable 未传默认启用；
 *       本表无时间列，Service 不写时间戳。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PrizeFactorService {

    /** 自动生成因子编码的前缀 */
    private static final String CODE_PREFIX = "PZF";

    private final PrizeFactorMapper prizeFactorMapper;
    private final PrizeService prizeService;

    // ---------- CRUD ----------

    /** 新增：奖品编码必须真实存在；因子编码未传自动生成（PZF 前缀）且防重；未传启用状态默认启用 */
    public PrizeFactor create(PrizeFactor factor) {
        if (!StringUtils.hasText(factor.getPrizeCode())) {
            throw new IllegalArgumentException("奖品编码不能为空");
        }
        prizeService.getByCode(factor.getPrizeCode());   // 奖品不存在抛业务异常
        if (!StringUtils.hasText(factor.getFactorCode())) {
            factor.setFactorCode(CodeGenerator.generate(CODE_PREFIX));
        }
        if (prizeFactorMapper.countByCode(factor.getFactorCode()) > 0) {
            throw new IllegalStateException("因子编码已存在: " + factor.getFactorCode());
        }
        if (factor.getEnable() == null) {
            factor.setEnable(Boolean.TRUE);   // 未传默认启用，避免 bit 列存 NULL 三态
        }
        prizeFactorMapper.insert(factor);   // 主键已回填到 factor.id
        log.info("[抽奖因子] 新增 prize={} factor={} 编码={}",
                factor.getPrizeCode(), factor.getFactorName(), factor.getFactorCode());
        return factor;
    }

    /** 更新：按 id 查出后逐字段覆盖（PrizeCode 关联键不支持换绑），客户端未传的字段不会被清空 */
    public PrizeFactor update(Long id, PrizeFactor patch) {
        PrizeFactor factor = getById(id);
        if (patch.getFactorCode() != null) {
            PrizeFactor other = prizeFactorMapper.selectByCode(patch.getFactorCode());
            if (other != null && !other.getId().equals(id)) {
                throw new IllegalStateException("因子编码已存在: " + patch.getFactorCode());
            }
            factor.setFactorCode(patch.getFactorCode());
        }
        if (patch.getFactorName() != null) {
            factor.setFactorName(patch.getFactorName());
        }
        if (patch.getFactorType() != null) {
            factor.setFactorType(patch.getFactorType());
        }
        if (patch.getEnable() != null) {
            factor.setEnable(patch.getEnable());
        }
        if (patch.getFactorBusiness() != null) {
            factor.setFactorBusiness(patch.getFactorBusiness());
        }
        if (patch.getFormActivityCode() != null) {
            factor.setFormActivityCode(patch.getFormActivityCode());
        }
        if (patch.getFactorContent() != null) {
            factor.setFactorContent(patch.getFactorContent());
        }
        prizeFactorMapper.updateById(factor);
        return factor;
    }

    /** 删除 */
    public void delete(Long id) {
        getById(id);
        prizeFactorMapper.deleteById(id);
        log.info("[抽奖因子] 删除 id={}", id);
    }

    /** 按 id 查详情，不存在则抛业务异常 */
    public PrizeFactor getById(Long id) {
        PrizeFactor factor = prizeFactorMapper.selectById(id);
        if (factor == null) {
            throw new IllegalArgumentException("抽奖因子不存在: " + id);
        }
        return factor;
    }

    /** 全量列表 */
    public List<PrizeFactor> listAll() {
        return prizeFactorMapper.selectAll();
    }

    /** 按启用状态查：true 启用 / false 禁用 */
    public List<PrizeFactor> listByEnable(Boolean enable) {
        return prizeFactorMapper.selectByEnable(enable);
    }

    /** 按因子编码查 */
    public PrizeFactor getByCode(String code) {
        PrizeFactor factor = prizeFactorMapper.selectByCode(code);
        if (factor == null) {
            throw new IllegalArgumentException("抽奖因子不存在，编码: " + code);
        }
        return factor;
    }

    /** 按奖品编码查因子列表（奖项配置因子场景） */
    public List<PrizeFactor> listByPrize(String prizeCode) {
        return prizeFactorMapper.selectByPrizeCode(prizeCode);
    }
}
