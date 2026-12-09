package team.incube.gsmc.domain.score.adapter.out.persistence.repository

import org.springframework.data.jpa.repository.JpaRepository
import team.incube.gsmc.domain.score.adapter.out.persistence.entity.ScoreRejectionJpaEntity

/**
 * 점수 반려 사례에 대한 JPA 기반 저장소 인터페이스입니다.
 */
interface ScoreRejectionJpaRepository : JpaRepository<ScoreRejectionJpaEntity, Long> {
    fun findFirstByScoreIdOrderByRejectedAtDescRejectionIdDesc(scoreId: Long): ScoreRejectionJpaEntity?
}
