package com.sjzd.business.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.sjzd.business.entity.User;
import com.sjzd.business.mapper.UserMapper;
import com.sjzd.business.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 用户 Service 实现
 *
 * @author sjzd
 * @since 2024-06-18
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    private final RedisTemplate<String, Object> redisTemplate;

    @Autowired
    private UserMapper userMapper;

    @Override
    public User getByUserCode(String userCode) {
        return userMapper.selectUserByCode(userCode);
    }

    @Override
    public String login(String userCode, String password) {
        // 查询用户
        User user = getByUserCode(userCode);
        if (user == null) {
            throw new RuntimeException("用户不存在");
        }

        // 验证密码
        if (!BCrypt.checkpw(password, user.getUserPassword())) {
            throw new RuntimeException("密码错误");
        }

        // 检查状态
        if (user.getEnable() == 0) {
            throw new RuntimeException("用户已被禁用");
        }

        // 生成 token（示例，生产环境应使用 JWT）
        String token = UUID.randomUUID().toString().replace("-", "");

        // 存入 Redis，有效期 2 小时
        String redisKey = "user:token:" + token;
        redisTemplate.opsForValue().set(redisKey, user, 2, TimeUnit.HOURS);

        return token;
    }
}
