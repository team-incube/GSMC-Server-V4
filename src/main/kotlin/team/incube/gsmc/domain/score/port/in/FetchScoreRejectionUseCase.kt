@file:Suppress("ktlint:standard:package-name")

package team.incube.gsmc.domain.score.port.`in`

import team.incube.gsmc.domain.score.ScoreRejectionDetail

/**
 * 교사용 반려 사례 상세 조회 유스케이스 인터페이스입니다.
 */
interface FetchScoreRejectionUseCase {
    /**
     * 반려 사례의 당시 기록과 원본 점수의 현재 상태를 조회한다.
     *
     * @param rejectionId 반려 사례 식별자
     * @return 반려 사례 상세
     */
    fun execute(rejectionId: Long): ScoreRejectionDetail
}
