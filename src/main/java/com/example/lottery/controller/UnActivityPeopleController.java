package com.example.lottery.controller;

import com.example.lottery.common.ApiResult;
import com.example.lottery.model.Activity;
import com.example.lottery.model.UnActivityPeople;
import com.example.lottery.service.ActivityService;
import com.example.lottery.service.SignTokenService;
import com.example.lottery.service.UnActivityPeopleService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 活动人员关联 REST 接口（un_activity_people 表 CRUD + 签到）。
 * 安全约定：统一用 POST（参数不进 URL、PUT/DELETE 不经过网关/安全设备拦截），
 * 动作靠路径后缀区分：/list /activity/{code} /people/{code} /un/{unCode} /{id} /{id}/update /{id}/sign /{id}/delete
 *                   /sign/qrcode（生成签到 token） /sign/byToken（扫码核销签到） /checkSign（校验是否已签到）。
 * 鉴权约定同 PrizeController：管理端暂不校验（内网/开发期假定可信）。
 */
@RestController
@RequestMapping("/api/admin/unActivityPeople")
@RequiredArgsConstructor
public class UnActivityPeopleController {

    private final UnActivityPeopleService unActivityPeopleService;
    private final ActivityService activityService;
    private final SignTokenService signTokenService;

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

    /** 按活动编码查参与人列表（关联表最常用查询）；sign 可选：true 已签到 / false 未签到；enable 可选：true 启用 / false 禁用；均不传查全部 */
    @PostMapping("/activity/{code}")
    public ApiResult<List<UnActivityPeople>> byActivity(@PathVariable String code,
                                                        @RequestParam(required = false) String sign,
                                                        @RequestParam(required = false) String enable) {
        Boolean signFilter = null;
        if (sign != null) {
            if ("true".equalsIgnoreCase(sign)) {
                signFilter = Boolean.TRUE;
            } else if ("false".equalsIgnoreCase(sign)) {
                signFilter = Boolean.FALSE;
            } else {
                return ApiResult.fail("sign 参数需为 true/false");
            }
        }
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
        return ApiResult.ok(unActivityPeopleService.listByActivity(code, signFilter, enableFilter));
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

    // ---------- 扫码签到 ----------

    /**
     * 生成签到 token（前端拿 token 自行渲染二维码，后端不产图；一人一码，重复生成旧码作废）。
     * token 3 分钟有效，过期/已核销需重新生成。
     */
    @PostMapping("/sign/qrcode")
    public ApiResult<Map<String, Object>> signQrcode(@RequestBody UnActivityPeople req) {
        if (req.getActivityCode() == null || req.getActivityCode().isEmpty()) {
            return ApiResult.fail("活动编码不能为空");
        }
        if (req.getPeopleCode() == null || req.getPeopleCode().isEmpty()) {
            return ApiResult.fail("员工编码不能为空");
        }
        try {
            // 先确认关联存在，避免签出一张注定核销不了的码
            unActivityPeopleService.getByActivityAndPeople(req.getActivityCode(), req.getPeopleCode());
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
        String token = signTokenService.issue(req.getActivityCode(), req.getPeopleCode());
        Map<String, Object> data = new HashMap<>();
        data.put("token", token);
        data.put("expireSeconds", SignTokenService.getExpireSeconds());
        return ApiResult.ok(data);
    }

    /** 扫码签到：凭 token 完成签到，并把扫码人微信 openId 绑定到人员（token 一次性，核销后即焚；无效/过期统一提示重新生成） */
    @PostMapping("/sign/byToken")
    public ApiResult<UnActivityPeople> signByToken(@RequestBody Map<String, String> req) {
        String token = (req == null) ? null : req.get("token");
        if (token == null || token.isEmpty()) {
            return ApiResult.fail("token 不能为空");
        }
        String openId = (req == null) ? null : req.get("openid");
        if (openId == null || openId.isEmpty()) {
            return ApiResult.fail("openId 不能为空");
        }
        Optional<SignTokenService.SignTokenPayload> payload = signTokenService.consume(token);
        if (!payload.isPresent()) {
            return ApiResult.fail("签到码无效或已过期，请重新生成");
        }
        try {
            return ApiResult.ok(unActivityPeopleService.signByToken(
                    payload.get().getActivityCode(), payload.get().getPeopleCode(), openId));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /**
     * 校验是否已签到：判断"当前微信用户(openId)"在当前进行中的活动里是否已签到（前端扫码页静默调用）。
     * 长期有效查询，不依赖 3 分钟寿命的签到 token；"进行中的活动"由 ActivityService.listRunning 推导
     * （启用中 + 当前时间在 BeginTime/EndTime 窗口内），必须恰好一个，0 个/多个无法唯一定位返回失败。
     * 微信未绑定人员 / 人员不在该活动，均视为未签到（signed=false），不算错误。
     */
    @PostMapping("/checkSign")
    public ApiResult<Map<String, Object>> checkSign(@RequestBody Map<String, String> req) {
        String openId = (req == null) ? null : req.get("openid");
        if (openId == null || openId.isEmpty()) {
            return ApiResult.fail("openId 不能为空");
        }
        List<Activity> running = activityService.listRunning(0);
        if (running.isEmpty()) {
            return ApiResult.fail("当前没有进行中的活动");
        }
        if (running.size() > 1) {
            return ApiResult.fail("当前有多个进行中的活动，无法定位签到活动");
        }
        UnActivityPeople record = unActivityPeopleService.getByActivityAndOpenId(
                running.get(0).getActivityCode(), openId);
        boolean signed = record != null && Boolean.TRUE.equals(record.getSign());
        Map<String, Object> data = new HashMap<>();
        data.put("signed", signed);
        data.put("activityCode", running.get(0).getActivityCode());
        data.put("peopleCode", record == null ? null : record.getPeopleCode());
        return ApiResult.ok(data);
    }
}
