package com.example.lottery.service;

import com.example.lottery.common.CodeGenerator;
import com.example.lottery.mapper.PrizeMapper;
import com.example.lottery.model.Prize;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 奖品服务：CRUD + 按 code/enable 查询。
 * 业务异常抛 IllegalArgumentException/IllegalStateException，由 controller 统一转 ApiResult.fail。
 * 时间约定：AddTime 仅新增时写入，UpdateTime 在新增/更新时由本层刷新，控制器和前端都不碰。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PrizeService {

    /** 自动生成奖品编码的前缀 */
    private static final String CODE_PREFIX = "PZ";

    private final PrizeMapper prizeMapper;

    // ---------- CRUD ----------

    /** 新增：编码未传则自动生成（PZ 前缀），未传启用状态默认启用，时间戳由本层写入 */
    public Prize create(Prize prize) {
        if (!StringUtils.hasText(prize.getPrizeCode())) {
            prize.setPrizeCode(CodeGenerator.generate(CODE_PREFIX));
        }
        if (prizeMapper.countByCode(prize.getPrizeCode()) > 0) {
            throw new IllegalStateException("奖品编码已存在: " + prize.getPrizeCode());
        }
        if (prize.getEnable() == null) {
            prize.setEnable(Boolean.TRUE);   // 新奖品默认启用，避免 bit 列存 NULL 三态
        }
        if (prize.getFactor() == null) {
            prize.setFactor(Boolean.FALSE);   // 未传默认不启用抽奖因子，避免 bit 列存 NULL 三态
        }
        LocalDateTime now = LocalDateTime.now();
        prize.setAddTime(now);
        prize.setUpdateTime(now);
        prizeMapper.insert(prize);   // 主键已回填到 prize.id
        log.info("[奖品] 新增 {} 编码={}", prize.getPrizeName(), prize.getPrizeCode());
        return prize;
    }

    /** 更新：按 id 查出后逐字段覆盖，客户端未传的字段不会被清空 */
    public Prize update(Long id, Prize patch) {
        Prize prize = getById(id);
        if (patch.getPrizeCode() != null) {
            Prize other = prizeMapper.selectByCode(patch.getPrizeCode());
            if (other != null && !other.getId().equals(id)) {
                throw new IllegalStateException("奖品编码已存在: " + patch.getPrizeCode());
            }
            prize.setPrizeCode(patch.getPrizeCode());
        }
        if (patch.getPrizeName() != null) {
            prize.setPrizeName(patch.getPrizeName());
        }
        if (patch.getPrizeNum() != null) {
            prize.setPrizeNum(patch.getPrizeNum());
        }
        if (patch.getEnable() != null) {
            prize.setEnable(patch.getEnable());
        }
        if (patch.getFactor() != null) {
            prize.setFactor(patch.getFactor());
        }
        prize.setUpdateTime(LocalDateTime.now());
        prizeMapper.updateById(prize);
        return prize;
    }

    /** 删除 */
    public void delete(Long id) {
        getById(id);
        prizeMapper.deleteById(id);
        log.info("[奖品] 删除 id={}", id);
    }

    /** 按 id 查详情，不存在则抛业务异常 */
    public Prize getById(Long id) {
        Prize prize = prizeMapper.selectById(id);
        if (prize == null) {
            throw new IllegalArgumentException("奖品不存在: " + id);
        }
        return prize;
    }

    /** 全量列表 */
    public List<Prize> listAll() {
        return prizeMapper.selectAll();
    }

    /** 按启用状态查：true 启用 / false 禁用 */
    public List<Prize> listByEnable(Boolean enable) {
        return prizeMapper.selectByEnable(enable);
    }

    /** 按奖品编码查 */
    public Prize getByCode(String code) {
        Prize prize = prizeMapper.selectByCode(code);
        if (prize == null) {
            throw new IllegalArgumentException("奖品不存在，编码: " + code);
        }
        return prize;
    }
}
