package team.incube.gsmc.domain.score

import team.incube.gsmc.domain.category.CategoryType
import java.time.LocalDateTime

/**
 * 학생 식별 정보를 뺀 반려 사례 한 건입니다.
 *
 * @param scoreId 점수 ID
 * @param categoryType 표시용 카테고리 유형 — 신청 당시 유형([Score.submittedCategoryType])이 있으면 그 값
 * @param categoryKoreanName 표시용 카테고리 한글명
 * @param activityName 활동명
 * @param rejectionReason 반려 사유
 * @param rejectedAt 반려 일시 — 반려 후 사유만 고친 경우 그 시각
 */
data class RejectedScoreCase(
    val scoreId: Long,
    val categoryType: CategoryType,
    val categoryKoreanName: String,
    val activityName: String?,
    val rejectionReason: String,
    val rejectedAt: LocalDateTime,
)

/**
 * 반려 사례 검색 결과
 *
 * @param items 반려 사례 목록
 * @param totalElements 전체 검색 결과 수
 * @param totalPages 전체 페이지 수
 */
data class RejectedScoreCaseSearchResult(
    val items: List<RejectedScoreCase>,
    val totalElements: Long,
    val totalPages: Int,
)
