package com.example.lottery.controller;

import com.example.lottery.common.ApiResult;
import com.example.lottery.model.UnPrizePeopleDetail;
import com.example.lottery.service.UnPrizePeopleService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 奖品员工关联 REST 接口（un_prize_people 表）：小程序端查询自己的参与票号与中奖记录（参数走 body），
 * 管理端按活动查分配/中奖记录（同构 UnActivityPeopleController 的 /activity/{code}，路径变量传参）。
 * 写侧（票号分配）无独立接口，由 PrizeController 的"构建抽奖人数"触发（PrizeNumberService 编排）。
 */
@RestController
@RequestMapping("/api/admin/unPrizePeople")
@RequiredArgsConstructor
public class UnPrizePeopleController {

    private final UnPrizePeopleService unPrizePeopleService;

    /**
     * 查自己的参与票号（进行中）：小程序传登录态 openId → 反查人员 → 联表查 un_prize_people + prize。
     * 返回 UnPrizePeopleDetail（分配行 + prizeName/prizeNum/prizeEnable 奖品信息），
     * 过滤：仅启用、自己未中奖（WinNumber 为空）且所属奖品未抽完的行——多轮开奖下票号持续有效，
     * 每轮开奖后可继续参与；中奖的行与已结束奖项（含"已开奖未中奖"）的行不在此返回，走 /my/history。
     * prizeNum 为该奖项剩余份数（每开一轮减 1），prizeEnable 正常数据下恒为 true（false 的行已归 /my/history）。
     * 一次可能多行（同一人在每个奖项下各一行），行内 prizeNumber 为 || 分隔的票号串，前端自行 split 展示。
     * openId 未绑定人员时返回失败（提示先签到绑定）。
     */
    @PostMapping("/my")
    public ApiResult<List<UnPrizePeopleDetail>> my(@RequestBody Map<String, String> req) {
        String openId = (req == null) ? null : req.get("openid");   // 参数名 openid，与 checkSign/signByToken 一致
        if (openId == null || openId.isEmpty()) {
            return ApiResult.fail("openId 不能为空");
        }
        try {
            return ApiResult.ok(unPrizePeopleService.listByOpenId(openId));
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /**
     * 查自己的参与记录（历史侧，已定局的行）：/my 只返回进行中的票号，本接口返回
     * ①中奖行（含多轮开奖中途已开出的中奖，winNumber/winRound 标识第几轮中的）
     * ②已结束奖项里自己未中奖的行（prizeEnable=false，前端标"已开奖未中奖"）。
     * 掉线错过 PRIZE_WIN 推送的用户在此兜底查询开奖结果；同一奖项多轮中奖返回多行（winRound 区分），
     * 按最近动态倒序（中奖时间/标记未中奖时间）。前端按 winNumber 是否为 null 区分中/未中展示。
     * openId 未绑定人员时返回失败（提示先签到绑定）。
     */
    @PostMapping("/my/history")
    public ApiResult<List<UnPrizePeopleDetail>> myHistory(@RequestBody Map<String, String> req) {
        String openId = (req == null) ? null : req.get("openid");   // 参数名 openid，与 /my 一致
        if (openId == null || openId.isEmpty()) {
            return ApiResult.fail("openId 不能为空");
        }
        try {
            return ApiResult.ok(unPrizePeopleService.listHistoryByOpenId(openId));
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /**
     * 按活动查票号分配/中奖记录（管理端"人员配置"抽屉用，同构 UnActivityPeopleController 的 /activity/{code}）：
     * 联表查 un_prize_people + prize，分配行与中奖行都返回（不过滤行状态），消费方按字段自辨——
     * 前端只取 winNumber 非 null 的中奖行，按 peopleCode 把中奖奖项（prizeName）标记到成员列表
     * （中奖后人员跨活动禁用不再参与后续抽奖，见 PrizeApi.md 接口 9 的「中奖者跨活动禁用」）；
     * 中奖行的行级 enable=false 属正常（中奖行退出后续轮次号码池），不要据此过滤；
     * 同一人可能多行（每个奖项各一行）；无记录返回空数组 [] 不算错误。
     */
    @PostMapping("/activity/{code}")
    public ApiResult<List<UnPrizePeopleDetail>> byActivity(@PathVariable String code) {
        return ApiResult.ok(unPrizePeopleService.listByActivity(code));
    }
}
