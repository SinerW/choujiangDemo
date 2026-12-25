package com.example.lottery.controller;

import com.example.lottery.common.ActivityBoundException;
import com.example.lottery.common.ApiResult;
import com.example.lottery.model.Prize;
import com.example.lottery.service.PrizeNumberService;
import com.example.lottery.service.PrizeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 奖品管理 REST 接口（prize 表 CRUD + 绑定活动 + 抽奖人数构建）。
 * 安全约定：统一用 POST（参数不进 URL、PUT/DELETE 不经过网关/安全设备拦截），
 * 动作靠路径后缀区分：/list /{id} /code/{code} /{id}/update /{id}/delete /bind /build/prizeNumber /begin/prize。
 * 鉴权约定同 PeopleController：管理端暂不校验（内网/开发期假定可信）。
 */
@RestController
@RequestMapping("/api/admin/prize")
@RequiredArgsConstructor
public class PrizeController {

    private final PrizeService prizeService;
    /** 抽奖人数构建（计票编排逻辑在 PrizeNumberService：PrizeService 不能注入 PrizeFactorService，会成环） */
    private final PrizeNumberService prizeNumberService;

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

    /**
     * 绑定活动：把 activityCode 写到 prizeCode 对应奖品上。
     * 成功返回 {prize, activity}；冲突（奖品已绑定其他活动）时 code=1，
     * data 里带已绑定活动信息（区别于普通失败 data=null），前端直接展示占用方。
     */
    @PostMapping("/bind")
    public ApiResult<Object> bind(@RequestParam String activityCode, @RequestParam String prizeCode) {
        if (activityCode == null || activityCode.isEmpty()) {
            return ApiResult.fail("活动编码不能为空");
        }
        if (prizeCode == null || prizeCode.isEmpty()) {
            return ApiResult.fail("奖品编码不能为空");
        }
        try {
            return ApiResult.ok(prizeService.bindActivity(prizeCode, activityCode));
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        } catch (ActivityBoundException e) {
            Map<String, Object> data = new HashMap<>();
            data.put("activity", e.getActivity());
            return new ApiResult<>(1, e.getMessage(), data);
        }
    }

    /**
     * 构建抽奖人数（进行中）：按奖项因子算活动人员票数（编排与计票逻辑见 PrizeNumberService）。
     * 返回 {prize, factors, people, peopleVotes}，peopleVotes 为 peopleCode -> 票数。
     * 防呆：奖品必须已绑定活动，且与传入 activityCode 一致（防前端传错编号算错数）。
     */
    @PostMapping("/build/prizeNumber")
    public ApiResult<Object> buildPrizeNumber(@RequestParam String activityCode, @RequestParam String prizeCode) {
        if (activityCode == null || activityCode.isEmpty()) {
            return ApiResult.fail("活动编码不能为空");
        }
        if (prizeCode == null || prizeCode.isEmpty()) {
            return ApiResult.fail("奖品编码不能为空");
        }
        try {
            return ApiResult.ok(prizeNumberService.buildPrizeNumber(activityCode, prizeCode));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResult.fail(e.getMessage());   // IllegalStateException：同奖品与开奖/另一次构建互斥冲突
        }
    }

    /**
     * 开奖（一次调用抽完整个奖项的份数）：按奖品把启用分配记录（un_prize_people.Enable=true）的票号合并为号码池，
     * 份数有多少逐轮抽多少，每轮服务端随机滚动 3 秒定中奖票号；中奖行即轮置 Enable=false 整行退出号码池
     *（中过的人名下全部票号不再参与后续轮次）；每轮占用一份份数（prize.PrizeNum-1，减到 0 自动禁用奖品）
     * 并跨活动禁用，PRIZE_WIN 推送（一条报文一个中奖者）在全部轮次开出后统一执行，收尾批量标记未中奖。
     * 注意：接口同步阻塞约 3 秒×份数（滚动期），前端请求超时请按份数设置（3秒×份数+5 秒以上）；
     * 同奖品"构建/开奖"互斥，冲突调用直接失败（msg 该奖品正在分配或开奖中，请稍候）；
     * PrizeNum<=0 或参与票号已抽干时直接失败（msg 该奖项已抽完 / 该奖项参与票号已抽完），
     * 参与人数少于份数时不报错、抽到没人可抽提前收场（返回值 prizeNum>0 即此情形）；
     * 中奖信息在返回值 winners 列表里（number/peopleCode/peopleName/round），大屏展示用返回值，员工小程序端收 WS 推送。
     */
    @PostMapping("/begin/prize")
    public ApiResult<Object> beginPrize(@RequestParam String prizeCode) {
        if (prizeCode == null || prizeCode.isEmpty()) {
            return ApiResult.fail("奖品编码不能为空");
        }
        try {
            return ApiResult.ok(prizeNumberService.beginPrize(prizeCode));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResult.fail(e.getMessage());
        }
    }


}
