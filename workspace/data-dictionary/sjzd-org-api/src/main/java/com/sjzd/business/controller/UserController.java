package com.sjzd.business.controller;

import com.sjzd.business.common.Result;
import com.sjzd.business.entity.User;
import com.sjzd.business.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.constraints.NotBlank;
import java.util.Map;

/**
 * 用户 Controller
 *
 * @author sjzd
 * @since 2024-06-18
 */
@Tag(name = "用户管理", description = "用户相关接口")
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @Operation(summary = "用户登录")
    @PostMapping("/login")
    public Result<String> login( @RequestBody Map<String, String> params) {
        try {
            String userCode = params.get("userCode");
            String password = params.get("password");
            String token = userService.login(userCode, password);
            return Result.success("登录成功", token);
        } catch (Exception e) {
            return Result.fail(e.getMessage());
        }
    }

    @Operation(summary = "用户登录(JSON)")
    @PostMapping("/login-json")
    public Result<String> loginJson(@RequestBody Map<String, String> params) {
        try {
            String userCode = params.get("userCode");
            String password = params.get("password");
            String token = userService.login(userCode, password);
            return Result.success("登录成功", token);
        } catch (Exception e) {
            return Result.fail(e.getMessage());
        }
    }

    @Operation(summary = "根据用户编码查询用户")
    @GetMapping("/info/{userCode}")
    public Result<User> getUserInfo(
            @Parameter(description = "用户编码", required = true)
            @PathVariable String userCode) {
        User user = userService.getByUserCode(userCode);
        if (user == null) {
            return Result.fail("用户不存在");
        }
        // 清空密码
        user.setUserPassword(null);
        return Result.success(user);
    }

    @Operation(summary = "用户注册")
    @PostMapping("/register")
    public Result<String> register(@Validated @RequestBody User user) {
        try {
            // 检查用户是否已存在
            User existUser = userService.getByUserCode(user.getUserCode());
            if (existUser != null) {
                return Result.fail("用户编码已存在");
            }

            // 加密密码
            String hashedPassword = cn.hutool.crypto.digest.BCrypt.hashpw(user.getUserPassword());
            user.setUserPassword(hashedPassword);
            user.setEnable(1); // 默认启用

            boolean saved = userService.save(user);
            if (saved) {
                return Result.success("注册成功");
            } else {
                return Result.fail("注册失败");
            }
        } catch (Exception e) {
            return Result.fail(e.getMessage());
        }
    }
}
