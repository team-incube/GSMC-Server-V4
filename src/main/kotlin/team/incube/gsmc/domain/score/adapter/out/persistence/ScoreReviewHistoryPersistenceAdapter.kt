package team.incube.gsmc.domain.score.adapter.out.persistence

import team.incube.gsmc.domain.score.ScoreReviewHistory
import team.incube.gsmc.domain.score.adapter.out.persistence.entity.toDomain
import team.incube.gsmc.domain.score.adapter.out.persistence.entity.toEntity
import team.incube.gsmc.domain.score.adapter.out.persistence.repository.ScoreReviewHistoryJpaRepository
import team.incube.gsmc.domain.score.port.out.ScoreReviewHistoryPersistencePort
import team.incube.gsmc.global.annotation.PortDirection
import team.incube.gsmc.global.annotation.adapter.Adapter

/**
 * 심사 취소·정정 감사 이력의 저장을 담당하는 아웃바운드 어댑터 클래스입니다. [ScoreReviewHistoryPersistencePort]를 구현합니다.
 */
@Adapter(direction = PortDirection.OUTBOUND)
class ScoreReviewHistoryPersistenceAdapter(
    private val scoreReviewHistoryJpaRepository: ScoreReviewHistoryJpaRepository,
) : ScoreReviewHistoryPersistencePort {
    override fun save(history: ScoreReviewHistory): ScoreReviewHistory =
        scoreReviewHistoryJpaRepository.save(history.toEntity()).toDomain()
}
