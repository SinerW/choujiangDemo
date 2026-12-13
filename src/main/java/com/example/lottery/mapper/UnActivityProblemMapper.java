package com.example.lottery.mapper;

import com.example.lottery.model.UnActivityProblem;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 问卷活动问题 Mapper：SQL 见 resources/mapper/UnActivityProblemMapper.xml。
 * 查不到时直接返回 null，由 Service 层做空值判断。
 */
public interface UnActivityProblemMapper {

    /** 新增，主键回填到 unActivityProblem.id */
    int insert(UnActivityProblem unActivityProblem);

    /** 按 id 部分更新（仅覆盖非空字段，AddTime 不允许改） */
    int updateById(UnActivityProblem unActivityProblem);

    /** 按 id 删除 */
    int deleteById(Long id);

    /** 按 id 查 */
    UnActivityProblem selectById(Long id);

    /** 全量列表 */
    List<UnActivityProblem> selectAll();

    /** 按活动编码查题目列表（按 ProblemNo 升序，题目顺序业务语义） */
    List<UnActivityProblem> selectByActivityCode(@Param("activityCode") String activityCode);

    /** 按启用状态查：true 启用 / false 禁用 */
    List<UnActivityProblem> selectByEnable(@Param("enable") Boolean enable);

    /** 按问题编码查（走 idx_1 索引） */
    UnActivityProblem selectByCode(@Param("problemCode") String problemCode);

    /** 编码计数（>0 即已存在，用于新增/改码防重） */
    int countByCode(@Param("problemCode") String problemCode);
}
