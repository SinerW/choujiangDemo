package com.example.lottery.service;

import com.example.lottery.mapper.UnProblemPeopleMapper;
import com.example.lottery.model.Activity;
import com.example.lottery.model.UnActivityProblem;
import com.example.lottery.model.UnProblemPeople;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 问题人员关联（答题记录）服务：CRUD + 按题目/答复人维度查询。
 * 业务异常抛 IllegalArgumentException/IllegalStateException，由 controller 统一转 ApiResult.fail。
 * 约定：新增前校验题目（un_activity_problem）与答复人（people）真实存在，
 *       并校验题目所属活动未关闭（EndTime 非空且早于当前时间，新增/修改均拒绝），
 *       ProblemCode + AnswerPeople 组合防重（同一人对同一题一条答题记录，改答案走 update）；
 *       关联键不支持更新换绑，换绑走"删除 + 重新提交"；
 *       时间约定：AddTime 仅新增时写入，UpdateTime 在新增/更新时由本层刷新，控制器和前端都不碰；
 *       默认值约定：enable 未传默认启用。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UnProblemPeopleService {

    private final UnProblemPeopleMapper unProblemPeopleMapper;
    private final UnActivityProblemService unActivityProblemService;
    private final PeopleService peopleService;
    private final ActivityService activityService;

    // ---------- CRUD ----------

    /** 新增答题记录：先校验题目/答复人真实存在且所属活动未关闭，再按题目+答复人组合防重，未传启用状态默认启用，时间戳由本层写入 */
    public UnProblemPeople create(UnProblemPeople unProblemPeople) {
        // 引用完整性 + 活动未关闭校验收敛在 checkActivityOpen（活动结束后新提交与改答案都拒绝）
        checkActivityOpen(unProblemPeople.getProblemCode(), "不再接受答题提交");
        // 答复人是员工编码，校验员工存在，防错码脏数据
        peopleService.getByCode(unProblemPeople.getAnswerPeople());
        if (unProblemPeopleMapper.countByProblemCodeAndPeople(
                unProblemPeople.getProblemCode(), unProblemPeople.getAnswerPeople()) > 0) {
            throw new IllegalStateException("该人员已答过此题: "
                    + unProblemPeople.getProblemCode() + " / " + unProblemPeople.getAnswerPeople());
        }
        if (unProblemPeople.getEnable() == null) {
            unProblemPeople.setEnable(Boolean.TRUE);   // 新记录默认启用，避免 bit 列存 NULL 三态
        }
        LocalDateTime now = LocalDateTime.now();
        unProblemPeople.setAddTime(now);
        unProblemPeople.setUpdateTime(now);
        unProblemPeopleMapper.insert(unProblemPeople);   // 主键已回填到 unProblemPeople.id
        log.info("[答题记录] 新增 problem={} people={}",
                unProblemPeople.getProblemCode(), unProblemPeople.getAnswerPeople());
        return unProblemPeople;
    }

    /** 更新：仅允许改 ProblemAnswer/Enable（关联键与 AddTime 不允许改），客户端未传的字段不会被清空；所属活动已结束一律拒绝 */
    public UnProblemPeople update(Long id, UnProblemPeople patch) {
        UnProblemPeople record = getById(id);
        // 活动关闭后答题进入只读统计口径：改答案/改启用状态都不允许（删记录走 delete 不受限）
        checkActivityOpen(record.getProblemCode(), "不再接受答案修改");
        if (patch.getProblemAnswer() != null) {
            record.setProblemAnswer(patch.getProblemAnswer());
        }
        if (patch.getEnable() != null) {
            record.setEnable(patch.getEnable());
        }
        record.setUpdateTime(LocalDateTime.now());
        unProblemPeopleMapper.updateById(record);
        return record;
    }

    /** 删除 */
    public void delete(Long id) {
        getById(id);
        unProblemPeopleMapper.deleteById(id);
        log.info("[答题记录] 删除 id={}", id);
    }

    /** 按 id 查详情，不存在则抛业务异常 */
    public UnProblemPeople getById(Long id) {
        UnProblemPeople record = unProblemPeopleMapper.selectById(id);
        if (record == null) {
            throw new IllegalArgumentException("答题记录不存在: " + id);
        }
        return record;
    }

    // ---------- 维度查询 ----------

    /** 全量列表 */
    public List<UnProblemPeople> listAll() {
        return unProblemPeopleMapper.selectAll();
    }

    /** 按答案编码查答题记录（某题的所有人答案，统计场景最常用） */
    public List<UnProblemPeople> listByProblem(String problemCode) {
        return unProblemPeopleMapper.selectByProblemCode(problemCode);
    }

    /** 按答复人查答题记录（某人答过的所有题） */
    public List<UnProblemPeople> listByPeople(String answerPeople) {
        return unProblemPeopleMapper.selectByAnswerPeople(answerPeople);
    }

    /** 按启用状态查：true 启用 / false 禁用 */
    public List<UnProblemPeople> listByEnable(Boolean enable) {
        return unProblemPeopleMapper.selectByEnable(enable);
    }

    /** 按题目+答复人定位答题记录（判答过/改答案前定位用），不存在抛业务异常 */
    public UnProblemPeople getByProblemAndPeople(String problemCode, String answerPeople) {
        UnProblemPeople record = unProblemPeopleMapper.selectByProblemCodeAndPeople(problemCode, answerPeople);
        if (record == null) {
            throw new IllegalArgumentException("该人员未答过此题: " + problemCode + " / " + answerPeople);
        }
        return record;
    }

    // ---------- 校验 ----------

    /**
     * 校验题目真实存在且所属问卷活动未关闭（EndTime 非空且早于当前时间），新增/修改答题共用。
     * 引用完整性顺路覆盖：题目/活动编码是脏数据时在这里以"题目不存在"/"活动不存在"暴露；
     * 只校验存在不拦禁用题（管理端允许补录禁用题的答案）。
     */
    private void checkActivityOpen(String problemCode, String action) {
        UnActivityProblem problem = unActivityProblemService.getByCode(problemCode);
        Activity activity = activityService.getByCode(problem.getActivityCode());
        if (activity.getEndTime() != null && activity.getEndTime().isBefore(LocalDateTime.now())) {
            throw new IllegalStateException("问卷所属活动已结束: " + problem.getActivityCode()
                    + "，结束时间 " + activity.getEndTime() + "，" + action);
        }
    }
}
