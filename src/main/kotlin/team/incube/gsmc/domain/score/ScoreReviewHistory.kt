package team.incube.gsmc.domain.score

import java.time.LocalDateTime

/**
 * 심사 취소·정정 감사 이력
 *
 * 이미 결정된(`APPROVED`/`REJECTED`) 점수를 교사가 `PENDING`으로 되돌리거나 반대 결과로 정정할 때마다 한 건을 남긴다.
 * 첫 심사(`PENDING`에서의 승인·반려)는 남기지 않는다. 원본 점수가 삭제되어도 이력은 남는다.
 *
 * @param historyId 이력 식별자
 * @param scoreId 대상 점수 ID
 * @param fromStatus 처리 전 상태
 * @param toStatus 처리 후 상태
 * @param actorId 처리한 교사의 사용자 ID
 * @param reason 취소·정정 사유
 * @param submissionVersion 처리 당시 교사가 확인한 점수의 제출·심사 버전([Score.version])
 * @param createdAt 처리 시각
 */
data class ScoreReviewHistory(
    val historyId: Long,
    val scoreId: Long,
    val fromStatus: ScoreStatus,
    val toStatus: ScoreStatus,
    val actorId: Long,
    val reason: String,
    val submissionVersion: Long,
    val createdAt: LocalDateTime,
)
