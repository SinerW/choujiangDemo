package com.example.lottery.controller;

import com.example.lottery.common.ApiResult;
import com.example.lottery.model.UnActivityPeople;
import com.example.lottery.service.UnActivityPeopleService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 活动人员关联 REST 接口（un_activity_people 表 CRUD + 签到）。
 * 安全约定：统一用 POST（参数不进 URL、PUT/DELETE 不经过网关/安全设备拦截），
 * 动作靠路径后缀区分：/list /activity/{code} /people/{code} /un/{unCode} /{id} /{id}/update /{id}/sign /{id}/delete。
 * 鉴权约定同 PrizeController：管理端暂不校验（内网/开发期假定可信）。
 */
@RestController
@RequestMapping("/api/admin/unActivityPeople")
@RequiredArgsConstructor
public class UnActivityPeopleController {

    private final UnActivityPeopleService unActivityPeopleService;

    /** 新增关联（启用状态不传默认启用，签到状态不传默认未签到） */
    @PostMapping
    public ApiResult<UnActivityPeople> create(@RequestBody UnActivityPeople unActivityPeople) {
        if (unActivityPeople.getActivityCode() == null || unActivityPeople.getActivityCode().isEmpty()) {
            return ApiResult.fail("活动编码不能为空");
        }
        if (unActivityPeople.getPeopleCode() == null || unActivityPeople.getPeopleCode().isEmpty()) {
            return ApiResult.fail("员工编码不能为空");
        }
        try {
            return ApiResult.ok(unActivityPeopleService.create(unActivityPeople));
        } catch (IllegalStateException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 关联列表：可按启用状态过滤，不传 enable 查全部 */
    @PostMapping("/list")
    public ApiResult<List<UnActivityPeople>> list(@RequestParam(required = false) String enable) {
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
        List<UnActivityPeople> list = (enableFilter == null) ? unActivityPeopleService.listAll()
                : unActivityPeopleService.listByEnable(enableFilter);
        return ApiResult.ok(list);
    }

    /** 按活动编码查参与人列表（关联表最常用查询） */
    @PostMapping("/activity/{code}")
    public ApiResult<List<UnActivityPeople>> byActivity(@PathVariable String code) {
        return ApiResult.ok(unActivityPeopleService.listByActivity(code));
    }

    /** 按员工编码查参与的活动列表 */
    @PostMapping("/people/{code}")
    public ApiResult<List<UnActivityPeople>> byPeople(@PathVariable String code) {
        return ApiResult.ok(unActivityPeopleService.listByPeople(code));
    }

    /** 按关联编码查（走 idx_1 索引，可能多条） */
    @PostMapping("/un/{unCode}")
    public ApiResult<List<UnActivityPeople>> byUnCode(@PathVariable String unCode) {
        return ApiResult.ok(unActivityPeopleService.listByUnCode(unCode));
    }

    /** 关联详情 */
    @PostMapping("/{id}")
    public ApiResult<UnActivityPeople> detail(@PathVariable Long id) {
        try {
            return ApiResult.ok(unActivityPeopleService.getById(id));
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 更新关联（仅允许改 UnCode/Enable/Sign，关联键换绑走删除+重新关联） */
    @PostMapping("/{id}/update")
    public ApiResult<UnActivityPeople> update(@PathVariable Long id, @RequestBody UnActivityPeople patch) {
        try {
            return ApiResult.ok(unActivityPeopleService.update(id, patch));
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 签到（重复签到返回失败） */
    @PostMapping("/{id}/sign")
    public ApiResult<UnActivityPeople> sign(@PathVariable Long id) {
        try {
            return ApiResult.ok(unActivityPeopleService.sign(id));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 删除关联 */
    @PostMapping("/{id}/delete")
    public ApiResult<Void> delete(@PathVariable Long id) {
        try {
            unActivityPeopleService.delete(id);
            return ApiResult.ok();
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }
}
