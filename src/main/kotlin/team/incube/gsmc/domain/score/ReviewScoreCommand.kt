package team.incube.gsmc.domain.score

/**
 * 승인·반려·심사 취소 요청에 함께 오는 확인 값
 *
 * 이미 결정된 점수를 취소·정정할 때는 [expectedStatus], [expectedVersion], [reason]이 모두 필요하다.
 * 첫 심사에서는 생략할 수 있고, 값이 오면 검증만 한다.
 *
 * @param expectedStatus 교사가 화면에서 확인한 점수 상태
 * @param expectedVersion 교사가 화면에서 확인한 점수 버전([Score.version])
 * @param reason 취소·정정 사유 (1자 이상 500자 이하)
 */
data class ReviewScoreCommand(
    val expectedStatus: ScoreStatus? = null,
    val expectedVersion: Long? = null,
    val reason: String? = null,
)
