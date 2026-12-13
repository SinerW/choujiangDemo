package com.example.lottery.mapper;

import com.example.lottery.model.Award;

import java.util.List;

/**
 * 奖项 Mapper：SQL 见 resources/mapper/AwardMapper.xml。
 * 查不到时直接返回 null，由 Service 层做空值判断。
 */
public interface AwardMapper {

    /** 新增，主键回填到 award.id */
    int insert(Award award);

    /** 按 id 更新（仅覆盖非空字段） */
    int updateById(Award award);

    /** 按 id 删除 */
    int deleteById(Long id);

    /** 全量列表 */
    List<Award> selectAll();

    /** 按 id 查 */
    Award selectById(Long id);
}
