package team.incube.gsmc.domain.score.port.out

import team.incube.gsmc.domain.score.ScoreReviewHistory

/**
 * 심사 취소·정정 감사 이력 영속성을 추상화하는 아웃바운드 포트 인터페이스입니다.
 */
interface ScoreReviewHistoryPersistencePort {
    fun save(history: ScoreReviewHistory): ScoreReviewHistory
}
