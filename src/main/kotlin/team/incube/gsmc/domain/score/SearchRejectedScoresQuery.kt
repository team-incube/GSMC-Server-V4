package team.incube.gsmc.domain.score

import team.incube.gsmc.domain.category.CategoryType

/**
 * 반려 사례 검색 조건입니다.
 *
 * @param year 반려 연도 — 마지막 수정 시각(반려 시각) 기준
 * @param categoryType 카테고리 유형 — JLPT/JPT는 신청 당시 유형 기준으로 필터링한다
 * @param limit 페이지 크기
 * @param page 페이지 번호
 */
data class SearchRejectedScoresQuery(
    val year: Int?,
    val categoryType: CategoryType?,
    val limit: Int,
    val page: Int,
)
