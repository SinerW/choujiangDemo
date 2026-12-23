package com.example.lottery.service;

import com.example.lottery.common.CodeGenerator;
import com.example.lottery.mapper.PeopleMapper;
import com.example.lottery.model.People;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 人员服务（员工/访客/老板）：CRUD + 按 code/openId/type 查询。
 * 业务异常抛 IllegalArgumentException/IllegalStateException，由 controller 统一转 ApiResult.fail。
 * 类型只影响编码前缀与日志描述，签到/票号分配/开奖等抽奖链路不感知类型。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PeopleService {

    private final PeopleMapper peopleMapper;

    // ---------- CRUD ----------

    /** 新增：编码未传则自动生成（员工 EMP / 访客 VST / 老板 BOSS），生成后仍走防重校验兜底 */
    public People create(People people) {
        if (!StringUtils.hasText(people.getPeopleCode())) {
            people.setPeopleCode(CodeGenerator.generate(codePrefix(people.getPeopleType())));
        }
        if (peopleMapper.countByCode(people.getPeopleCode()) > 0) {
            throw new IllegalStateException("员工编码已存在: " + people.getPeopleCode());
        }
        peopleMapper.insert(people);   // 主键已回填到 people.id
        log.info("[人员] 新增 {} 编码={}", describe(people), people.getPeopleCode());
        return people;
    }

    /** 更新：按 id 查出后逐字段覆盖，客户端未传的字段不会被清空 */
    public People update(Long id, People patch) {
        People people = getById(id);
        if (patch.getPeopleCode() != null) {
            People other = peopleMapper.selectByCode(patch.getPeopleCode());
            if (other != null && !other.getId().equals(id)) {
                throw new IllegalStateException("员工编码已存在: " + patch.getPeopleCode());
            }
            people.setPeopleCode(patch.getPeopleCode());
        }
        if (patch.getPeopleName() != null) {
            people.setPeopleName(patch.getPeopleName());
        }
        if (patch.getPeopleType() != null) {
            people.setPeopleType(patch.getPeopleType());
        }
        if (patch.getPeopleCom() != null) {
            people.setPeopleCom(patch.getPeopleCom());
        }
        if (patch.getPeopleOpenId() != null) {
            people.setPeopleOpenId(patch.getPeopleOpenId());
        }
        if (patch.getStartTime() != null) {
            people.setStartTime(patch.getStartTime());   // 入职时间：START 抽奖因子分档的数据源，访客通常不传（保持空）
        }
        peopleMapper.updateById(people);
        return people;
    }

    /** 删除 */
    public void delete(Long id) {
        getById(id);
        peopleMapper.deleteById(id);
        log.info("[人员] 删除 id={}", id);
    }

    /** 按 id 查详情，不存在则抛业务异常 */
    public People getById(Long id) {
        People people = peopleMapper.selectById(id);
        if (people == null) {
            throw new IllegalArgumentException("人员不存在: " + id);
        }
        return people;
    }

    /** 全量列表 */
    public List<People> listAll() {
        return peopleMapper.selectAll();
    }

    /** 按员工类型查：0 员工 / 1 访客 / 2 老板 */
    public List<People> listByType(Integer type) {
        return peopleMapper.selectByType(type);
    }

    /** 按员工编码查 */
    public People getByCode(String code) {
        People people = peopleMapper.selectByCode(code);
        if (people == null) {
            throw new IllegalArgumentException("人员不存在，编码: " + code);
        }
        return people;
    }

    /** 绑定微信 openId：按编码定位人员后写入 PeopleOpenId（幂等，重复绑同值无影响）；该 openId 已绑到其他人员时拒绝，防止登录态反查串号 */
    public People bindOpenId(String peopleCode, String openId) {
        People people = getByCode(peopleCode);
        People bound = peopleMapper.selectByOpenId(openId);
        if (bound != null && !bound.getId().equals(people.getId())) {
            throw new IllegalStateException("该微信已绑定其他人员: " + bound.getPeopleCode());
        }
        people.setPeopleOpenId(openId);
        peopleMapper.updateById(people);
        log.info("[人员] 绑定 openId people={} openId={}", peopleCode, openId);
        return people;
    }

    /** 按 openId 查（抽奖场景：登录态换人员信息） */
    public People getByOpenId(String openId) {
        People people = peopleMapper.selectByOpenId(openId);
        if (people == null) {
            throw new IllegalArgumentException("人员不存在，openId: " + openId);
        }
        return people;
    }

    /** 按 openId 查（不抛异常，查不到返回 null；签到校验等"未绑定属正常情况"的静默场景用） */
    public People findByOpenId(String openId) {
        return peopleMapper.selectByOpenId(openId);
    }

    /** 日志描述：姓名(类型) */
    private String describe(People people) {
        return people.getPeopleName() + "(" + typeName(people.getPeopleType()) + ")";
    }

    /** 类型 -> 中文名：0 员工 / 1 访客 / 2 老板（null/未知兜底员工，与历史口径一致） */
    private String typeName(Integer peopleType) {
        if (Integer.valueOf(People.TYPE_BOSS).equals(peopleType)) {
            return "老板";
        }
        return Integer.valueOf(People.TYPE_VISITOR).equals(peopleType) ? "访客" : "员工";
    }

    /** 类型 -> 自动编码前缀：0 员工 EMP / 1 访客 VST / 2 老板 BOSS（null/未知兜底 EMP，与历史口径一致） */
    private String codePrefix(Integer peopleType) {
        if (Integer.valueOf(People.TYPE_BOSS).equals(peopleType)) {
            return "BOSS";
        }
        return Integer.valueOf(People.TYPE_VISITOR).equals(peopleType) ? "VST" : "EMP";
    }
}
