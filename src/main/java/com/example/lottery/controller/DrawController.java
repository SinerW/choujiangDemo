package com.example.lottery.controller;

import com.example.lottery.common.ApiResult;
import com.example.lottery.model.Award;
import com.example.lottery.model.RoundState;
import com.example.lottery.service.AwardService;
import com.example.lottery.service.DrawService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 管理端 REST 接口。
 * 【占位实现】管理端自身未做鉴权（内网/开发期假定可信），
 * 生产上补一个 Spring Security 或网关层校验，见 README 扩展点。
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class DrawController {

    private final AwardService awardService;
    private final DrawService drawService;
    private final com.example.lottery.websocket.WebSocketSessionRegistry sessionRegistry;

    /** 创建奖项 */
    @PostMapping("/award")
    public ApiResult<Award> create(@RequestBody Award award) {
        if (award.getName() == null || award.getName().isEmpty()) {
            return ApiResult.fail("奖项名称不能为空");
        }
        return ApiResult.ok(awardService.create(award));
    }

    /** 奖项列表 */
    @GetMapping("/award")
    public ApiResult<List<Award>> list() {
        return ApiResult.ok(awardService.list());
    }

    /** 删除奖项 */
    @DeleteMapping("/award/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        awardService.delete(id);
        return ApiResult.ok();
    }

    /** 开启本轮：给在线用户分配号码并实时推送 */
    @PostMapping("/award/{id}/round/start")
    public ApiResult<RoundState> startRound(@PathVariable Long id) {
        try {
            return ApiResult.ok(awardService.startRound(id));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 查看当前轮号码分配结果（号码 -> 归属人核对表） */
    @GetMapping("/award/{id}/round")
    public ApiResult<RoundState> round(@PathVariable Long id) {
        try {
            return ApiResult.ok(awardService.getRound(id));
        } catch (IllegalStateException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 抽奖：随机抽号 + 全员广播 */
    @PostMapping("/award/{id}/draw")
    public ApiResult<Map<String, Object>> draw(@PathVariable Long id) {
        try {
            return ApiResult.ok(drawService.draw(id));
        } catch (IllegalStateException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 当前在线人数（管理端大屏展示用） */
    @GetMapping("/online")
    public ApiResult<Integer> online() {
        return ApiResult.ok(sessionRegistry.onlineCount());
    }
}
