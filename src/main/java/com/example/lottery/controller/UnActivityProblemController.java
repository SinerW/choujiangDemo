package com.example.lottery.controller;

import com.example.lottery.common.ApiResult;
import com.example.lottery.model.UnActivityProblem;
import com.example.lottery.service.UnActivityProblemService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 问卷活动问题管理 REST 接口（un_activity_problem 表 CRUD）。
 * 安全约定：统一用 POST（参数不进 URL、PUT/DELETE 不经过网关/安全设备拦截），
 * 动作靠路径后缀区分：/list /activity/{code} /code/{code} /{id} /{id}/update /{id}/delete。
 * 鉴权约定同 PrizeController：管理端暂不校验（内网/开发期假定可信）。
 */
@RestController
@RequestMapping("/api/admin/unActivityProblem")
@RequiredArgsConstructor
public class UnActivityProblemController {

    private final UnActivityProblemService unActivityProblemService;

    /** 新增问卷问题（编码不传自动生成，启用状态不传默认启用） */
    @PostMapping
    public ApiResult<UnActivityProblem> create(@RequestBody UnActivityProblem unActivityProblem) {
        if (unActivityProblem.getProblemName() == null || unActivityProblem.getProblemName().isEmpty()) {
            return ApiResult.fail("问题名称不能为空");
        }
        if (unActivityProblem.getProblemNo() != null && unActivityProblem.getProblemNo() < 0) {
            return ApiResult.fail("问题顺序不能为负数");
        }
        if (unActivityProblem.getProblemNum() != null && unActivityProblem.getProblemNum() < 0) {
            return ApiResult.fail("问题答案数量不能为负数");
        }
        try {
            return ApiResult.ok(unActivityProblemService.create(unActivityProblem));
        } catch (IllegalStateException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 问题列表：可按启用状态过滤，不传 enable 查全部 */
    @PostMapping("/list")
    public ApiResult<List<UnActivityProblem>> list(@RequestParam(required = false) String enable) {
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
        List<UnActivityProblem> list = (enableFilter == null) ? unActivityProblemService.listAll()
                : unActivityProblemService.listByEnable(enableFilter);
        return ApiResult.ok(list);
    }

    /** 按活动编码查题目列表（按问题顺序升序返回，问卷端拉题用） */
    @PostMapping("/activity/{code}")
    public ApiResult<List<UnActivityProblem>> byActivity(@PathVariable String code) {
        return ApiResult.ok(unActivityProblemService.listByActivity(code));
    }

    /** 按问题编码查（走 idx_1 索引） */
    @PostMapping("/code/{code}")
    public ApiResult<UnActivityProblem> byCode(@PathVariable String code) {
        try {
            return ApiResult.ok(unActivityProblemService.getByCode(code));
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 问题详情 */
    @PostMapping("/{id}")
    public ApiResult<UnActivityProblem> detail(@PathVariable Long id) {
        try {
            return ApiResult.ok(unActivityProblemService.getById(id));
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 更新问题（仅覆盖请求里传了的字段，AddTime 不允许改） */
    @PostMapping("/{id}/update")
    public ApiResult<UnActivityProblem> update(@PathVariable Long id, @RequestBody UnActivityProblem patch) {
        if (patch.getProblemNo() != null && patch.getProblemNo() < 0) {
            return ApiResult.fail("问题顺序不能为负数");
        }
        if (patch.getProblemNum() != null && patch.getProblemNum() < 0) {
            return ApiResult.fail("问题答案数量不能为负数");
        }
        try {
            return ApiResult.ok(unActivityProblemService.update(id, patch));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 删除问题 */
    @PostMapping("/{id}/delete")
    public ApiResult<Void> delete(@PathVariable Long id) {
        try {
            unActivityProblemService.delete(id);
            return ApiResult.ok();
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

}
