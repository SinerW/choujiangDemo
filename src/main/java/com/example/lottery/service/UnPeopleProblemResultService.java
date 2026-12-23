package com.example.lottery.service;

import com.example.lottery.common.Message;
import com.example.lottery.common.MessageType;
import com.example.lottery.mapper.UnPeopleProblemResultMapper;
import com.example.lottery.model.People;
import com.example.lottery.model.UnActivityPeople;
import com.example.lottery.model.UnActivityProblem;
import com.example.lottery.model.UnPeopleProblemResult;
import com.example.lottery.model.UnProblemPeople;
import com.example.lottery.websocket.WebSocketSessionRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * 问卷人员得票数服务：un_problem_people.ProblemAnswer 按 || 分隔，位置即名次
 * （第一个员工编码=第一名，第二个=第二名，以此类推），逐位累计每员工各名次票数。
 * 结果行风格：每员工每题一行，ResultCount = "第一名票数||第二名票数||…"，名次数以题目 ProblemNum 为准。
 * 入口：
 *   1. calcVotes(活动编码)：活动关闭时统计全活动各题，只算预览返回，不落库；
 *   2. calcAndSaveByProblem(问题编码)：单题被禁用（=关闭本题）时统计并落库 un_people_problem_result，
 *      以活动关联员工名单为基准行（0 票也落库），先清旧行再写入，重算幂等；
 *   3. rankWinners(问题编码)：大屏看板，每名次的获胜员工（并列制：同票并列当选、同名次多条，
 *      获胜者含并列后续名次排除）；
 *   4. peopleVotes(问题编码, 员工编码)：单员工在本题各名次的得票数（0 票也返回）；
 *   5. pushResultToOnlineUsers(问题编码, 得票行)：题目关闭统计落库后，按 openId 反查人员，
 *      把个人得票通过 WebSocket（PROBLEM_RESULT）定向推送给在线的活动成员；
 *   6. peopleVotesByOpenId(问题编码, openId)：小程序进结果页主动查询个人得票（openId 反查人员），
 *      与 peopleVotes 同源同结构；个人结果以客户端查询为准，WS 推送（PROBLEM_RESULT）仅作在线即时提示。
 *   3/4 优先读落库结果，未落库（题目未禁用/仅活动级关闭）时实时计算，不写库。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UnPeopleProblemResultService {

    private final UnActivityProblemService unActivityProblemService;
    private final UnProblemPeopleService unProblemPeopleService;
    private final UnActivityPeopleService unActivityPeopleService;
    private final UnPeopleProblemResultMapper unPeopleProblemResultMapper;
    private final WebSocketSessionRegistry webSocketSessionRegistry;
    private final PeopleService peopleService;

    /**
     * 统计某活动下所有题目的得票（预览，不落库）：每题只输出得过票的员工，
     * 题内按总票数降序（同票按员工编码字典序）。
     */
    public List<UnPeopleProblemResult> calcVotes(String activityCode) {
        List<UnActivityProblem> problems = unActivityProblemService.listByActivity(activityCode);
        List<UnPeopleProblemResult> result = new ArrayList<>();
        for (UnActivityProblem problem : problems) {
            Map<String, int[]> tallies = tallyProblem(problem);
            if (tallies.isEmpty()) {
                continue;   // 本题无人作答，不产生得票行
            }
            List<String> ordered = new ArrayList<>(tallies.keySet());
            ordered.sort(byTotalDesc(tallies));
            for (String peopleCode : ordered) {
                result.add(buildRow(activityCode, problem, peopleCode, joinCounts(tallies.get(peopleCode))));
            }
        }
        log.info("[问卷票数] 活动={} 共 {} 题，统计出 {} 行（预览未落库）", activityCode, problems.size(), result.size());
        return result;
    }

    /**
     * 统计单题得票（不落库）：
     * 基准行 = 该题所属活动的关联员工名单（0 票也出行）∪ 答案里出现过的编码
     * （不在名单的按脏数据告警后照常计入，避免丢票）；行序按总票数降序（同票按编码字典序）。
     */
    public List<UnPeopleProblemResult> calcByProblem(String problemCode) {
        UnActivityProblem problem = unActivityProblemService.getByCode(problemCode);
        Map<String, int[]> tallies = tallyProblem(problem);

        // 活动关联名单为基准（ActivityCode+PeopleCode 组合防重保证不重复，这里仍用 Set 兜底）
        Set<String> rosterCodes = new LinkedHashSet<>();
        for (UnActivityPeople link : unActivityPeopleService.listByActivity(problem.getActivityCode(), null, null)) {   // enable=null：禁用人员不剔除，历史票统计口径不变
            rosterCodes.add(link.getPeopleCode());
        }
        // 全量行键 = 名单 ∪ 得票编码；得票但不在名单的按脏数据告警
        Set<String> allCodes = new LinkedHashSet<>(rosterCodes);
        tallies.forEach((peopleCode, counts) -> {
            if (allCodes.add(peopleCode)) {
                log.warn("[问卷票数] 编码={} 不在活动={} 关联名单中，按脏数据照常计入得票行",
                        peopleCode, problem.getActivityCode());
            }
        });
        List<String> ordered = new ArrayList<>(allCodes);
        ordered.sort(byTotalDesc(tallies));

        List<UnPeopleProblemResult> rows = new ArrayList<>();
        for (String peopleCode : ordered) {
            rows.add(buildRow(problem.getActivityCode(), problem, peopleCode, joinCounts(tallies.get(peopleCode))));
        }
        return rows;
    }

    /**
     * 统计单题得票并落库（题目被禁用=关闭本题时触发）：
     * 复用 calcByProblem 计票，补 Enable/时间后先按 ProblemCode 清旧行再写入，重复禁用/重算幂等（结果刷新为最新）。
     */
    public List<UnPeopleProblemResult> calcAndSaveByProblem(String problemCode) {
        List<UnPeopleProblemResult> rows = calcByProblem(problemCode);
        LocalDateTime now = LocalDateTime.now();
        rows.forEach(row -> {
            row.setEnable(Boolean.TRUE);
            row.setAddTime(now);
            row.setUpdateTime(now);
        });
        unPeopleProblemResultMapper.deleteByProblemCode(problemCode);
        rows.forEach(unPeopleProblemResultMapper::insert);
        log.info("[问卷票数] 单题落库 问题={} 共 {} 行（0 票行已包含）", problemCode, rows.size());
        return rows;
    }

    // ---------- 看板 / 单人统计（优先读落库结果，未落库实时算） ----------

    /**
     * 大屏看板：本题每个名次的获胜员工（并列制）。
     * 并列规则：某名次位次上得票并列最高的所有员工共同当选（winners 同名次返回多条、rank 重复，按编码字典序排列）；
     * 排除规则：名次获胜者（含并列）在后续所有名次中不再参选（每人最多占一个名次）；
     * 某名次剩余候选全部 0 票时该名次无人获奖（peopleCode 返回 null，占位保持形态稳定）。
     *
     * @return {problemCode, rankCount, winners: [{rank, peopleCode(可 null), votes}]}，同名次可能多条
     */
    public Map<String, Object> rankWinners(String problemCode) {
        UnActivityProblem problem = unActivityProblemService.getByCode(problemCode);
        List<UnPeopleProblemResult> rows = getRowsByProblem(problemCode);
        int rankCount = resolveRankCount(problem, rows);

        // peopleCode -> 各名次票数（行可能来自历史落库，长度不齐则补零对齐）
        Map<String, int[]> tallies = new LinkedHashMap<>();
        for (UnPeopleProblemResult row : rows) {
            tallies.put(row.getPeopleCode(), pad(parseCounts(row.getResultCount()), rankCount));
        }
        TreeSet<String> remaining = new TreeSet<>(tallies.keySet());
        List<Map<String, Object>> winners = new ArrayList<>();
        for (int rank = 1; rank <= rankCount; rank++) {
            int bestVotes = 0;
            for (String code : remaining) {
                bestVotes = Math.max(bestVotes, tallies.get(code)[rank - 1]);
            }
            List<String> tied = new ArrayList<>();
            if (bestVotes > 0) {
                // TreeSet 字典序遍历：并列当选顺序确定（与落库行序的同票规则一致）
                for (String code : remaining) {
                    if (tallies.get(code)[rank - 1] == bestVotes) {
                        tied.add(code);
                    }
                }
                remaining.removeAll(tied);  // 并列当选者后续名次不再参选
            }
            // 全 0 名次无人获奖，null 占位保持每名次至少一条、前端按 rank 分组渲染
            List<String> ranked = tied.isEmpty() ? Collections.<String>singletonList(null) : tied;
            for (String code : ranked) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("rank", rank);
                item.put("peopleCode", code);
                item.put("votes", bestVotes);
                winners.add(item);
            }
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("problemCode", problemCode);
        data.put("rankCount", rankCount);
        data.put("winners", winners);
        return data;
    }

    /** 单人统计：某员工在本题各名次的得票数；无该员工行（不在名单/未作答/未统计）时全 0 */
    public Map<String, Object> peopleVotes(String problemCode, String peopleCode) {
        UnActivityProblem problem = unActivityProblemService.getByCode(problemCode);
        List<UnPeopleProblemResult> rows = getRowsByProblem(problemCode);
        int rankCount = resolveRankCount(problem, rows);
        int[] votes = new int[rankCount];   // 默认全 0
        for (UnPeopleProblemResult row : rows) {
            if (peopleCode.equals(row.getPeopleCode())) {
                votes = pad(parseCounts(row.getResultCount()), rankCount);
                break;
            }
        }
        return votesData(problemCode, peopleCode, rankCount, votes);
    }

    /**
     * 个人得票定向推送（题目关闭统计落库后调用）：
     * 遍历在线连接，按 openId 反查人员编码，命中本题名单的逐个 sendToUser（PROBLEM_RESULT）。
     * 未绑定微信的连接、不在本题名单的连接不推（避免非参与者收到 0 票噪声）；
     * 离线成员收不到本次推送，上线后走 REST /count/people 查询兜底。
     *
     * @return 实际推送人数
     */
    public int pushResultToOnlineUsers(String problemCode, List<UnPeopleProblemResult> rows) {
        UnActivityProblem problem = unActivityProblemService.getByCode(problemCode);
        int rankCount = resolveRankCount(problem, rows);
        Map<String, UnPeopleProblemResult> rowByCode = new HashMap<>();
        rows.forEach(row -> rowByCode.put(row.getPeopleCode(), row));

        int sent = 0;
        for (String openid : webSocketSessionRegistry.onlineOpenids()) {
            People people = peopleService.findByOpenId(openid);
            if (people == null) {
                continue;
            }
            UnPeopleProblemResult row = rowByCode.get(people.getPeopleCode());
            if (row == null) {
                continue;   // 不在本题名单（非本活动成员），不推
            }
            int[] votes = pad(parseCounts(row.getResultCount()), rankCount);
            webSocketSessionRegistry.sendToUser(openid, Message.of(MessageType.PROBLEM_RESULT,
                    null, votesData(problemCode, people.getPeopleCode(), rankCount, votes)));
            sent++;
        }
        log.info("[问卷票数] 个人得票推送 问题={} 在线 {} 人，推送 {} 人（离线者 REST 兜底）",
                problemCode, webSocketSessionRegistry.onlineCount(), sent);
        return sent;
    }

    /**
     * 单人统计（小程序进结果页主动查询用）：按登录态 openId 反查人员，返回本人本题各名次得票。
     * 与 peopleVotes(问题编码, 员工编码) 同源同结构（0 票也返回全 0），仅身份入口不同——
     * 小程序端持有 openId 不持有 peopleCode，由后端反查（同 UnPrizePeopleService.listByOpenId 惯例）。
     * 个人结果的获取以客户端查询为准；题目关闭后的 PROBLEM_RESULT 推送仅是在线即时提示，不承担数据送达职责。
     */
    public Map<String, Object> peopleVotesByOpenId(String problemCode, String openId) {
        People people = peopleService.getByOpenId(openId);   // 未绑定/不存在抛 IllegalArgumentException
        return peopleVotes(problemCode, people.getPeopleCode());
    }

    /** 个人得票 payload（REST peopleVotes 与 WS PROBLEM_RESULT 共用，保证两来源结构一致） */
    private static Map<String, Object> votesData(String problemCode, String peopleCode, int rankCount, int[] votes) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("problemCode", problemCode);
        data.put("peopleCode", peopleCode);
        data.put("rankCount", rankCount);
        data.put("resultCount", joinCounts(votes));
        data.put("votes", votes);
        return data;
    }

    /** 结果行来源：优先读落库快照；未落库时实时计算（不写库，保证投票进行中查询也能拿到正确数值） */
    private List<UnPeopleProblemResult> getRowsByProblem(String problemCode) {
        List<UnPeopleProblemResult> rows = unPeopleProblemResultMapper.selectByProblemCode(problemCode);
        return rows.isEmpty() ? calcByProblem(problemCode) : rows;
    }

    // ---------- 计票内核（各入口共用） ----------

    /**
     * 单题计票：拉本题全部答题记录，答案按 || 切分（位置 i = 名次 i+1）逐位累计，
     * 返回 (员工编码 -> 各名次票数数组，下标 0 = 第一名)；无人作答返回空 map。
     */
    private Map<String, int[]> tallyProblem(UnActivityProblem problem) {
        TreeMap<Integer, Map<String, Integer>> rankTally = new TreeMap<>();
        for (UnProblemPeople answer : unProblemPeopleService.listByProblem(problem.getProblemCode())) {
            tallyAnswer(rankTally, problem, answer);
        }
        if (rankTally.isEmpty()) {
            return new HashMap<>();
        }
        // 名次区间上限：ProblemNum（本题答案数量）为准；未配置时取答案实际出现的最大名次。
        // 兜底 max(1)：ProblemNum 传 0 时至少保住第一名次位，避免 new int[0] 后数组越界
        int rankCount = problem.getProblemNum() != null && problem.getProblemNum() > 0
                ? problem.getProblemNum() : Math.max(rankTally.lastKey(), 1);
        Map<String, int[]> tallies = new HashMap<>();
        rankTally.forEach((rank, peopleCounts) -> peopleCounts.forEach((peopleCode, cnt) -> {
            int[] arr = tallies.computeIfAbsent(peopleCode, k -> new int[rankCount]);
            arr[rank - 1] += cnt;
        }));
        return tallies;
    }

    /** 解析单条答案：|| 分隔取员工编码，位置即名次；空答案/超位次/空段按脏数据告警后跳过 */
    private void tallyAnswer(Map<Integer, Map<String, Integer>> rankTally, UnActivityProblem problem, UnProblemPeople answer) {
        String raw = answer.getProblemAnswer();
        if (raw == null || raw.isEmpty()) {
            log.warn("[问卷票数] 活动={} 问题={} 记录 id={} 答案为空，跳过",
                    problem.getActivityCode(), problem.getProblemCode(), answer.getId());
            return;
        }
        String[] parts = raw.split("\\|\\|");
        for (int i = 0; i < parts.length; i++) {
            // ProblemNum 是本题答案数量（名次数上限），位次超出说明该条答案提交脏数据，忽略多余部分
            if (problem.getProblemNum() != null && i + 1 > problem.getProblemNum()) {
                log.warn("[问卷票数] 活动={} 问题={} 记录 id={} 位次超过 ProblemNum={}，忽略: {}",
                        problem.getActivityCode(), problem.getProblemCode(), answer.getId(), problem.getProblemNum(), raw);
                break;
            }
            String peopleCode = parts[i].trim();
            if (peopleCode.isEmpty()) {
                log.warn("[问卷票数] 活动={} 问题={} 记录 id={} 第 {} 名次为空段，跳过: {}",
                        problem.getActivityCode(), problem.getProblemCode(), answer.getId(), i + 1, raw);
                continue;
            }
            rankTally.computeIfAbsent(i + 1, k -> new HashMap<>()).merge(peopleCode, 1, Integer::sum);
        }
    }

    /** 行序比较器：按总票数降序，同票按员工编码字典序；tallies 无该编码 = 0 票（名单基准行） */
    private static Comparator<String> byTotalDesc(Map<String, int[]> tallies) {
        return (a, b) -> {
            int cmp = Integer.compare(sumOf(tallies.get(b)), sumOf(tallies.get(a)));
            return cmp != 0 ? cmp : a.compareTo(b);
        };
    }

    private static int sumOf(int[] arr) {
        return arr == null ? 0 : Arrays.stream(arr).sum();
    }

    /** 名次数：题目 ProblemNum 为准（>0）；未配置时取结果行最大解析长度；仍无则 1，保证返回形态稳定 */
    private static int resolveRankCount(UnActivityProblem problem, List<UnPeopleProblemResult> rows) {
        if (problem.getProblemNum() != null && problem.getProblemNum() > 0) {
            return problem.getProblemNum();
        }
        int max = 0;
        for (UnPeopleProblemResult row : rows) {
            max = Math.max(max, parseCounts(row.getResultCount()).length);
        }
        return Math.max(max, 1);
    }

    /** "2||1||0" -> int[]；空串返回空数组 */
    private static int[] parseCounts(String resultCount) {
        if (resultCount == null || resultCount.isEmpty()) {
            return new int[0];
        }
        return Arrays.stream(resultCount.split("\\|\\|"))
                .map(String::trim)
                .mapToInt(s -> s.isEmpty() ? 0 : Integer.parseInt(s))
                .toArray();
    }

    /** 补零对齐到 len 长度（历史落库行与当前名次数可能不一致） */
    private static int[] pad(int[] arr, int len) {
        if (arr.length >= len) {
            return arr;
        }
        int[] out = new int[len];
        System.arraycopy(arr, 0, out, 0, arr.length);
        return out;
    }

    /** 名次票数数组转 || 串；无名次（本题未配置 ProblemNum 且无人作答）时为 "0" */
    private static String joinCounts(int[] arr) {
        if (arr == null || arr.length == 0) {
            return "0";
        }
        return Arrays.stream(arr).mapToObj(String::valueOf).collect(Collectors.joining("||"));
    }

    private UnPeopleProblemResult buildRow(String activityCode, UnActivityProblem problem, String peopleCode, String counts) {
        UnPeopleProblemResult row = new UnPeopleProblemResult();
        row.setActivityCode(activityCode);
        row.setProblemCode(problem.getProblemCode());
        row.setPeopleCode(peopleCode);
        row.setResultCount(counts);
        return row;
    }
}
