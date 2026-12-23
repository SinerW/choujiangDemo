package com.example.lottery.service;

import com.example.lottery.common.CodeGenerator;
import com.example.lottery.mapper.UnActivityPeopleMapper;
import com.example.lottery.model.People;
import com.example.lottery.model.UnActivityPeople;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 活动人员关联服务：CRUD + 关联维度查询 + 签到。
 * 业务异常抛 IllegalArgumentException/IllegalStateException，由 controller 统一转 ApiResult.fail。
 * 约定：ActivityCode + PeopleCode 组合防重（同一活动同一人一条关联记录）；
 *       UnCode 未传时自动生成（UN 前缀），同码允许多条（批次场景，无唯一性校验）；
 *       关联键不支持更新换绑，换绑走"删除 + 重新关联"；
 *       CreateTime 仅新增时写入，签到动作单独提供 sign 方法（核心业务动作，不埋在通用 update 里）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UnActivityPeopleService {

    /** 自动生成关联编码的前缀 */
    private static final String CODE_PREFIX = "UNAP";

    private final UnActivityPeopleMapper unActivityPeopleMapper;
    private final PeopleService peopleService;

    // ---------- CRUD ----------

    /** 新增关联：活动+人员组合防重，编码未传则自动生成（UN 前缀），未传启用状态默认启用，未传签到状态默认未签到，创建时间由本层写入 */
    public UnActivityPeople create(UnActivityPeople unActivityPeople) {
        if (unActivityPeopleMapper.countByActivityAndPeople(
                unActivityPeople.getActivityCode(), unActivityPeople.getPeopleCode()) > 0) {
            throw new IllegalStateException("该人员已在活动中: "
                    + unActivityPeople.getActivityCode() + " / " + unActivityPeople.getPeopleCode());
        }
        if (!StringUtils.hasText(unActivityPeople.getUnCode())) {
            unActivityPeople.setUnCode(CodeGenerator.generate(CODE_PREFIX));
        }
        if (unActivityPeople.getEnable() == null) {
            unActivityPeople.setEnable(Boolean.TRUE);   // 新关联默认启用，避免 bit 列存 NULL 三态
        }
        if (unActivityPeople.getSign() == null) {
            unActivityPeople.setSign(Boolean.FALSE);   // 新关联默认未签到
        }
        unActivityPeople.setCreateTime(LocalDateTime.now());
        unActivityPeopleMapper.insert(unActivityPeople);   // 主键已回填到 unActivityPeople.id
        log.info("[活动人员] 新增关联 activity={} people={} unCode={}",
                unActivityPeople.getActivityCode(), unActivityPeople.getPeopleCode(), unActivityPeople.getUnCode());
        return unActivityPeople;
    }

    /** 更新：仅允许改 UnCode/Enable/Sign（关联键与 CreateTime 不允许改），客户端未传的字段不会被清空 */
    public UnActivityPeople update(Long id, UnActivityPeople patch) {
        UnActivityPeople record = getById(id);
        if (patch.getUnCode() != null) {
            record.setUnCode(patch.getUnCode());
        }
        if (patch.getEnable() != null) {
            record.setEnable(patch.getEnable());
        }
        if (patch.getSign() != null) {
            record.setSign(patch.getSign());
        }
        unActivityPeopleMapper.updateById(record);
        return record;
    }

    /** 删除 */
    public void delete(Long id) {
        getById(id);
        unActivityPeopleMapper.deleteById(id);
        log.info("[活动人员] 删除关联 id={}", id);
    }

    /** 按 id 查详情，不存在则抛业务异常 */
    public UnActivityPeople getById(Long id) {
        UnActivityPeople record = unActivityPeopleMapper.selectById(id);
        if (record == null) {
            throw new IllegalArgumentException("活动人员关联不存在: " + id);
        }
        return record;
    }

    // ---------- 维度查询 ----------

    /** 全量列表 */
    public List<UnActivityPeople> listAll() {
        return unActivityPeopleMapper.selectAll();
    }

    /** 按活动编码查参与人列表；sign 可选：true 已签到 / false 未签到 / null 全部；enable 可选：true 启用 / false 禁用 / null 全部 */
    public List<UnActivityPeople> listByActivity(String activityCode, Boolean sign, Boolean enable) {
        return unActivityPeopleMapper.selectByActivityCode(activityCode, sign, enable);
    }

    /** 按员工编码查参与的活动列表 */
    public List<UnActivityPeople> listByPeople(String peopleCode) {
        return unActivityPeopleMapper.selectByPeopleCode(peopleCode);
    }

    /** 按启用状态查：true 启用 / false 禁用 */
    public List<UnActivityPeople> listByEnable(Boolean enable) {
        return unActivityPeopleMapper.selectByEnable(enable);
    }

    /** 按关联编码查（走 idx_1 索引，可能多条） */
    public List<UnActivityPeople> listByUnCode(String unCode) {
        return unActivityPeopleMapper.selectByUnCode(unCode);
    }

    /** 按活动+人员查关联（扫码签到凭 token 反查身份用），不存在抛业务异常 */
    public UnActivityPeople getByActivityAndPeople(String activityCode, String peopleCode) {
        UnActivityPeople record = unActivityPeopleMapper.selectByActivityAndPeople(activityCode, peopleCode);
        if (record == null) {
            throw new IllegalArgumentException("该人员不在活动中: " + activityCode + " / " + peopleCode);
        }
        return record;
    }

    /**
     * 签到校验：按微信 openId 反查人员在指定活动里的关联记录。
     * openId 未绑定任何人员 / 人员不在该活动，都返回 null（对扫码页静默校验而言属正常情况，不是错误），
     * 关联记录存在时 sign 即签到状态。
     */
    public UnActivityPeople getByActivityAndOpenId(String activityCode, String openId) {
        People people = peopleService.findByOpenId(openId);
        if (people == null) {
            return null;
        }
        return unActivityPeopleMapper.selectByActivityAndPeople(activityCode, people.getPeopleCode());
    }

    // ---------- 业务动作 ----------

    /** 签到：把 Sign 置为 true，重复签到抛业务异常 */
    public UnActivityPeople sign(Long id) {
        UnActivityPeople record = getById(id);
        if (Boolean.TRUE.equals(record.getSign())) {
            throw new IllegalStateException("该人员已签到: " + record.getPeopleCode());
        }
        record.setSign(Boolean.TRUE);
        unActivityPeopleMapper.updateById(record);
        log.info("[活动人员] 签到 id={} activity={} people={}",
                id, record.getActivityCode(), record.getPeopleCode());
        return record;
    }

    /** 扫码签到：先校验关联存在（异常时不做任何写入）→ 绑定微信 openId 到人员 → 复用 sign 置已签到（重复签到抛"已签到"；token 过期校验在 SignTokenService 层） */
    public UnActivityPeople signByToken(String activityCode, String peopleCode, String openId) {
        UnActivityPeople record = getByActivityAndPeople(activityCode, peopleCode);
        peopleService.bindOpenId(peopleCode, openId);
        UnActivityPeople signed = sign(record.getId());
        log.info("[活动人员] 扫码签到 activity={} people={} openId={}", activityCode, peopleCode, openId);
        return signed;
    }

    /**
     * 中奖者跨活动禁用：把人员在指定活动集合里的关联记录批量置 Enable=false（中奖过不能再参与别的抽奖）。
     * 效果经 buildPrizeNumber 的 enable=true 号码池过滤生效；activityCodes 为空直接返回 0
     * （IN () 是 SQL 语法错误，必须守卫）；已是禁用状态的行幂等不受影响。
     */
    public int disableInActivities(String peopleCode, List<String> activityCodes) {
        if (activityCodes == null || activityCodes.isEmpty()) {
            return 0;
        }
        int rows = unActivityPeopleMapper.disableByActivityCodes(peopleCode, activityCodes);
        log.info("[活动人员] 中奖跨活动禁用 people={} 活动={} 行数={}", peopleCode, activityCodes, rows);
        return rows;
    }
}
