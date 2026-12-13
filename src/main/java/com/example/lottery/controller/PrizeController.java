package com.example.lottery.controller;

import com.example.lottery.common.ApiResult;
import com.example.lottery.model.Prize;
import com.example.lottery.service.PrizeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 奖品管理 REST 接口（prize 表 CRUD）。
 * 安全约定：统一用 POST（参数不进 URL、PUT/DELETE 不经过网关/安全设备拦截），
 * 动作靠路径后缀区分：/list /{id} /code/{code} /{id}/update /{id}/delete。
 * 鉴权约定同 PeopleController：管理端暂不校验（内网/开发期假定可信）。
 */
@RestController
@RequestMapping("/api/admin/prize")
@RequiredArgsConstructor
public class PrizeController {

    private final PrizeService prizeService;

    /** 新增奖品（编码不传自动生成，启用状态不传默认启用） */
    @PostMapping
    public ApiResult<Prize> create(@RequestBody Prize prize) {
        if (prize.getPrizeName() == null || prize.getPrizeName().isEmpty()) {
            return ApiResult.fail("奖品名称不能为空");
        }
        if (prize.getPrizeNum() != null && prize.getPrizeNum() < 0) {
            return ApiResult.fail("奖品数量不能为负数");
        }
        try {
            return ApiResult.ok(prizeService.create(prize));
        } catch (IllegalStateException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 奖品列表：可按启用状态过滤，不传 enable 查全部 */
    @PostMapping("/list")
    public ApiResult<List<Prize>> list(@RequestParam(required = false) String enable) {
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
        List<Prize> list = (enableFilter == null) ? prizeService.listAll()
                : prizeService.listByEnable(enableFilter);
        return ApiResult.ok(list);
    }

    /** 奖品详情 */
    @PostMapping("/{id}")
    public ApiResult<Prize> detail(@PathVariable Long id) {
        try {
            return ApiResult.ok(prizeService.getById(id));
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 按奖品编码查（走 idx_1 索引） */
    @PostMapping("/code/{code}")
    public ApiResult<Prize> byCode(@PathVariable String code) {
        try {
            return ApiResult.ok(prizeService.getByCode(code));
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 更新奖品（仅覆盖请求里传了的字段，AddTime 不允许改） */
    @PostMapping("/{id}/update")
    public ApiResult<Prize> update(@PathVariable Long id, @RequestBody Prize patch) {
        if (patch.getPrizeNum() != null && patch.getPrizeNum() < 0) {
            return ApiResult.fail("奖品数量不能为负数");
        }
        try {
            return ApiResult.ok(prizeService.update(id, patch));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 删除奖品 */
    @PostMapping("/{id}/delete")
    public ApiResult<Void> delete(@PathVariable Long id) {
        try {
            prizeService.delete(id);
            return ApiResult.ok();
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }
}
