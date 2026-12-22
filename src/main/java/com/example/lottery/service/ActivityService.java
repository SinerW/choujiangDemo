package com.example.lottery.service;

import com.example.lottery.common.CodeGenerator;
import com.example.lottery.mapper.ActivityMapper;
import com.example.lottery.mapper.PrizeMapper;
import com.example.lottery.model.Activity;
import com.example.lottery.model.Prize;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 活动服务：CRUD + 按 code/enable 查询。
 * 业务异常抛 IllegalArgumentException/IllegalStateException，由 controller 统一转 ApiResult.fail。
 * 与 Prize 的差异：本表无 AddTime/UpdateTime 列，BeginTime/EndTime 是业务时间窗口，
 * 允许客户端传入和修改，由本层校验 begin <= end。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ActivityService {

    /** 自动生成活动编码的前缀 */
    private static final String CODE_PREFIX = "ACT";

    private final ActivityMapper activityMapper;
    /** 跨表取数直接用 PrizeMapper（ PrizeService 已反向依赖本类，Service 层互注入会成环，构造器注入启动失败） */
    private final PrizeMapper prizeMapper;

    // ---------- CRUD ----------

    /** 新增：编码未传则自动生成（ACT 前缀），未传启用状态默认启用 */
    public Activity create(Activity activity) {
        if (!StringUtils.hasText(activity.getActivityCode())) {
            activity.setActivityCode(CodeGenerator.generate(CODE_PREFIX));
        }
        if (activityMapper.countByCode(activity.getActivityCode()) > 0) {
            throw new IllegalStateException("活动编码已存在: " + activity.getActivityCode());
        }
        if (activity.getEnable() == null) {
            activity.setEnable(Boolean.TRUE);   // 新活动默认启用，避免 bit 列存 NULL 三态
        }
        if (activity.getAuto() == null) {
            activity.setAuto(Boolean.FALSE);    // 开奖方式默认手动：自动开奖依赖触发机制，保守默认
        }
        validateTimeWindow(activity.getBeginTime(), activity.getEndTime());
        activityMapper.insert(activity);   // 主键已回填到 activity.id
        log.info("[活动] 新增 {} 编码={}", activity.getActivityName(), activity.getActivityCode());
        return activity;
    }

    /** 更新：按 id 查出后逐字段覆盖，客户端未传的字段不会被清空；合并后校验时间窗口 */
    public Activity update(Long id, Activity patch) {
        Activity activity = getById(id);
        if (patch.getActivityCode() != null) {
            Activity other = activityMapper.selectByCode(patch.getActivityCode());
            if (other != null && !other.getId().equals(id)) {
                throw new IllegalStateException("活动编码已存在: " + patch.getActivityCode());
            }
            activity.setActivityCode(patch.getActivityCode());
        }
        if (patch.getActivityName() != null) {
            activity.setActivityName(patch.getActivityName());
        }
        if (patch.getBeginTime() != null) {
            activity.setBeginTime(patch.getBeginTime());
        }
        if (patch.getEndTime() != null) {
            activity.setEndTime(patch.getEndTime());
        }
        if (patch.getEnable() != null) {
            activity.setEnable(patch.getEnable());
        }
        if (patch.getActivityType() != null) {
            activity.setActivityType(patch.getActivityType());
        }
        if (patch.getAuto() != null) {
            activity.setAuto(patch.getAuto());
        }
        validateTimeWindow(activity.getBeginTime(), activity.getEndTime());
        activityMapper.updateById(activity);
        return activity;
    }

    /** 删除 */
    public void delete(Long id) {
        getById(id);
        activityMapper.deleteById(id);
        log.info("[活动] 删除 id={}", id);
    }

    /** 按 id 查详情，不存在则抛业务异常 */
    public Activity getById(Long id) {
        Activity activity = activityMapper.selectById(id);
        if (activity == null) {
            throw new IllegalArgumentException("活动不存在: " + id);
        }
        return activity;
    }

    /** 全量列表 */
    public List<Activity> listAll() {
        return activityMapper.selectAll();
    }

    /** 按启用状态查：true 启用 / false 禁用 */
    public List<Activity> listByEnable(Boolean enable,Integer type) {
        return activityMapper.selectByEnable(enable,type);
    }

    /**
     * 当前进行中的活动：启用中且当前时间落在 BeginTime~EndTime 窗口内（窗口字段为 null 视为该侧不设限）。
     * 本表无独立"启动状态"字段，"进行中"由 Enable + 时间窗口推导。
     * 可能返回多条（运营同时开多个活动），由调用方决定取舍。
     */
    public List<Activity> listRunning(Integer type) {
        LocalDateTime now = LocalDateTime.now();
        List<Activity> running = new ArrayList<>();
        for (Activity activity : listByEnable(Boolean.TRUE,type)) {
            boolean afterBegin = activity.getBeginTime() == null || !now.isBefore(activity.getBeginTime());
            boolean beforeEnd = activity.getEndTime() == null || !now.isAfter(activity.getEndTime());
            if (afterBegin && beforeEnd) {
                running.add(activity);
            }
        }
        return running;
    }

    /** 按活动编码查 */
    public Activity getByCode(String code) {
        Activity activity = activityMapper.selectByCode(code);
        if (activity == null) {
            throw new IllegalArgumentException("活动不存在，编码: " + code);
        }
        return activity;
    }

    /**
     * 就地填充抽奖活动(ActivityType=2)绑定的奖品列表到 activity.prizes，其余类型不动（prizes 保持 null）。
     * 实现说明：按 ActivityCode 反查 prize 表（ActivityService 注入的是 PrizeMapper，原因见字段注释），
     * 不用 SQL JOIN——项目 Mapper 全部单表 SQL，保持风格一致，且该反查可被抽奖取奖品池等场景复用。
     * 管理端活动量级小，逐活动反查的额外开销可忽略。
     */
    public void fillPrizes(List<Activity> activities) {
        if (activities == null) {
            return;
        }
        for (Activity activity : activities) {
            if (activity.getActivityType() != null && activity.getActivityType() == Activity.TYPE_LOTTERY) {
                activity.setPrizes(prizeMapper.selectByActivityCode(activity.getActivityCode()));
            }
        }
    }

    /**
     * 关闭活动：把当前时间写入 EndTime（"关闭问卷"入口在 UnActivityProblemController /close/{code}）。
     * 不走 validateTimeWindow：关闭是终态运营动作，活动还没开始（BeginTime 在未来）也应允许直接关掉。
     */
    public void closeByCode(String activityCode) {
        Activity activity = getByCode(activityCode);
        LocalDateTime now = LocalDateTime.now();
        activity.setEndTime(now);
        activityMapper.updateById(activity);   // 部分更新仅覆盖 EndTime，其余字段原样保留
        log.info("[活动] 关闭 编码={} 名称={} EndTime={}", activityCode, activity.getActivityName(), now);
    }

    /** 时间窗口校验：两个字段都有值时，开始时间不得晚于结束时间 */
    private void validateTimeWindow(java.time.LocalDateTime beginTime, java.time.LocalDateTime endTime) {
        if (beginTime != null && endTime != null && beginTime.isAfter(endTime)) {
            throw new IllegalArgumentException("活动开始时间不能晚于结束时间");
        }
    }
}
