package com.example.lottery.service;

import com.example.lottery.mapper.UnPrizePeopleMapper;
import com.example.lottery.model.People;
import com.example.lottery.model.UnPrizePeopleDetail;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 奖品员工关联服务（un_prize_people 表，查询侧）。
 * 分工：写侧（票号分配的先清后插）由 PrizeNumberService 编排、直接走 mapper；
 *       本服务承载查询侧——小程序凭登录态 openId 反查自己的参与票号，管理端按活动查分配/中奖记录。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UnPrizePeopleService {

    private final UnPrizePeopleMapper unPrizePeopleMapper;
    private final PeopleService peopleService;

    /**
     * 按员工编码查自己的参与票号（联表带奖品信息，一人可能多行：每个奖项一行），查不到返回空列表。
     * 过滤见 UnPrizePeopleMapper.selectByPeopleCode：仅启用且自己未中奖的分配行。
     */
    public List<UnPrizePeopleDetail> listByPeopleCode(String peopleCode) {
        return unPrizePeopleMapper.selectByPeopleCode(peopleCode);
    }

    /**
     * 按 openId 查自己的票号分配（小程序登录态换票号，返回联表奖品信息的 Detail）：
     * openId 未绑定人员时抛业务异常（与签到校验"未绑定属正常"的静默场景不同，
     * 这里用户明确要查自己的票号，查不到身份应明确报错让前端提示先签到绑定）。
     */
    public List<UnPrizePeopleDetail> listByOpenId(String openId) {
        People people = peopleService.getByOpenId(openId);   // 未绑定抛 IllegalArgumentException
        return listByPeopleCode(people.getPeopleCode());
    }

    /**
     * 按员工编码查自己的参与记录（/my/history，已定局的行）：中奖行 + 已结束奖项的未中奖行。
     * 与 listByPeopleCode（进行中票号）互斥互补：掉线错过 PRIZE_WIN 推送的用户在此兜底查询开奖结果。
     */
    public List<UnPrizePeopleDetail> listHistoryByPeopleCode(String peopleCode) {
        return unPrizePeopleMapper.selectHistoryByPeopleCode(peopleCode);
    }

    /** 按 openId 查自己的参与记录，openId 未绑定人员时抛业务异常（同 listByOpenId 口径） */
    public List<UnPrizePeopleDetail> listHistoryByOpenId(String openId) {
        People people = peopleService.getByOpenId(openId);   // 未绑定抛 IllegalArgumentException
        return listHistoryByPeopleCode(people.getPeopleCode());
    }

    /**
     * 按活动编码查票号分配/中奖记录（管理端"人员配置"抽屉用）：分配行与中奖行都返回，
     * 消费方按 winNumber 是否为 null 区分（只取中奖行把中奖奖项标记到成员列表），查不到返回空列表。
     */
    public List<UnPrizePeopleDetail> listByActivity(String activityCode) {
        return unPrizePeopleMapper.selectByActivity(activityCode);
    }
}
