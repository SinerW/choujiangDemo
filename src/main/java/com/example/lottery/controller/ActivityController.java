package com.example.lottery.controller;

import com.example.lottery.common.ApiResult;
import com.example.lottery.model.Activity;
import com.example.lottery.service.ActivityService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 活动管理 REST 接口（activity 表 CRUD）。
 * 安全约定：统一用 POST（参数不进 URL、PUT/DELETE 不经过网关/安全设备拦截），
 * 动作靠路径后缀区分：/list /{id} /code/{code} /{id}/update /{id}/delete。
 * 鉴权约定同 PrizeController：管理端暂不校验（内网/开发期假定可信）。
 */
@RestController
@RequestMapping("/api/admin/activity")
@RequiredArgsConstructor
public class ActivityController {

    private final ActivityService activityService;

    /** 新增活动（编码不传自动生成，启用状态不传默认启用） */
    @PostMapping
    public ApiResult<Activity> create(@RequestBody Activity activity) {
        if (activity.getActivityName() == null || activity.getActivityName().isEmpty()) {
            return ApiResult.fail("活动名称不能为空");
        }
        try {
            return ApiResult.ok(activityService.create(activity));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 活动列表：可按启用状态过滤，不传 enable 查全部；抽奖活动(ActivityType=2)附带绑定的奖品列表 prizes */
    @PostMapping("/list")
    public ApiResult<List<Activity>> list(@RequestParam(required = false) String enable) {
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
        List<Activity> list = (enableFilter == null) ? activityService.listAll()
                : activityService.listByEnable(enableFilter,null);
        activityService.fillPrizes(list);   // 抽奖活动反查 prize 填充 prizes，其余类型保持 null
        return ApiResult.ok(list);
    }

    /** 活动详情 */
    @PostMapping("/{id}")
    public ApiResult<Activity> detail(@PathVariable Long id) {
        try {
            return ApiResult.ok(activityService.getById(id));
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 按活动编码查（走 idx_1 索引） */
    @PostMapping("/code/{code}")
    public ApiResult<Activity> byCode(@PathVariable String code) {
        try {
            return ApiResult.ok(activityService.getByCode(code));
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 更新活动（仅覆盖请求里传了的字段，时间窗口由 Service 合并后校验） */
    @PostMapping("/{id}/update")
    public ApiResult<Activity> update(@PathVariable Long id, @RequestBody Activity patch) {
        try {
            return ApiResult.ok(activityService.update(id, patch));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 删除活动 */
    @PostMapping("/{id}/delete")
    public ApiResult<Void> delete(@PathVariable Long id) {
        try {
            activityService.delete(id);
            return ApiResult.ok();
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }
}
