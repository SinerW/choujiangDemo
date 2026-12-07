package com.example.lottery.repository;

import com.example.lottery.model.Award;
import org.springframework.data.jpa.repository.JpaRepository;

/** 奖项仓储。后续换 MySQL 零改动；轮次/分配记录的仓储在此扩展。 */
public interface AwardRepository extends JpaRepository<Award, Long> {
}
