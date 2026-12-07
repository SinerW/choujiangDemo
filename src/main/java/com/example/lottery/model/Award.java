package com.example.lottery.model;

import lombok.Data;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.time.LocalDateTime;

/**
 * 奖项实体（JPA，当前存 H2 内存库）。
 * 换 MySQL：application.yaml 改 datasource + 引入驱动即可，实体无需改动。
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "t_award")
public class Award {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 奖项名称，如"一等奖" */
    @Column(nullable = false, length = 64)
    private String name;

    /** 奖项描述 / 奖品说明 */
    @Column(length = 255)
    private String description;

    /** IDLE-未开始 DRAWING-进行中 FINISHED-已抽完 */
    @Column(nullable = false, length = 16)
    private String status = "IDLE";

    private LocalDateTime createTime = LocalDateTime.now();
}
