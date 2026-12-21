package com.example.lottery.mapper;

import com.example.lottery.model.UnPeopleProblemResult;

import java.util.List;

/**
 * 问卷人员得票数 Mapper：SQL 见 resources/mapper/UnPeopleProblemResultMapper.xml。
 * 查不到时直接返回 null/空列表，由 Service 层做空值判断。
 * 注意：本表暂不暴露 CRUD 接口，仅由问卷关闭统计流程写入/查询。
 */
public interface UnPeopleProblemResultMapper {

    /** 新增，主键回填到 result.id */
    int insert(UnPeopleProblemResult result);

    /** 按问题编码删（单题重新统计前清旧数据，保证重算幂等；逐题关闭时不会误删其他题已存结果） */
    int deleteByProblemCode(String problemCode);

    /** 按活动编码删（重新统计前清旧数据，保证重算幂等） */
    int deleteByActivityCode(String activityCode);

    /** 按活动编码查全部得票行 */
    List<UnPeopleProblemResult> selectByActivityCode(String activityCode);

    /** 按问题编码查全部得票行（大屏看板/单人统计优先读这里） */
    List<UnPeopleProblemResult> selectByProblemCode(String problemCode);
}
