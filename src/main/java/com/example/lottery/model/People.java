package com.example.lottery.model;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 人员实体（员工/访客/老板，纯 POJO，映射见 resources/mapper/PeopleMapper.xml，表 people）。
 * 参与抽奖的用户即此表的记录，PeopleOpenId 用于与小程序登录态关联。
 */
@Data
@NoArgsConstructor
public class People {

    /** 员工类型：员工 */
    public static final int TYPE_STAFF = 0;
    /** 员工类型：访客 */
    public static final int TYPE_VISITOR = 1;
    /** 员工类型：老板 */
    public static final int TYPE_BOSS = 2;

    /** 部门：研发部 */
    public static final int COM_RD = 0;
    /** 部门：商务部 */
    public static final int COM_BUSINESS = 1;
    /** 部门：财务部门 */
    public static final int COM_FINANCE = 2;
    /** 部门：总经办 */
    public static final int COM_OFFICE = 4;

    /** 主键，列 Id */
    private Long id;

    /** 员工编码，列 PeopleCode（有 idx_1 索引） */
    private String peopleCode;

    /** 员工姓名，列 PeopleName */
    private String peopleName;

    /** 员工类型 0：员工 1：访客 2：老板，列 PeopleType */
    private Integer peopleType;

    /** 员工部门：0：研发部；1：商务部；2：财务部门；4：总经办，列 PeopleCom */
    private Integer peopleCom;

    /** 员工 openId（小程序登录态关联字段），列 PeopleOpenId */
    private String peopleOpenId;

    /** 入职时间，列 StartTime（可空：访客无入职时间；员工/老板按实际入职时间参与 START 因子分档） */
    private LocalDateTime startTime;
}
