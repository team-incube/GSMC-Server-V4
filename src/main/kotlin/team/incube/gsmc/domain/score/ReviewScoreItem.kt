package team.incube.gsmc.domain.score

import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.user.User

/**
 * 교사용 심사 점수 검색 결과 한 건과 점수 소유자 정보입니다.
 *
 * @param score 점수 — 현재 상태, 반려 사유, 직접 첨부 파일과 증빙자료 파일을 포함한다
 * @param member 점수 소유자
 * @param categoryType 표시용 카테고리 유형 — 신청 당시 유형([Score.submittedCategoryType])이 있으면 그 값
 * @param categoryKoreanName 표시용 카테고리 한글명 — 신청 당시 유형이 있으면 그 유형의 이름
 */
data class ReviewScoreItem(
    val score: Score,
    val member: User,
    val categoryType: CategoryType,
    val categoryKoreanName: String,
)

/**
 * 교사용 심사 점수 검색 결과
 *
 * @param items 검색된 점수 목록
 * @param totalElements 전체 검색 결과 수
 * @param totalPages 전체 페이지 수
 */
data class ReviewScoreSearchResult(
    val items: List<ReviewScoreItem>,
    val totalElements: Long,
    val totalPages: Int,
)
