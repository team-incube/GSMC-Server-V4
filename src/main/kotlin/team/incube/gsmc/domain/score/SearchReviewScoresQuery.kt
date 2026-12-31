package team.incube.gsmc.domain.score

import team.incube.gsmc.domain.category.CategoryType

/**
 * 교사용 심사 점수 검색 조건입니다. null인 조건은 검색 필터에서 제외한다.
 *
 * @param statuses 조회할 심사 상태 — [REVIEW_STATUSES]의 부분집합이며, 비어 있으면 [REVIEW_STATUSES] 전체
 * @param grade 점수 소유자의 학년
 * @param classNumber 점수 소유자의 반
 * @param name 점수 소유자 이름의 부분 일치 조건
 * @param categoryType 카테고리 유형 — JLPT/JPT는 신청 당시 유형 기준으로 필터링한다
 * @param keyword 제출 내용(활동명, 증빙자료 제목·내용)의 부분 일치 조건
 * @param limit 페이지 크기
 * @param page 페이지 번호
 */
data class SearchReviewScoresQuery(
    val statuses: Set<ScoreStatus>,
    val grade: Int?,
    val classNumber: Int?,
    val name: String?,
    val categoryType: CategoryType?,
    val keyword: String?,
    val limit: Int,
    val page: Int,
) {
    companion object {
        /** 심사 대상이 되는 상태. 신청이 끝나지 않은 [ScoreStatus.INCOMPLETE]는 제외한다. */
        val REVIEW_STATUSES: Set<ScoreStatus> = setOf(ScoreStatus.PENDING, ScoreStatus.APPROVED, ScoreStatus.REJECTED)

        /** 이름·키워드 조건의 최대 길이 */
        const val MAX_TEXT_LENGTH = 100
    }
}
