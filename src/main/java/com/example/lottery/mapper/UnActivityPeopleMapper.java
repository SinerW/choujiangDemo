package com.example.lottery.mapper;

import com.example.lottery.model.UnActivityPeople;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 活动人员关联 Mapper：SQL 见 resources/mapper/UnActivityPeopleMapper.xml。
 * 查不到时直接返回 null，由 Service 层做空值判断。
 */
public interface UnActivityPeopleMapper {

    /** 新增，主键回填到 unActivityPeople.id */
    int insert(UnActivityPeople unActivityPeople);

    /** 按 id 部分更新（仅覆盖非空字段；关联键 ActivityCode/PeopleCode 与 CreateTime 不允许改） */
    int updateById(UnActivityPeople unActivityPeople);

    /** 批量禁用：把人员在指定活动集合里的关联记录 Enable 置 false（中奖者不能再参与别的抽奖）；返回受影响行数，空集合由 Service 层守卫 */
    int disableByActivityCodes(@Param("peopleCode") String peopleCode,
                               @Param("activityCodes") List<String> activityCodes);

    /** 按 id 删除 */
    int deleteById(Long id);

    /** 按 id 查 */
    UnActivityPeople selectById(Long id);

    /** 全量列表 */
    List<UnActivityPeople> selectAll();

    /** 按活动编码查参与人列表（关联表最常用查询）；sign/enable 可选过滤签到/启用状态，null 查全部 */
    List<UnActivityPeople> selectByActivityCode(@Param("activityCode") String activityCode,
                                                @Param("sign") Boolean sign,
                                                @Param("enable") Boolean enable);

    /** 按员工编码查参与的活动列表 */
    List<UnActivityPeople> selectByPeopleCode(@Param("peopleCode") String peopleCode);

    /** 按启用状态查：true 启用 / false 禁用 */
    List<UnActivityPeople> selectByEnable(@Param("enable") Boolean enable);

    /** 按关联编码查（走 idx_1 索引，可能多条） */
    List<UnActivityPeople> selectByUnCode(@Param("unCode") String unCode);

    /** 活动编码+员工编码组合计数（>0 即已关联，用于新增防重） */
    int countByActivityAndPeople(@Param("activityCode") String activityCode,
                                 @Param("peopleCode") String peopleCode);

    /** 活动编码+员工编码定位单条关联（扫码签到凭 token 反查身份用），无关联返回 null */
    UnActivityPeople selectByActivityAndPeople(@Param("activityCode") String activityCode,
                                               @Param("peopleCode") String peopleCode);
}
