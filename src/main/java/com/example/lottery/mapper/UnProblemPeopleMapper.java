package com.example.lottery.mapper;

import com.example.lottery.model.UnProblemPeople;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 问题人员关联（答题记录）Mapper：SQL 见 resources/mapper/UnProblemPeopleMapper.xml。
 * 查不到时直接返回 null，由 Service 层做空值判断。
 */
public interface UnProblemPeopleMapper {

    /** 新增，主键回填到 unProblemPeople.id */
    int insert(UnProblemPeople unProblemPeople);

    /** 按 id 部分更新（仅覆盖非空字段；关联键 ProblemCode/AnswerPeople 与 AddTime 不允许改） */
    int updateById(UnProblemPeople unProblemPeople);

    /** 按 id 删除 */
    int deleteById(Long id);

    /** 按 id 查 */
    UnProblemPeople selectById(Long id);

    /** 全量列表 */
    List<UnProblemPeople> selectAll();

    /** 按答案编码查答题记录（某题的所有人答案，统计场景最常用） */
    List<UnProblemPeople> selectByProblemCode(@Param("problemCode") String problemCode);

    /** 按答复人查答题记录（某人答过的所有题） */
    List<UnProblemPeople> selectByAnswerPeople(@Param("answerPeople") String answerPeople);

    /** 按启用状态查：true 启用 / false 禁用 */
    List<UnProblemPeople> selectByEnable(@Param("enable") Boolean enable);

    /** 答案编码+答复人组合定位单条记录（判答过/改答案前定位用），无记录返回 null */
    UnProblemPeople selectByProblemCodeAndPeople(@Param("problemCode") String problemCode,
                                                 @Param("answerPeople") String answerPeople);

    /** 答案编码+答复人组合计数（>0 即已答过，用于新增防重） */
    int countByProblemCodeAndPeople(@Param("problemCode") String problemCode,
                                    @Param("answerPeople") String answerPeople);
}
