package com.sjzd.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sjzd.business.entity.User;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户 Mapper
 *
 * @author sjzd
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {

    User selectUserByCode(String userCode);
}
