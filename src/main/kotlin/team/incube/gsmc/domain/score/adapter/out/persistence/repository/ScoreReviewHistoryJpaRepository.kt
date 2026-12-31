package team.incube.gsmc.domain.score.adapter.out.persistence.repository

import org.springframework.data.jpa.repository.JpaRepository
import team.incube.gsmc.domain.score.adapter.out.persistence.entity.ScoreReviewHistoryJpaEntity

/**
 * 심사 취소·정정 감사 이력에 대한 JPA 기반 저장소 인터페이스입니다.
 */
interface ScoreReviewHistoryJpaRepository : JpaRepository<ScoreReviewHistoryJpaEntity, Long>
