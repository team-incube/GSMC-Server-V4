@file:Suppress("ktlint:standard:package-name")

package team.incube.gsmc.domain.score.port.`in`

import team.incube.gsmc.domain.score.ReviewScoreCommand

/**
 * 심사 취소 유스케이스 인터페이스입니다. 승인·반려된 점수를 심사 대기(`PENDING`)로 되돌리며, 교사(TEACHER) 이상만 호출할 수 있다.
 */
interface CancelScoreReviewUseCase {
    /**
     * @param scoreId 심사를 취소할 점수 요청 ID
     * @param command 확인 값 — 기대 상태(`APPROVED`/`REJECTED`)·버전·사유가 모두 필요하다
     * @return 처리 성공 여부
     */
    fun execute(
        scoreId: Long,
        command: ReviewScoreCommand,
    ): Boolean
}
