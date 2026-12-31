package team.incube.gsmc.domain.score.port.out

import team.incube.gsmc.domain.score.ScoreRejection
import team.incube.gsmc.domain.score.SearchScoreRejectionsQuery

/**
 * 점수 반려 사례의 저장·조회를 추상화하는 아웃바운드 포트 인터페이스입니다.
 */
interface ScoreRejectionPersistencePort {
    /**
     * 반려 사례를 저장한다.
     *
     * @param rejection 저장할 반려 사례
     * @return 저장된 반려 사례
     */
    fun save(rejection: ScoreRejection): ScoreRejection

    /**
     * 반려 사례를 식별자로 조회한다.
     *
     * @param rejectionId 반려 사례 식별자
     * @return 반려 사례, 없으면 null
     */
    fun findById(rejectionId: Long): ScoreRejection?

    /**
     * 점수의 가장 최근 반려 사례의 사유를 바꾼다. 이미 반려된 점수의 사유만 고칠 때 사례가 중복되지 않게 쓴다.
     *
     * @param scoreId 원본 점수 식별자
     * @param rejectionReason 새 반려 사유
     */
    fun updateLatestReasonByScoreId(
        scoreId: Long,
        rejectionReason: String,
    )

    /**
     * 검색 조건에 맞는 현재 페이지의 반려 사례를 최근 반려 순으로 조회한다.
     *
     * @param query 검색 조건
     * @return 현재 페이지의 반려 사례 목록
     */
    fun findAllBySearchCondition(query: SearchScoreRejectionsQuery): List<ScoreRejection>

    /**
     * 검색 조건에 맞는 전체 반려 사례 수를 조회한다.
     *
     * @param query 검색 조건 (페이지 관련 필드는 사용하지 않는다)
     * @return 전체 반려 사례 수
     */
    fun countBySearchCondition(query: SearchScoreRejectionsQuery): Long
}
