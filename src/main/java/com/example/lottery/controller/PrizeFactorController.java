package com.example.lottery.controller;

import com.example.lottery.common.ApiResult;
import com.example.lottery.model.PrizeFactor;
import com.example.lottery.service.PrizeFactorService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 抽奖因子管理 REST 接口（prize_factor 表 CRUD）。
 * 安全约定：统一用 POST（参数不进 URL、PUT/DELETE 不经过网关/安全设备拦截），
 * 动作靠路径后缀区分：/list /prize/{code} /code/{code} /{id} /{id}/update /{id}/delete。
 * 鉴权约定同 PrizeController：管理端暂不校验（内网/开发期假定可信）。
 */
@RestController
@RequestMapping("/api/admin/prizeFactor")
@RequiredArgsConstructor
public class PrizeFactorController {

    private final PrizeFactorService prizeFactorService;

    /** 新增抽奖因子（关联奖品必须存在；因子编码不传自动生成，启用状态不传默认启用） */
    @PostMapping
    public ApiResult<PrizeFactor> create(@RequestBody PrizeFactor factor) {
        if (factor.getFactorName() == null || factor.getFactorName().isEmpty()) {
            return ApiResult.fail("因子名称不能为空");
        }
        if (factor.getFactorType() != null && factor.getFactorType() != 0 && factor.getFactorType() != 1) {
            return ApiResult.fail("因子类型需为 0（时间类型）或 1（数字类型）");
        }
        String contentError = validateContent(factor.getFactorContent());
        if (contentError != null) {
            return ApiResult.fail(contentError);
        }
        try {
            return ApiResult.ok(prizeFactorService.create(factor));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 因子列表：可按启用状态过滤，不传 enable 查全部 */
    @PostMapping("/list")
    public ApiResult<List<PrizeFactor>> list(@RequestParam(required = false) String enable) {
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
        List<PrizeFactor> list = (enableFilter == null) ? prizeFactorService.listAll()
                : prizeFactorService.listByEnable(enableFilter);
        return ApiResult.ok(list);
    }

    /** 按奖品编码查因子列表（奖项配置因子页拉取用） */
    @PostMapping("/prize/{code}")
    public ApiResult<List<PrizeFactor>> byPrize(@PathVariable String code) {
        return ApiResult.ok(prizeFactorService.listByPrize(code));
    }

    /** 按因子编码查 */
    @PostMapping("/code/{code}")
    public ApiResult<PrizeFactor> byCode(@PathVariable String code) {
        try {
            return ApiResult.ok(prizeFactorService.getByCode(code));
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 因子详情 */
    @PostMapping("/{id}")
    public ApiResult<PrizeFactor> detail(@PathVariable Long id) {
        try {
            return ApiResult.ok(prizeFactorService.getById(id));
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 更新因子（仅覆盖请求里传了的字段；PrizeCode 关联键不支持换绑，换绑走删除+重新创建） */
    @PostMapping("/{id}/update")
    public ApiResult<PrizeFactor> update(@PathVariable Long id, @RequestBody PrizeFactor patch) {
        if (patch.getFactorType() != null && patch.getFactorType() != 0 && patch.getFactorType() != 1) {
            return ApiResult.fail("因子类型需为 0（时间类型）或 1（数字类型）");
        }
        String contentError = validateContent(patch.getFactorContent());
        if (contentError != null) {
            return ApiResult.fail(contentError);
        }
        try {
            return ApiResult.ok(prizeFactorService.update(id, patch));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 删除因子 */
    @PostMapping("/{id}/delete")
    public ApiResult<Void> delete(@PathVariable Long id) {
        try {
            prizeFactorService.delete(id);
            return ApiResult.ok();
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 因子占比格式校验：|| 分割、每段非空（段语义随因子类型而定：0 时间 / 1 数字，此处不做数值校验） */
    private String validateContent(String content) {
        if (content == null) {
            return null;   // 可空：未传表示暂不配置占比
        }
        for (String segment : content.split("\\|\\|")) {
            if (segment.trim().isEmpty()) {
                return "因子占比格式错误：|| 分割的每段不能为空";
            }
        }
        return null;
    }
}
