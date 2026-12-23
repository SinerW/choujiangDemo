package com.example.lottery.service;

import com.example.lottery.common.ActivityBoundException;
import com.example.lottery.common.CodeGenerator;
import com.example.lottery.mapper.PrizeMapper;
import com.example.lottery.model.Activity;
import com.example.lottery.model.Prize;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 奖品服务：CRUD + 按 code/enable 查询 + 绑定活动。
 * 业务异常抛 IllegalArgumentException/IllegalStateException，由 controller 统一转 ApiResult.fail；
 * 绑定冲突因需携带已绑定活动信息，抛 ActivityBoundException（controller 单独捕获组装 data）。
 * 时间约定：AddTime 仅新增时写入，UpdateTime 在新增/更新时由本层刷新，控制器和前端都不碰。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PrizeService {

    /** 自动生成奖品编码的前缀 */
    private static final String CODE_PREFIX = "PZ";

    private final PrizeMapper prizeMapper;
    private final ActivityService activityService;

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

    /**
     * 开奖占用一份奖品（多轮开奖核心）：PrizeNum 原子递减 1，递减后归零（含 NULL 按 1 份的老数据口径）自动置
     * Enable=false 标识奖项抽完。返回 true=本轮开出后已抽完（已禁用），false=仍有剩余份数。
     * 同奖品并发由 PrizeNumberService 的 busyPrizes 互斥串行化，递减前读到的份数即真实值；
     * SQL 层 PrizeNum > 0 条件兜底：返回 0 行说明已无剩余份数，抛业务异常（此时中奖结果不应落库）。
     */
    public boolean drawOne(String prizeCode) {
        Prize prize = getByCode(prizeCode);
        if (prizeMapper.decreasePrizeNum(prize.getId(), LocalDateTime.now()) == 0) {
            throw new IllegalStateException("该奖项已抽完: " + prizeCode);
        }
        Integer num = prize.getPrizeNum();
        boolean exhausted = (num == null || num <= 1);
        if (exhausted) {
            Prize disable = new Prize();
            disable.setEnable(Boolean.FALSE);
            update(prize.getId(), disable);   // 通用部分更新只覆盖 Enable/UpdateTime
            log.info("[奖品] 份数抽完自动禁用 编码={}", prizeCode);
        }
        return exhausted;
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

    /** 按剩余份数查仍有库存的奖品（PrizeNum 不为 0，NULL 按 1 份口径）：中奖者跨活动禁用取活动范围用 */
    public List<Prize> listPrizeNumNotZero() {
        return prizeMapper.selectByPrizeNumNotZero();
    }

    /** 按奖品编码查 */
    public Prize getByCode(String code) {
        Prize prize = prizeMapper.selectByCode(code);
        if (prize == null) {
            throw new IllegalArgumentException("奖品不存在，编码: " + code);
        }
        return prize;
    }

    /**
     * 绑定活动：把 activityCode 写到奖品记录上，同一奖品同一时间只挂一个活动。
     * 校验顺序（失败快返回）：
     * 1) 奖品不存在 -> IllegalArgumentException；
     * 2) 目标活动不存在 -> IllegalArgumentException；
     * 3) 已绑定其他活动 -> ActivityBoundException，携带已绑定活动信息供前端展示占用方；
     * 4) 已绑定的就是同一活动 -> 幂等成功，不重复写库（前端重复提交/重试不报错）。
     * 返回 {prize, activity} 复合结果，前端绑定成功后可直接展示活动名，无需二次查询。
     */
    public Map<String, Object> bindActivity(String prizeCode, String activityCode) {
        Prize prize = getByCode(prizeCode);
        Activity activity = activityService.getByCode(activityCode);
        String boundCode = prize.getActivityCode();
        if (boundCode != null && !boundCode.equals(activityCode)) {
            Activity boundActivity = activityService.getByCode(boundCode);
            throw new ActivityBoundException(
                    "该奖品已绑定活动[" + boundActivity.getActivityName() + "]，编码: " + boundCode,
                    boundActivity);
        }
        if (boundCode == null || boundCode.equals("")) {
            prize.setActivityCode(activityCode);
            prize.setUpdateTime(LocalDateTime.now());
            prizeMapper.updateById(prize);   // 部分更新仅覆盖 ActivityCode/UpdateTime，其余字段原值保留
            log.info("[奖品] 绑定活动 编码={} -> 活动={}", prizeCode, activityCode);
        }
        Map<String, Object> result = new HashMap<>();
        result.put("prize", prize);
        result.put("activity", activity);
        return result;
    }
}
