package com.example.lottery.controller;

import com.example.lottery.common.ApiResult;
import com.example.lottery.model.UnActivityProblem;
import com.example.lottery.model.UnPeopleProblemResult;
import com.example.lottery.service.ActivityService;
import com.example.lottery.service.ProblemPushState;
import com.example.lottery.service.UnActivityProblemService;
import com.example.lottery.service.UnPeopleProblemResultService;
import com.example.lottery.websocket.WebSocketSessionRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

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
    private final ActivityService activityService;
    private final UnPeopleProblemResultService unPeopleProblemResultService;
    private final WebSocketSessionRegistry webSocketSessionRegistry;
    private final ProblemPushState problemPushState;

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

    /** 更新问题（仅覆盖请求里传了的字段，AddTime 不允许改；enable 置 false = 关闭本题，统计得票并落库，重复触发幂等重算） */
    @PostMapping("/{id}/update")
    public ApiResult<UnActivityProblem> update(@PathVariable Long id, @RequestBody UnActivityProblem patch) {
        if (patch.getProblemNo() != null && patch.getProblemNo() < 0) {
            return ApiResult.fail("问题顺序不能为负数");
        }
        if (patch.getProblemNum() != null && patch.getProblemNum() < 0) {
            return ApiResult.fail("问题答案数量不能为负数");
        }
        try {
            // 先 update 落定状态再统计：update 失败（编码冲突等）不会误存结果
            UnActivityProblem updated = unActivityProblemService.update(id, patch);
            // 题目被禁用 = 关闭本题：按题统计得票并落库（Boolean.FALSE.equals 判空，部分更新不传 enable 不误触）
            if (Boolean.FALSE.equals(updated.getEnable())) {
                List<UnPeopleProblemResult> rows = unPeopleProblemResultService.calcAndSaveByProblem(updated.getProblemCode());
                // 落库后把个人得票经 WebSocket 定向推给在线成员，小程序端无需主动查询（离线者 REST 兜底）
                unPeopleProblemResultService.pushResultToOnlineUsers(updated.getProblemCode(), rows);
            }
            return ApiResult.ok(updated);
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

    /** 关闭问卷：把当前时间写入该问卷所属活动（activity 表）的 EndTime，随后统计各题得票并预览返回（暂未落库） */
    @PostMapping("/close/{code}")
    public ApiResult<List<UnPeopleProblemResult>> closeProblem(@PathVariable String code) {
        try {
            activityService.closeByCode(code);
            // 问卷已关闭：清掉"当前题"，此后新连接用户不再收到答题补发
            problemPushState.clearIfActivity(code);
            //开始计算当前提交的票数
            return ApiResult.ok(unPeopleProblemResultService.calcVotes(code));
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 推送当前问卷题：广播 PROBLEM_START 给所有在线用户，并记录为"当前题"（之后才连接的用户自动补发，重复调用即手动重推） */
    @PostMapping("/push/problem")
    public ApiResult<UnActivityProblem> pushProblem(@RequestBody UnActivityProblem problem) {
        if (problem.getProblemCode() == null || problem.getProblemCode().isEmpty()) {
            return ApiResult.fail("问题编码不能为空");
        }
        // 不直接用前端传的字段广播：前端对象可能是改题前的旧数据，回库反查拿权威数据（problemCode 有唯一索引，代价小）
        UnActivityProblem target;
        try {
            target = unActivityProblemService.getByCode(problem.getProblemCode());
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
        // record 同时完成"记忆当前题"与"生成广播消息"，补发（见 LotteryWebSocketHandler）用同一份 payload
        webSocketSessionRegistry.broadcast(problemPushState.record(target));
        return ApiResult.ok(target);
    }

    /**
     * 查自己的个人得票结果（小程序端）：进入结果页时主动调用，传登录态 openId + 问题编码，
     * 后端反查人员返回本人本题各名次得票（优先落库、未落库实时算，0 票也返回全 0）。
     * 个人结果的获取以本查询为准（进页即查/下拉刷新），题目关闭后的 PROBLEM_RESULT 推送仅是在线即时提示，不依赖。
     */
    @PostMapping("/result/my")
    public ApiResult<Map<String, Object>> myResult(@RequestBody Map<String, String> req) {
        String openId = (req == null) ? null : req.get("openid");   // 参数名 openid，与 /my、checkSign 一致
        String problemCode = (req == null) ? null : req.get("problemCode");
        if (openId == null || openId.isEmpty()) {
            return ApiResult.fail("openId 不能为空");
        }
        if (problemCode == null || problemCode.isEmpty()) {
            return ApiResult.fail("问题编码不能为空");
        }
        try {
            return ApiResult.ok(unPeopleProblemResultService.peopleVotesByOpenId(problemCode, openId));
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }
}
