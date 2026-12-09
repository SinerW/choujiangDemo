package com.sjzd.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户实体
 *
 * @author sjzd
 * @since 2024-06-18
 */
@Data
@Schema(description = "用户信息")
@TableName("sys_user")
public class User implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    @Schema(description = "用户ID")
    private Long id;

    @Schema(description = "用户编码")
    private String userCode;

    @Schema(description = "用户名")
    private String userName;

    @Schema(description = "密码")
    private String userPassword;

    @Schema(description = "所属组织机构编码")
    private String orgCode;

    @Schema(description = "状态：0-禁用，1-启用")
    private Integer enable;

    @Schema(description = "删除标记：0-正常，1-删除")
    @TableLogic
    private Integer activity;

    @Schema(description = "创建时间")
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime addTime;

    @Schema(description = "更新时间")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @Schema(description = "创建人")
    @TableField(fill = FieldFill.INSERT)
    private String createrCode;

    @Schema(description = "更新人")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateCode;
}
