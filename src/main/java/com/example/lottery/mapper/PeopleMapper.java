package com.example.lottery.mapper;

import com.example.lottery.model.People;

import java.util.List;

/**
 * 人员 Mapper：SQL 见 resources/mapper/PeopleMapper.xml。
 * 查不到时直接返回 null，由 Service 层做空值判断。
 */
public interface PeopleMapper {

    /** 新增，主键回填到 people.id */
    int insert(People people);

    /** 按 id 部分更新（仅覆盖非空字段） */
    int updateById(People people);

    /** 按 id 删除 */
    int deleteById(Long id);

    /** 按 id 查 */
    People selectById(Long id);

    /** 全量列表 */
    List<People> selectAll();

    /** 按员工类型查：0 员工 / 1 访客 / 2 老板 */
    List<People> selectByType(Integer peopleType);

    /** 按员工编码查（走 idx_1 索引） */
    People selectByCode(String peopleCode);

    /** 按 openId 查（抽奖场景：登录态换人员信息） */
    People selectByOpenId(String peopleOpenId);

    /** 编码计数（>0 即已存在，用于新增/改码防重） */
    int countByCode(String peopleCode);
}
