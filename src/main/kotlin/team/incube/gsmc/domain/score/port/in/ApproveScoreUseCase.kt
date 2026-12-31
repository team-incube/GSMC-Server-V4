@file:Suppress("ktlint:standard:package-name")

package team.incube.gsmc.domain.score.port.`in`

import team.incube.gsmc.domain.score.ReviewScoreCommand

/**
 * 점수 승인 유스케이스 인터페이스입니다. 교사(TEACHER) 이상만 호출할 수 있다.
 */
interface ApproveScoreUseCase {
    /**
     * @param scoreId 승인할 점수 요청 ID
     * @param command 확인 값 — 반려된 점수를 승인으로 정정할 때는 기대 상태·버전·사유가 모두 필요하다
     * @return 처리 성공 여부
     */
    fun execute(
        scoreId: Long,
        command: ReviewScoreCommand = ReviewScoreCommand(),
    ): Boolean
}
