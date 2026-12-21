package com.example.lottery.controller;

import com.example.lottery.common.ApiResult;
import com.example.lottery.model.UnProblemPeople;
import com.example.lottery.service.UnPeopleProblemResultService;
import com.example.lottery.service.UnProblemPeopleService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 问题人员关联（答题记录）REST 接口（un_problem_people 表 CRUD）。
 * 安全约定：统一用 POST（参数不进 URL、PUT/DELETE 不经过网关/安全设备拦截），
 * 动作靠路径后缀区分：/list /problem/{code} /people/{code} /{id} /{id}/update /{id}/delete /count/console /count/people。
 * 鉴权约定同 PrizeController：管理端暂不校验（内网/开发期假定可信）。
 */
@RestController
@RequestMapping("/api/admin/unProblemPeople")
@RequiredArgsConstructor
public class UnProblemPeopleController {

    private final UnProblemPeopleService unProblemPeopleService;
    private final UnPeopleProblemResultService unPeopleProblemResultService;

    /** 新增答题记录（题目/答复人编码须真实存在；启用状态不传默认启用；同一人对同一题重复提交返回失败，改答案走 update） */
    @PostMapping
    public ApiResult<UnProblemPeople> create(@RequestBody UnProblemPeople unProblemPeople) {
        if (unProblemPeople.getProblemCode() == null || unProblemPeople.getProblemCode().isEmpty()) {
            return ApiResult.fail("答案编码不能为空");
        }
        if (unProblemPeople.getAnswerPeople() == null || unProblemPeople.getAnswerPeople().isEmpty()) {
            return ApiResult.fail("答复人不能为空");
        }
        if (unProblemPeople.getProblemAnswer() == null || unProblemPeople.getProblemAnswer().isEmpty()) {
            return ApiResult.fail("问题答案不能为空");
        }
        try {
            return ApiResult.ok(unProblemPeopleService.create(unProblemPeople));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /**
     * 大屏看板：本题每个名次取得票最多的员工。
     * 排除规则：前一名次获胜者在后续所有名次不再参选（每人最多占一个名次）；
     * 同票按员工编码字典序取第一；某名次候选全 0 票时该名次无人获奖（peopleCode 为 null）。
     * 优先读落库统计结果（题目禁用时生成），未落库时实时计算返回。
     */
    @PostMapping("/count/console")
    public ApiResult<Map<String, Object>> countProblemInConsole(@RequestBody ProblemCountReq req) {
        if (req.getProblemCode() == null || req.getProblemCode().isEmpty()) {
            return ApiResult.fail("problemCode 不能为空");
        }
        try {
            return ApiResult.ok(unPeopleProblemResultService.rankWinners(req.getProblemCode()));
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 单人统计：查某员工在本题各名次的得票数，0 票返回 0（优先读落库统计结果，未落库时实时计算返回） */
    @PostMapping("/count/people")
    public ApiResult<Map<String, Object>> countProblemPeople(@RequestBody ProblemCountReq req) {
        if (req.getProblemCode() == null || req.getProblemCode().isEmpty()) {
            return ApiResult.fail("problemCode 不能为空");
        }
        if (req.getPeopleCode() == null || req.getPeopleCode().isEmpty()) {
            return ApiResult.fail("peopleCode 不能为空");
        }
        try {
            return ApiResult.ok(unPeopleProblemResultService.peopleVotes(req.getProblemCode(), req.getPeopleCode()));
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 统计查询请求体（非实体类，不入 model 包，作为 controller 静态内部类）：/count/console 只需 problemCode，/count/people 两个都必填 */
    @Data
    public static class ProblemCountReq {
        /** 问题编码 */
        private String problemCode;
        /** 员工编码（/count/people 必填，/count/console 忽略） */
        private String peopleCode;
    }

    /** 答题记录列表：可按启用状态过滤，不传 enable 查全部 */
    @PostMapping("/list")
    public ApiResult<List<UnProblemPeople>> list(@RequestParam(required = false) String enable) {
        Boolean enableFilter = null;
        if (enable != null) {
            if ("true".equalsIgnoreCase(enable)) {
                enableFilter = Boolean.TRUE;
            } else if ("false".equalsIgnoreCase(enable)) {
                enableFilter = Boolean.FALSE;
            } else {
                return ApiResult.fail("enable 参数需为 true/false");
            }
        }
        List<UnProblemPeople> list = (enableFilter == null) ? unProblemPeopleService.listAll()
                : unProblemPeopleService.listByEnable(enableFilter);
        return ApiResult.ok(list);
    }

    /** 按答案编码查答题记录（某题的所有人答案，统计场景最常用） */
    @PostMapping("/problem/{code}")
    public ApiResult<List<UnProblemPeople>> byProblem(@PathVariable String code) {
        return ApiResult.ok(unProblemPeopleService.listByProblem(code));
    }

    /** 按答复人查答题记录（某人答过的所有题） */
    @PostMapping("/people/{code}")
    public ApiResult<List<UnProblemPeople>> byPeople(@PathVariable String code) {
        return ApiResult.ok(unProblemPeopleService.listByPeople(code));
    }

    /** 答题记录详情 */
    @PostMapping("/{id}")
    public ApiResult<UnProblemPeople> detail(@PathVariable Long id) {
        try {
            return ApiResult.ok(unProblemPeopleService.getById(id));
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 更新答题记录（仅允许改 ProblemAnswer/Enable，关联键换绑走删除+重新提交） */
    @PostMapping("/{id}/update")
    public ApiResult<UnProblemPeople> update(@PathVariable Long id, @RequestBody UnProblemPeople patch) {
        try {
            return ApiResult.ok(unProblemPeopleService.update(id, patch));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 删除答题记录 */
    @PostMapping("/{id}/delete")
    public ApiResult<Void> delete(@PathVariable Long id) {
        try {
            unProblemPeopleService.delete(id);
            return ApiResult.ok();
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }
}
