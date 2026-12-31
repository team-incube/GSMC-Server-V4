package team.incube.gsmc.domain.score

/**
 * 점수 요청 심사 상태
 *
 * 상태 전이: `INCOMPLETE → PENDING → APPROVED`
 *                               `↘ REJECTED → PENDING (재제출)`
 * 교사는 `APPROVED`/`REJECTED`를 `PENDING`으로 되돌리거나(심사 취소) 서로 정정할 수 있다.
 * 비누적 카테고리에서 새 점수가 승인되면 기존 승인 점수는 `SUPERSEDED`가 되고, 새 승인이 취소·반려되면
 * 가장 최근에 대체된 점수가 다시 `APPROVED`로 복구된다.
 */
enum class ScoreStatus {
    /** 학생이 아직 제출하지 않은 초기 상태 */
    INCOMPLETE,

    /** 제출 후 교사 검토 대기 중 */
    PENDING,

    /** 교사 승인 완료 — 최종 점수에 반영 */
    APPROVED,

    /** 교사 반려 — 수정 후 재제출 가능 */
    REJECTED,

    /** 비누적 카테고리에서 새 승인에 밀려난 이전 승인 — 인정 점수에서 빠지지만 복구를 위해 증빙과 함께 보존한다 */
    SUPERSEDED,
    ;

    companion object {
        /** 학생이 증빙·파일을 수정하거나 지울 수 없고 재제출로 덮어쓸 수도 없는 상태 */
        val LOCKED: Set<ScoreStatus> = setOf(APPROVED, SUPERSEDED)
    }
}
