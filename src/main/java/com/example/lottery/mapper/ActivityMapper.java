package com.example.lottery.mapper;

import com.example.lottery.model.Activity;

import java.util.List;

/**
 * 活动 Mapper：SQL 见 resources/mapper/ActivityMapper.xml。
 * 查不到时直接返回 null，由 Service 层做空值判断。
 */
public interface ActivityMapper {

    /** 新增，主键回填到 activity.id */
    int insert(Activity activity);

    /** 按 id 部分更新（仅覆盖非空字段） */
    int updateById(Activity activity);

    /** 按 id 删除 */
    int deleteById(Long id);

    /** 按 id 查 */
    Activity selectById(Long id);

    /** 全量列表 */
    List<Activity> selectAll();

    /** 按启用状态查：true 启用 / false 禁用 */
    List<Activity> selectByEnable(Boolean enable,Integer type);

    /** 按活动编码查（走 idx_1 索引） */
    Activity selectByCode(String activityCode);

    /** 编码计数（>0 即已存在，用于新增/改码防重） */
    int countByCode(String activityCode);
}
