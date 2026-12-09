package com.sjzd.business.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.sjzd.business.entity.User;

/**
 * 用户 Service
 *
 * @author sjzd
 * @since 2024-06-18
 */
public interface UserService extends IService<User> {

    /**
     * 根据用户编码查询用户
     */
    User getByUserCode(String userCode);

    /**
     * 用户登录
     */
    String login(String userCode, String password);
}
