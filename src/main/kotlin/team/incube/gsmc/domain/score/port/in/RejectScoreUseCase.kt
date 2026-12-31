@file:Suppress("ktlint:standard:package-name")

package team.incube.gsmc.domain.score.port.`in`

import team.incube.gsmc.domain.score.ReviewScoreCommand

/**
 * 점수 거절 유스케이스 인터페이스입니다. 교사(TEACHER) 이상만 호출할 수 있다.
 */
interface RejectScoreUseCase {
    /**
     * @param scoreId 거절할 점수 요청 ID
     * @param rejectionReason 거절 사유 — 승인된 점수를 반려로 정정할 때는 정정 사유로도 기록된다
     * @param command 확인 값 — 승인된 점수를 반려로 정정할 때는 기대 상태·버전이 필요하며, 사유는 [rejectionReason]을 쓴다
     * @return 처리 성공 여부
     */
    fun execute(
        scoreId: Long,
        rejectionReason: String,
        command: ReviewScoreCommand = ReviewScoreCommand(),
    ): Boolean
}
