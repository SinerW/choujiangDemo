package com.example.lottery.service;

import com.example.lottery.common.CodeGenerator;
import com.example.lottery.mapper.UnActivityProblemMapper;
import com.example.lottery.model.UnActivityProblem;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 问卷活动问题服务：CRUD + 按活动/编码/启用状态查询。
 * 业务异常抛 IllegalArgumentException/IllegalStateException，由 controller 统一转 ApiResult.fail。
 * 时间约定：AddTime 仅新增时写入，UpdateTime 在新增/更新时由本层刷新，控制器和前端都不碰。
 * 默认值约定：enable 未传默认启用，isRadio 未传默认单选。
 * 编码约定：ProblemCode 主编码强防重；ProblemSignCode 统计标识码未传自动生成（UNS 前缀），
 *           同码允许多条（统计口径可能多题共享），无唯一性校验。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UnActivityProblemService {

    /** 自动生成问题编码的前缀 */
    private static final String CODE_PREFIX = "UNPR";

    /** 自动生成问题标识码（统计用）的前缀 */
    private static final String CODE_PREFIX_SIGN = "UNS";

    private final UnActivityProblemMapper unActivityProblemMapper;

    // ---------- CRUD ----------

    /** 新增：编码未传则自动生成（UNPR 前缀），未传启用状态默认启用，未传题型默认单选，时间戳由本层写入 */
    public UnActivityProblem create(UnActivityProblem unActivityProblem) {
        if (!StringUtils.hasText(unActivityProblem.getProblemCode())) {
            unActivityProblem.setProblemCode(CodeGenerator.generate(CODE_PREFIX));
        }
        if (!StringUtils.hasText(unActivityProblem.getProblemSignCode())) {
            unActivityProblem.setProblemSignCode(CodeGenerator.generate(CODE_PREFIX_SIGN));
        }
        if (unActivityProblemMapper.countByCode(unActivityProblem.getProblemCode()) > 0) {
            throw new IllegalStateException("问题编码已存在: " + unActivityProblem.getProblemCode());
        }
        if (unActivityProblem.getIsRadio() == null) {
            unActivityProblem.setIsRadio(Boolean.TRUE);   // 未传题型默认单选，避免 bit 列存 NULL 三态
        }
        if (unActivityProblem.getEnable() == null) {
            unActivityProblem.setEnable(Boolean.TRUE);   // 新问题默认启用
        }
        LocalDateTime now = LocalDateTime.now();
        unActivityProblem.setAddTime(now);
        unActivityProblem.setUpdateTime(now);
        unActivityProblemMapper.insert(unActivityProblem);   // 主键已回填到 unActivityProblem.id
        log.info("[问卷问题] 新增 activity={} problem={} 编码={}",
                unActivityProblem.getActivityCode(), unActivityProblem.getProblemName(), unActivityProblem.getProblemCode());
        return unActivityProblem;
    }

    /** 更新：按 id 查出后逐字段覆盖，客户端未传的字段不会被清空 */
    public UnActivityProblem update(Long id, UnActivityProblem patch) {
        UnActivityProblem problem = getById(id);
        if (patch.getProblemCode() != null) {
            UnActivityProblem other = unActivityProblemMapper.selectByCode(patch.getProblemCode());
            if (other != null && !other.getId().equals(id)) {
                throw new IllegalStateException("问题编码已存在: " + patch.getProblemCode());
            }
            problem.setProblemCode(patch.getProblemCode());
        }
        if (patch.getProblemSignCode() != null) {
            problem.setProblemSignCode(patch.getProblemSignCode());
        }
        if (patch.getProblemName() != null) {
            problem.setProblemName(patch.getProblemName());
        }
        if (patch.getProblemNum() != null) {
            problem.setProblemNum(patch.getProblemNum());
        }
        if (patch.getProblemNo() != null) {
            problem.setProblemNo(patch.getProblemNo());
        }
        if (patch.getIsRadio() != null) {
            problem.setIsRadio(patch.getIsRadio());
        }
        if (patch.getEnable() != null) {
            problem.setEnable(patch.getEnable());
        }
        problem.setUpdateTime(LocalDateTime.now());
        unActivityProblemMapper.updateById(problem);
        return problem;
    }

    /** 删除 */
    public void delete(Long id) {
        getById(id);
        unActivityProblemMapper.deleteById(id);
        log.info("[问卷问题] 删除 id={}", id);
    }

    /** 按 id 查详情，不存在则抛业务异常 */
    public UnActivityProblem getById(Long id) {
        UnActivityProblem problem = unActivityProblemMapper.selectById(id);
        if (problem == null) {
            throw new IllegalArgumentException("问卷问题不存在: " + id);
        }
        return problem;
    }

    // ---------- 查询 ----------

    /** 全量列表 */
    public List<UnActivityProblem> listAll() {
        return unActivityProblemMapper.selectAll();
    }

    /** 按活动编码查题目列表（按 ProblemNo 升序，题目顺序业务语义） */
    public List<UnActivityProblem> listByActivity(String activityCode) {
        return unActivityProblemMapper.selectByActivityCode(activityCode);
    }

    /** 按启用状态查：true 启用 / false 禁用 */
    public List<UnActivityProblem> listByEnable(Boolean enable) {
        return unActivityProblemMapper.selectByEnable(enable);
    }

    /** 按问题编码查 */
    public UnActivityProblem getByCode(String code) {
        UnActivityProblem problem = unActivityProblemMapper.selectByCode(code);
        if (problem == null) {
            throw new IllegalArgumentException("问卷问题不存在，编码: " + code);
        }
        return problem;
    }
}
