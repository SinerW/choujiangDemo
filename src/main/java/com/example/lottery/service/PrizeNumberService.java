package com.example.lottery.service;

import com.example.lottery.common.Message;
import com.example.lottery.common.MessageType;
import com.example.lottery.mapper.UnPeopleProblemResultMapper;
import com.example.lottery.mapper.UnPrizePeopleMapper;
import com.example.lottery.model.People;
import com.example.lottery.model.Prize;
import com.example.lottery.model.PrizeFactor;
import com.example.lottery.model.UnActivityPeople;
import com.example.lottery.model.UnPeopleProblemResult;
import com.example.lottery.model.UnPrizePeople;
import com.example.lottery.websocket.WebSocketSessionRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 抽奖人数构建与开奖服务：按奖项因子（prize_factor）给活动人员（un_activity_people）算票数，
 * 随机分配票号落库 un_prize_people 并逐人 WS 推送；开奖时滚动号码池 3 秒定中奖票号，
 * 占用一份份数（prize.PrizeNum-1，抽完自动禁用）、回填中奖（含轮次，中奖行退出号码池）、
 * 批量标记未中奖并推送中奖员工（PRIZE_WIN）/未中奖员工（PRIZE_NOT_WIN）、中奖者跨活动禁用（不能再参与别的抽奖）。
 * 同一奖项份数>1 时一次调用内逐轮抽完（中奖行即轮退出号码池），直到份数归零。
 * 输出 {prize, factors, people, peopleVotes}，peopleVotes 为 peopleCode -> 票数（抽奖加权用）。
 * 独立成 service 的原因：需编排 PrizeService/PrizeFactorService/UnActivityPeopleService 三方数据，
 * PrizeService 不能注入 PrizeFactorService（PrizeFactorService 已依赖 PrizeService，成环），
 * 逻辑内联 controller 又太臃肿。
 * 业务异常抛 IllegalArgumentException，由 controller 统一转 ApiResult.fail。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PrizeNumberService {

    /** 每人初始票数 */
    private static final int BASE_VOTES = 20;

    private static final int MAX_VOTES = 40;

    /** 开奖滚动时长（毫秒）：滚动期号码随机跳变，时间到停下的号码即中奖票号 */
    private static final long ROLL_MILLIS = 3000;

    /** 开奖滚动跳变间隔（毫秒）：50ms 一次共约 60 跳，视觉上够滚动感且不空耗 CPU */
    private static final long ROLL_INTERVAL_MILLIS = 50;

    /** START 因子档位数：超3年/3年内/1年内/6个月内/3个月内 */
    private static final int START_GRADES = 5;

    private final PrizeService prizeService;
    private final PrizeFactorService prizeFactorService;
    private final UnActivityPeopleService unActivityPeopleService;
    private final PeopleService peopleService;
    /** ALL 因子取问卷得票榜（un_people_problem_result 按活动查行）直接走 mapper：service 层无现成活动级胜者方法 */
    private final UnPeopleProblemResultMapper unPeopleProblemResultMapper;
    /** 票号分配落库直接走 mapper：分配是本服务私有的编排动作（同 unPeopleProblemResultMapper 直接注入的先例）；小程序查询入口在 UnPrizePeopleService */
    private final UnPrizePeopleMapper unPrizePeopleMapper;
    /** WS 会话注册表：按 openid 定向推送票号 */
    private final WebSocketSessionRegistry sessionRegistry;
    /** 票号洗牌用 SecureRandom，避免普通 Random 低序号偏差被质疑（与 DrawService 同一考虑） */
    private final SecureRandom secureRandom = new SecureRandom();

    /** 正在分配/开奖的奖品编码集合：同奖品互斥——构建的先删后插与开奖的滚动回填不能交错
     *（交错后果：中奖回填落在已删除的行上静默丢失、两次构建交叉写入）；开奖滚动窗口（约3秒×份数）内重复点击直接拒绝，防止开出两个中奖号码 */
    private final Set<String> busyPrizes = ConcurrentHashMap.newKeySet();

    /**
     * 构建抽奖人数：奖品必须已绑定活动且与传入 activityCode 一致（防前端传错编号算错数）。
     * 计票：每人初始 BASE_VOTES 票，逐因子累加——START 入职时间分档 / ALL 来源活动得票总榜胜者 / PEOPLE 个人得票×系数。
     * ALL/PEOPLE 的数据源是来源活动的落库结果（un_people_problem_result），投票进行中不落库，故要求来源问卷先关闭统计。
     * 多轮开奖：已中奖的人不参与重新发号（历史中奖行保留），号码池按未中奖人员票数总和构建。
     */
    public Map<String, Object> buildPrizeNumber(String activityCode, String prizeCode) {
        Prize prize = prizeService.getByCode(prizeCode);
        if (prize.getActivityCode() == null) {
            throw new IllegalArgumentException("奖品未绑定活动，请先绑定活动");
        }
        if (!prize.getActivityCode().equals(activityCode)) {
            throw new IllegalArgumentException("奖品未绑定该活动: " + activityCode);
        }
        List<PrizeFactor> factors = prizeFactorService.listByPrize(prizeCode);
        List<UnActivityPeople> people = unActivityPeopleService.listByActivity(activityCode, null, Boolean.TRUE);   // sign=null 不限签到状态；enable=true 禁用人员不参与抽奖发号
        Map<String, Integer> peopleVotes = new HashMap<>();   // 票数出口：peopleCode -> votes
        for (UnActivityPeople temp : people) {
            int votes = BASE_VOTES;
            String peopleCode = temp.getPeopleCode();
            for (PrizeFactor factor : factors) {
                String business = factor.getFactorBusiness();
                if (business == null) {
                    continue;   // 因子未配置业务类型（列默认 NULL），不参与计票
                }
                // ALL/PEOPLE 因子的取数来源：因子来源活动编码（问题票数查 un_people_problem_result 用）
                String problemActivityCode = factor.getFormActivityCode();
                switch (business) {
                    case "START":      // 入职时间
                        votes += startVotes(peopleCode, factor);
                        break;
                    case "All":        // 总票数
                        votes += allVotes(peopleCode, problemActivityCode, factor);
                        break;
                    case "PEOPLE":     // 个人得票数
                        votes += personalVotes(peopleCode, problemActivityCode, factor);
                        break;
                    default: //如果没有选项就不处理
                        break;
                }
            }
            if(votes>MAX_VOTES){
                votes = MAX_VOTES;
            }
            peopleVotes.put(peopleCode, votes);
        }
        // 多轮开奖：收集已中奖人员（历史中奖行），重建时只给未中奖者重新发号
        Set<String> winners = new HashSet<>();
        for (UnPrizePeople row : unPrizePeopleMapper.selectByPrize(prizeCode, null)) {
            if (Boolean.TRUE.equals(row.getWinPrize())) {
                winners.add(row.getPeopleCode());
            }
        }
        assignPrizeNumbers(prize, peopleVotes, winners);   // 分配票号并逐人 WS 推送
        log.info("[抽奖人数] 构建 prize={} activity={} 人数={}", prizeCode, activityCode, peopleVotes.size());
        Map<String, Object> data = new HashMap<>();
        data.put("prize", prize);
        data.put("factors", factors);
        data.put("people", people);
        data.put("peopleVotes", peopleVotes);
        return data;
    }

    /**
     * 分配票号并逐人 WS 推送（多轮开奖版：winners 为历史已中奖人员，不参与发号）：
     * 1. 未中奖人员票数求和得总票数 total，票号即 1~total（已中奖者不占号）；
     * 2. 号码池 SecureRandom 洗牌后按人顺序切牌——每人拿到"票数个"互不重复的随机号码，
     *    且 1~total 恰好全部分完（票数总和=号码总数，天然无剩无缺）；
     * 3. 落库 un_prize_people：每人一行，PrizeNumber 用 || 拼接（每人票数上限 MAX_VOTES=40，
     *    40 个号码约 240 字符，varchar(5000) 容量充足），WinPrize/WinNumber 开奖前不写；
     *    重复构建只删未中奖旧分配（历史中奖行保留），以最后一次构建为准；
     * 4. WS 定向推送 PRIZE_ASSIGN：WS 会话按 openid 索引，peopleCode 经 PeopleOpenId 桥接，
     *    查无此人/openId 未绑定/用户不在线均只跳过推送不阻断分配（落库为准）。
     */
    private void assignPrizeNumbers(Prize prize, Map<String, Integer> peopleVotes, Set<String> winners) {
        // 同奖品互斥：与开奖（beginPrize）共用 busyPrizes——开奖滚动窗口（约3秒×份数）内的构建调用直接拒绝，
        // 防止构建的先删后插与开奖的回填交错（build 与 build 并发同理）
        if (!busyPrizes.add(prize.getPrizeCode())) {
            throw new IllegalStateException("该奖品正在分配或开奖中，请稍候");
        }
        try {
            doAssignPrizeNumbers(prize, peopleVotes, winners);
        } finally {
            busyPrizes.remove(prize.getPrizeCode());   // 无论成败都解除占用标记
        }
    }

    private void doAssignPrizeNumbers(Prize prize, Map<String, Integer> peopleVotes, Set<String> winners) {
        // 号码池按"未中奖人员"票数总和构建：已中奖者不占号（历史中奖行保留，其票号已随行禁用退出开奖池）
        int total = 0;
        for (Map.Entry<String, Integer> entry : peopleVotes.entrySet()) {
            if (!winners.contains(entry.getKey())) {
                total += entry.getValue();
            }
        }
        if (total <= 0) {
            log.warn("[票号分配] 未中奖人员总票数为0，跳过分配 prize={} activity={} 已中奖剔除={}",
                    prize.getPrizeCode(), prize.getActivityCode(), winners.size());
            return;
        }
        // 票号 1~total，洗牌后按人顺序切牌
        List<String> pool = new ArrayList<>(total);
        for (int i = 1; i <= total; i++) {
            pool.add(String.valueOf(i));
        }
        Collections.shuffle(pool, secureRandom);

        // 重复构建先清旧分配（改票数重新构建时以最后一次为准）：只删未中奖行，历史中奖行保留
        unPrizePeopleMapper.deleteNotWinByActivityAndPrize(prize.getActivityCode(), prize.getPrizeCode());

        int cursor = 0;
        for (Map.Entry<String, Integer> entry : peopleVotes.entrySet()) {
            String peopleCode = entry.getKey();
            if (winners.contains(peopleCode)) {
                continue;   // 多轮开奖：已中奖的人不再重新发号
            }
            int votes = entry.getValue();
            if (votes <= 0) {
                continue;   // 防御：0 票不参与（正常计票下限 BASE_VOTES，不会出现）
            }
            List<String> numbers = new ArrayList<>(pool.subList(cursor, cursor + votes));
            cursor += votes;

            UnPrizePeople record = new UnPrizePeople();
            record.setPrizeCode(prize.getPrizeCode());
            record.setPeopleCode(peopleCode);
            record.setActivityCode(prize.getActivityCode());
            record.setPrizeNumber(String.join("||", numbers));
            record.setEnable(Boolean.TRUE);   // bit 列存明确值，避免 NULL 三态
            record.setAddTime(LocalDateTime.now());
            unPrizePeopleMapper.insert(record);   // 主键回填 record.id

            // WS 推送：peopleCode -> openId 桥接（WS 会话按 openid 索引），不在线时 registry 内部记 warn
            String openId = null;
            try {
                openId = peopleService.getByCode(peopleCode).getPeopleOpenId();
            } catch (IllegalArgumentException e) {
                log.warn("[票号分配] 关联脏数据查无此人，无法推送 people={}", peopleCode);
            }
            if (openId != null && !openId.isEmpty()) {
                Map<String, Object> data = new HashMap<>();
                data.put("activityCode", prize.getActivityCode());
                data.put("prizeCode", prize.getPrizeCode());
                data.put("prizeName", prize.getPrizeName());
                data.put("numbers", numbers);
                sessionRegistry.sendToUser(openId, Message.of(MessageType.PRIZE_ASSIGN, null, data));
            } else {
                log.warn("[票号分配] 未绑定openId，无法推送 people={}", peopleCode);
            }
        }
        log.info("[票号分配] 完成 prize={} activity={} 总票数={} 人数={} 已中奖剔除={}",
                prize.getPrizeCode(), prize.getActivityCode(), total,
                peopleVotes.size() - winners.size(), winners.size());
    }

    /**
     * 开奖（一次调用抽完整个奖项的份数）：合并该奖品启用分配记录（un_prize_people.Enable=true）的全部票号为号码池
     *（票号->员工反查表），SecureRandom 滚动 ROLL_MILLIS 毫秒（每 ROLL_INTERVAL_MILLIS 毫秒跳一次号），
     * 停下的号码即本轮中奖票号。份数>1 时本次调用内逐轮滚动：中奖行每轮即置 Enable=false 整行退出号码池
     *（中过的人名下全部票号下一轮不再参与），直到份数归零或票号池抽干。每轮收尾四件事：
     * 1. 占用一份份数：prize.PrizeNum 原子递减 1，减到 0 自动置 prize.Enable=false（奖项抽完）；
     * 2. 中奖员工行回填 WinPrize=true / WinNumber=中奖票号 / WinRound=本轮轮次 / Enable=false
     *    （同一人不会被重复抽中同一奖项，WinNumber 单值列也就不存在覆盖问题）；
     * 3. 收集 PRIZE_WIN 待推报文——一条报文一个中奖者，字段与旧版单份开奖完全一致，小程序已发版无需改动
     *    （openId 未绑定/不在线只跳过，不影响开奖结果）；中奖者推完后本轮未中奖参与者逐人推
     *    PRIZE_NOT_WIN 作未中奖提示（按内存参与行的 WinPrize 判定，历史中奖行不在列表不会误推）；
     * 4. 中奖者跨活动禁用：查扣减后仍有剩余份数（PrizeNum 不为 0）的奖品，取其活动编码禁两处——
     *    un_activity_people 关联置 Enable=false（重建号码池时 enable=true 过滤排除中奖者）+
     *    un_prize_people 未中奖启用分配行置 Enable=false（先建号后开奖时票号立即退出已构建号码池，
     *    中奖过不能再参与别的抽奖）。本奖品抽完已归零自动不在列表；仍有剩余时本活动也在列表，
     *    但中奖者在本奖品的中奖行已置 Enable=false 不受影响。本步在扣减（drawOne）之后执行；失败会上抛——
     *    此时已开轮次的结果均已落库，按日志手工补禁用。
     * 全部轮次结束后：统一推送收集好的 PRIZE_WIN（各中奖者同时收到，滚动期间不剧透），
     * 再给本轮未中奖参与者逐人推 PRIZE_NOT_WIN 未中奖提示（历史中奖行不在参与列表，不会被误推），
     * 再将该奖品其余参与行批量标记 WinPrize=false（只标仍为 NULL 的启用行，收尾做一次即可）。
     * 管理端返回值带全部中奖信息列表 winners（number/peopleCode/peopleName/round）与剩余份数 prizeNum 供大屏展示。
     * 注意：滚动期接口同步阻塞约 3 秒×份数（每轮滚动时长不变，总耗时随份数线性增长，留意网关/代理超时）；
     * 同奖品"构建/开奖"互斥，冲突调用抛"正在分配或开奖中"；PrizeNum<=0 拒绝开奖；
     * 起始轮次=该奖品历史中奖行数+1；参与票号少于份数时号码池提前抽干，抽到没人可抽为止，
     * 返回值 prizeNum>0 即此情形（份数还有剩余，属参与人数配置问题）。
     */
    public Map<String, Object> beginPrize(String prizeCode) {
        if (!busyPrizes.add(prizeCode)) {
            throw new IllegalStateException("该奖品正在分配或开奖中，请稍候");
        }
        try {
            Prize prize = prizeService.getByCode(prizeCode);
            Integer prizeNum = prize.getPrizeNum();
            if (prizeNum != null && prizeNum <= 0) {
                throw new IllegalStateException("该奖项已抽完");
            }
            // 全量行一次查出：区分"从没构建过"与"构建过但已全部抽完"，并统计历史中奖行数推算起始轮次
            List<UnPrizePeople> allRows = unPrizePeopleMapper.selectByPrize(prizeCode, null);
            if (allRows.isEmpty()) {
                throw new IllegalStateException("该奖品还没有票号分配记录，请先构建抽奖人数");
            }
            int baseRound = 1;
            List<UnPrizePeople> rows = new ArrayList<>();
            for (UnPrizePeople row : allRows) {
                if (Boolean.TRUE.equals(row.getWinPrize())) {
                    baseRound++;   // 每条历史中奖行=已开过一轮（一人一行，一行最多中一次）
                } else if (Boolean.TRUE.equals(row.getEnable())) {
                    rows.add(row);   // 号码池只取启用行：中奖行已置 Enable=false 退出后续轮次
                }
            }
            if (rows.isEmpty()) {
                throw new IllegalStateException("该奖项参与票号已抽完");
            }

            // 一次调用抽完全部份数（NULL 按 1 份口径）：每抽一份为一轮、轮次递增，
            // 直到份数归零或号码池抽干（参与人数少于份数时提前收场）
            int total = prizeNum == null ? 1 : prizeNum;
            LocalDateTime now = LocalDateTime.now();
            List<Map<String, Object>> winners = new ArrayList<>();
            // 待推报文（openId -> 报文体，LinkedHashMap 保持开出顺序）：每轮只收集不发送，
            // 全部中奖号码开出后统一推送——滚动期间不剧透，结果定格后各中奖者同时收到通知
            Map<String, Map<String, Object>> pendingPushes = new LinkedHashMap<>();
            for (int i = 0; i < total; i++) {
                // 每轮按"当前启用行"重建票号池：上一轮中奖行已置 Enable=false，名下全部票号整行退出——
                // 保证"中过的人第二轮不再参与本奖品"（只剔除中奖票号的话，此人其余票号还会留在池里被再抽中）
                Map<String, String> numberOwner = buildNumberOwner(rows);
                if (numberOwner.isEmpty()) {
                    if (i == 0) {
                        throw new IllegalStateException("票号池为空，分配数据异常: " + prizeCode);
                    }
                    log.warn("[开奖] 参与票号提前抽干 prize={} 已开{}轮 剩余份数={}（参与人数配置问题）",
                            prizeCode, winners.size(), total - winners.size());
                    break;
                }
                int round = baseRound + i;

                // 随机滚动：时间到停下的号码即本轮中奖票号
                List<String> pool = new ArrayList<>(numberOwner.keySet());
                String lucky = rollNumber(pool);
                String peopleCode = numberOwner.get(lucky);

                // 先占用一份份数再回填中奖：PrizeNum-1，减到 0 自动禁用（奖项抽完）；
                // 占用失败（SQL 层 PrizeNum>0 兜底）抛异常时本轮中奖结果不落库，两表不出现不一致
                prizeService.drawOne(prizeCode);

                // 回填中奖结果：WinPrize=true / WinNumber=中奖票号 / WinRound=本轮轮次 / Enable=false（下一轮整行退出号码池）
                for (UnPrizePeople row : rows) {
                    if (row.getPeopleCode().equals(peopleCode)) {
                        row.setWinPrize(Boolean.TRUE);
                        row.setWinNumber(lucky);
                        row.setWinRound(round);
                        row.setEnable(Boolean.FALSE);
                        row.setUpdateTime(now);
                        unPrizePeopleMapper.updateById(row);
                        break;
                    }
                }

                // WS 推送延后：此处只做 peopleCode -> openId 桥接并收集待推报文（peopleName 供返回值用），
                // 全部中奖号码开出后统一推送（见循环后的推送块），一条报文一个中奖者、字段与旧版完全一致
                String peopleName = null;
                String openId = null;
                try {
                    People winner = peopleService.getByCode(peopleCode);
                    peopleName = winner.getPeopleName();
                    openId = winner.getPeopleOpenId();
                } catch (IllegalArgumentException e) {
                    log.warn("[开奖] 中奖员工查无此人，无法推送 people={}", peopleCode);
                }
                if (openId != null && !openId.isEmpty()) {
                    Map<String, Object> push = new HashMap<>();
                    push.put("activityCode", prize.getActivityCode());
                    push.put("prizeCode", prize.getPrizeCode());
                    push.put("prizeName", prize.getPrizeName());
                    push.put("number", lucky);
                    push.put("peopleCode", peopleCode);
                    pendingPushes.put(openId, push);
                } else {
                    log.warn("[开奖] 中奖员工未绑定openId，无法推送 people={}", peopleCode);
                }

                // 中奖者跨活动禁用（每轮中奖立即执行，口径同旧版）：中奖过不能再参与别的抽奖——
                // 查扣减后仍有剩余份数的奖品（本奖品抽完时 PrizeNum 已归零自动排除），取其活动编码去重后禁两处：
                // ① un_activity_people 关联置 Enable=false——这些活动重建号码池时 enable=true 过滤即排除中奖者；
                // ② un_prize_people 未中奖启用分配行置 Enable=false——先建号后开奖的时序下，中奖者已分配的
                //    票号立即退出已构建的号码池（号码池直接取自分配行，不等重建）；
                // 中奖者在本奖品的中奖行上面已置 Enable=false，不会被本步误伤；
                // 未绑定活动的奖品（ActivityCode 空）没有可禁数据，跳过
                Set<String> disableActivityCodes = new HashSet<>();
                for (Prize temp : prizeService.listPrizeNumNotZero()) {
                    if (temp.getActivityCode() != null && !temp.getActivityCode().isEmpty()) {
                        disableActivityCodes.add(temp.getActivityCode());
                    }
                }
                int disabledRows = unActivityPeopleService.disableInActivities(peopleCode, new ArrayList<>(disableActivityCodes));
                int disabledTicketRows = disableActivityCodes.isEmpty() ? 0
                        : unPrizePeopleMapper.disableByActivityCodes(peopleCode, new ArrayList<>(disableActivityCodes), now);
                log.info("[开奖] 第{}轮 prize={} 中奖票号={} 员工={} 跨活动禁用 候选活动={} 禁用关联={} 退出票号行={}",
                        round, prizeCode, lucky, peopleCode, disableActivityCodes.size(), disabledRows, disabledTicketRows);

                Map<String, Object> item = new HashMap<>();
                item.put("number", lucky);
                item.put("peopleCode", peopleCode);
                item.put("peopleName", peopleName);
                item.put("round", round);   // 第几轮开出（大屏逐条展示用）
                winners.add(item);
            }

            // 全部中奖号码开出后统一 WS 推送：一条报文一个中奖者、字段与旧版单份开奖完全一致，
            // 小程序已发版无需任何改动；滚动期间不剧透，结果定格后各中奖者同时收到通知
            for (Map.Entry<String, Map<String, Object>> entry : pendingPushes.entrySet()) {
                sessionRegistry.sendToUser(entry.getKey(), Message.of(MessageType.PRIZE_WIN, null, entry.getValue()));
            }
            log.info("[开奖] prize={} 统一推送 PRIZE_WIN {} 人", prizeCode, pendingPushes.size());

            // 未中奖参与者逐人推送 PRIZE_NOT_WIN（即时提示口径同 PRIZE_WIN，权威结果以进页查询为准）：
            // rows 为本轮参与行（中奖行在开奖循环内已置 WinPrize=true），最终仍非 true 的即未中奖；
            // 历史中奖行进入方法时已过滤出 rows，不会被误推；查无此人/未绑定 openId 只跳过不阻断，
            // 不在线由 registry 内部记 warn；同 openId 只推一次
            int losePushes = 0;
            Set<String> loseNotified = new HashSet<>();
            for (UnPrizePeople row : rows) {
                if (Boolean.TRUE.equals(row.getWinPrize())) {
                    continue;   // 中奖者已收 PRIZE_WIN，不重复推
                }
                String openId;
                try {
                    openId = peopleService.getByCode(row.getPeopleCode()).getPeopleOpenId();
                } catch (IllegalArgumentException e) {
                    log.warn("[开奖] 未中奖员工查无此人，无法推送 people={}", row.getPeopleCode());
                    continue;
                }
                if (openId == null || openId.isEmpty()) {
                    log.warn("[开奖] 未中奖员工未绑定openId，无法推送 people={}", row.getPeopleCode());
                    continue;
                }
                if (!loseNotified.add(openId)) {
                    continue;   // 同 openId 只推一次
                }
                Map<String, Object> push = new HashMap<>();
                push.put("activityCode", prize.getActivityCode());
                push.put("prizeCode", prize.getPrizeCode());
                push.put("prizeName", prize.getPrizeName());
                sessionRegistry.sendToUser(openId, Message.of(MessageType.PRIZE_NOT_WIN, null, push));
                losePushes++;
            }
            log.info("[开奖] prize={} 推送 PRIZE_NOT_WIN {} 人", prizeCode, losePushes);

            // 该奖品其余参与人批量标记未中奖：只标 WinPrize 仍为 NULL 的启用行，循环收尾做一次即可
            //（每轮未中者保持 NULL 到最后统一标 false；中奖行已置 true 不受影响，历史中奖记录不会被清掉）
            int marked = unPrizePeopleMapper.markNotWinByPrize(prizeCode, now);
            log.info("[开奖] 未中奖标记 prize={} 行数={}", prizeCode, marked);

            int remaining = total - winners.size();   // 剩余份数：0=该奖项已抽完；>0=号码池提前抽干（参与人数配置问题）
            Map<String, Object> result = new HashMap<>();
            result.put("prizeCode", prize.getPrizeCode());
            result.put("prizeName", prize.getPrizeName());
            result.put("winners", winners);      // 全部中奖信息列表：number/peopleCode/peopleName/round（大屏展示用）
            result.put("prizeNum", remaining);   // 占用后剩余份数，0=该奖项已抽完
            log.info("[开奖] prize={} 起始第{}轮 共开出{}人 剩余份数={} 中奖列表={}",
                    prize.getPrizeCode(), baseRound, winners.size(), remaining, winners);
            return result;
        } finally {
            busyPrizes.remove(prizeCode);   // 无论成败都解除开奖中标记
        }
    }

    /** 按当前启用分配行重建 票号->所属员工编码 反查表（split("||") 与分配侧写入格式一致；空行防御跳过）。
     * 每轮开奖前重建一次：已中奖行 Enable=false 整行退出，名下全部票号一并出局 */
    private Map<String, String> buildNumberOwner(List<UnPrizePeople> rows) {
        Map<String, String> numberOwner = new HashMap<>();
        for (UnPrizePeople row : rows) {
            if (!Boolean.TRUE.equals(row.getEnable())) {
                continue;   // 本轮已中者：整行退出（其名下全部票号不再参与后续轮次）
            }
            if (row.getPrizeNumber() == null || row.getPrizeNumber().isEmpty()) {
                continue;   // 脏数据防御：分配侧不会产生空串
            }
            for (String num : row.getPrizeNumber().split("\\|\\|")) {
                numberOwner.put(num, row.getPeopleCode());
            }
        }
        return numberOwner;
    }

    /** 随机滚动 ROLL_MILLIS 毫秒（每 ROLL_INTERVAL_MILLIS 跳一次号），时间到停下的号码即中奖票号；
     * 线程被打断就地停奖返回当前号码。每轮调用一次 */
    private String rollNumber(List<String> pool) {
        String lucky = pool.get(secureRandom.nextInt(pool.size()));
        long deadline = System.currentTimeMillis() + ROLL_MILLIS;
        while (System.currentTimeMillis() < deadline) {
            lucky = pool.get(secureRandom.nextInt(pool.size()));
            try {
                Thread.sleep(ROLL_INTERVAL_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;   // 线程被打断就地停奖，当前号码即结果
            }
        }
        return lucky;
    }

    /**
     * START 因子加票：factorContent 按 || 分割为从高到低 5 档（超3年/3年内/1年内/6个月内/3个月内），
     * 按入职时间（people.StartTime，访客为空）距今日历月数落档。
     * 档位边界：>36 超三年；12<月≤36 三年内；6<月≤12 一年内；3<月≤6 六个月内；≤3 三个月内。
     * 容错返回 0（不加票）：查无此人/无入职时间/配置为空或不足档/票数非数字——脏配置不炸接口。
     */
    private int startVotes(String peopleCode, PrizeFactor factor) {
        People people;
        try {
            people = peopleService.getByCode(peopleCode);
        } catch (IllegalArgumentException e) {
            return 0;   // 关联脏数据查无此人
        }
        if (people.getStartTime() == null) {
            return 0;   // 访客无入职时间
        }
        String content = factor.getFactorContent();
        if (content == null || content.isEmpty()) {
            return 0;
        }
        String[] gradeVotes = content.split("\\|\\|");   // [0]超3年 ... [4]3个月内
        if (gradeVotes.length < START_GRADES) {
            return 0;   // 档次配置不全，跳过该因子
        }
        try {
            long months = ChronoUnit.MONTHS.between(people.getStartTime(), LocalDateTime.now());
            int grade;
            if (months > 36) {
                grade = 0;   // 入职超过3年
            } else if (months > 12) {
                grade = 1;   // 入职3年内
            } else if (months > 6) {
                grade = 2;   // 入职1年内
            } else if (months > 3) {
                grade = 3;   // 入职6个月内
            } else {
                grade = 4;   // 入职3个月内
            }
            return Integer.parseInt(gradeVotes[grade].trim());
        } catch (NumberFormatException e) {
            return 0;   // 票数配了非数字，跳过该因子
        }
    }

    /**
     * ALL 因子加票：因子来源活动（formActivityCode）的问卷得票总榜。
     * 数据：un_people_problem_result 按活动查全部行（每员工每题一行，resultCount = "第1名票||第2名票||…"），
     * 跨题把同一员工各名次票数累加成活动级总榜，再逐名次取得票最多的员工
     * （唯一获胜者口径：候选按编码字典序、严格大于才替换，同票字典序靠前者当选；
     *   前名次获胜者后续名次不参选；全 0 名次无人获奖、档位留空。
     *   注意与大屏 rankWinners 的并列制不同：此处为抽奖加票，每档票数需落到一个确定对象）。
     * 名次数 = factorContent 按 || 分割的段数（配置几档算几名），第 i 档票数给第 i+1 名次的胜者。
     * 容错返回 0：来源活动未配/无得票行/当前员工不在胜者名单/票数非数字。
     */
    private int allVotes(String peopleCode, String problemActivityCode, PrizeFactor factor) {
        if (problemActivityCode == null || problemActivityCode.isEmpty()) {
            return 0;
        }
        String content = factor.getFactorContent();
        if (content == null || content.isEmpty()) {
            return 0;
        }
        String[] gradeVotes = content.split("\\|\\|");   // [0]=第一名档票数，[1]=第二名档 …
        if (gradeVotes.length == 0) {
            return 0;
        }
        int rankCount = gradeVotes.length;
        List<UnPeopleProblemResult> rows = unPeopleProblemResultMapper.selectByActivityCode(problemActivityCode);
        if (rows.isEmpty()) {
            return 0;
        }
        // 跨题合并：员工 -> 各名次票数；行长度不齐（历史落库）按最大长度补零对齐
        int maxLen = 0;
        for (UnPeopleProblemResult row : rows) {
            maxLen = Math.max(maxLen, parseCounts(row.getResultCount()).length);
        }
        if (maxLen == 0) {
            return 0;   // 全部行计数为空（脏数据），无榜可算
        }
        final int alignedLen = maxLen;   // lambda 只能捕获事实终态变量，循环里复赋值过的 maxLen 不能直接用
        Map<String, int[]> tallies = new HashMap<>();
        for (UnPeopleProblemResult row : rows) {
            int[] arr = parseCounts(row.getResultCount());
            if (arr.length == 0) {
                continue;
            }
            int[] merged = tallies.computeIfAbsent(row.getPeopleCode(), k -> new int[alignedLen]);
            System.arraycopy(arr, 0, merged, 0, arr.length);
        }
        // 逐名次取得票最多者；winners 按名次占位（无人获奖留 null），保证档位与名次严格对应不错位
        TreeSet<String> remaining = new TreeSet<>(tallies.keySet());
        String[] winners = new String[rankCount];
        for (int rank = 1; rank <= rankCount && !remaining.isEmpty(); rank++) {
            String best = null;
            int bestVotes = 0;
            for (String code : remaining) {
                int[] arr = tallies.get(code);
                int v = rank - 1 < arr.length ? arr[rank - 1] : 0;
                if (v > bestVotes) {
                    best = code;
                    bestVotes = v;
                }
            }
            if (best != null) {
                winners[rank - 1] = best;
                remaining.remove(best);   // 获胜者后续名次不再参选
            }
        }
        int idx = -1;
        for (int i = 0; i < rankCount; i++) {
            if (peopleCode.equals(winners[i])) {
                idx = i;
                break;
            }
        }
        if (idx < 0) {
            return 0;   // 当前员工不在任何名次的胜者名单
        }
        try {
            return Integer.parseInt(gradeVotes[idx].trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * PEOPLE 因子加票：个人得票数——当前员工在因子来源活动各题各名次的票数 × factorContent 对应名次系数，求和。
     * 数据源同 ALL（un_people_problem_result 按活动查全部行，逐行过滤当前员工），差异是不算总榜、按行直接乘。
     * 系数支持小数（BigDecimal 字符串构造保证精度），乘积只舍不入（RoundingMode.FLOOR）——
     * 不用 double：10*1.3=12.999… 的浮点误差会把该进位的值错误舍位。
     * 容错返回 0：来源活动未配/无该员工行/系数非数字或空段（整因子放弃，与 START/ALL 口径一致）。
     */
    private int personalVotes(String peopleCode, String problemActivityCode, PrizeFactor factor) {
        if (problemActivityCode == null || problemActivityCode.isEmpty()) {
            return 0;
        }
        String content = factor.getFactorContent();
        if (content == null || content.isEmpty()) {
            return 0;
        }
        String[] gradeWeights = content.split("\\|\\|");   // [0]=第1名系数，[1]=第2名系数 …
        BigDecimal[] weights = new BigDecimal[gradeWeights.length];
        for (int i = 0; i < gradeWeights.length; i++) {
            try {
                weights[i] = new BigDecimal(gradeWeights[i].trim());
            } catch (NumberFormatException e) {
                return 0;   // 系数配了非数字/空段，整因子跳过
            }
        }
        BigDecimal total = BigDecimal.ZERO;
        for (UnPeopleProblemResult row : unPeopleProblemResultMapper.selectByActivityCode(problemActivityCode)) {
            if (!peopleCode.equals(row.getPeopleCode())) {
                continue;   // 只算当前员工自己的得票行（每题一行）
            }
            int[] counts = parseCounts(row.getResultCount());
            int n = Math.min(counts.length, weights.length);
            for (int i = 0; i < n; i++) {
                total = total.add(BigDecimal.valueOf(counts[i]).multiply(weights[i]));
            }
        }
        return total.setScale(0, RoundingMode.FLOOR).intValue();   // 只四舍不五入
    }

    /** "2||1||0" -> int[]（UnPeopleProblemResultService.parseCounts 同款，多一层脏数据容错）；空串/非数字返回空数组 */
    private int[] parseCounts(String resultCount) {
        if (resultCount == null || resultCount.isEmpty()) {
            return new int[0];
        }
        try {
            return Arrays.stream(resultCount.split("\\|\\|"))
                    .map(String::trim)
                    .mapToInt(s -> s.isEmpty() ? 0 : Integer.parseInt(s))
                    .toArray();
        } catch (NumberFormatException e) {
            return new int[0];
        }
    }
}
