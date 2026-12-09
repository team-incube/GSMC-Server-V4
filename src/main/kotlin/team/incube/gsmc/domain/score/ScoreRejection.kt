package team.incube.gsmc.domain.score

import team.incube.gsmc.domain.category.CategoryType
import java.time.LocalDateTime

/**
 * 점수 반려 사례
 *
 * 반려될 때마다 하나씩 남는 이력으로, 원본 점수가 재제출·삭제되어도 유지된다.
 * 내년 운영 안내 자료용이므로 학생 식별 정보는 담지 않는다.
 *
 * @param rejectionId 반려 사례 식별자
 * @param scoreId 원본 점수 식별자 (추적용)
 * @param categoryType 표시용 카테고리 유형 — JLPT·JPT는 신청 당시 시험 종류
 * @param categoryKoreanName 표시용 카테고리 한글명 — JLPT·JPT는 시험 종류 이름
 * @param activityName 활동명
 * @param rejectionReason 반려 사유
 * @param rejectedAt 반려 일시
 */
data class ScoreRejection(
    val rejectionId: Long,
    val scoreId: Long?,
    val categoryType: CategoryType,
    val categoryKoreanName: String,
    val activityName: String?,
    val rejectionReason: String,
    val rejectedAt: LocalDateTime,
) {
    companion object {
        /** 반려된 [score]로 새 반려 사례를 만든다. */
        fun of(
            score: Score,
            rejectionReason: String,
            rejectedAt: LocalDateTime,
        ): ScoreRejection =
            ScoreRejection(
                rejectionId = 0,
                scoreId = score.scoreId,
                categoryType = score.submittedCategoryType ?: score.category.categoryType,
                categoryKoreanName = score.submittedCategoryType?.name ?: score.category.categoryKoreanName,
                activityName = score.activityName,
                rejectionReason = rejectionReason,
                rejectedAt = rejectedAt,
            )
    }
}

/**
 * 반려 사례 검색 조건
 *
 * @param year 반려 연도, null이면 전체
 * @param categoryType 카테고리 유형, null이면 전체
 * @param limit 페이지 크기 (1~100)
 * @param page 0부터 시작하는 페이지 번호
 */
data class SearchScoreRejectionsQuery(
    val year: Int?,
    val categoryType: CategoryType?,
    val limit: Int,
    val page: Int,
)

/**
 * 반려 사례 검색 결과
 *
 * @param items 현재 페이지의 반려 사례 목록
 * @param totalElements 전체 결과 수
 * @param totalPages 전체 페이지 수
 */
data class ScoreRejectionSearchResult(
    val items: List<ScoreRejection>,
    val totalElements: Long,
    val totalPages: Int,
)
