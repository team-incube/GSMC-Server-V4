package team.incube.gsmc.domain.score.adapter.web

import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.score.SearchScoreRejectionsQuery

/**
 * 반려 사례 검색 GraphQL 입력 DTO입니다.
 *
 * @param year 반려 연도, 비우면 전체
 * @param categoryType 카테고리 유형, 비우면 전체
 * @param limit 페이지 크기 (1~100)
 * @param page 0부터 시작하는 페이지 번호
 * @param keyword 활동명·반려 사유 검색어, 비우면 전체
 */
data class SearchScoreRejectionInput(
    val year: Int? = null,
    val categoryType: CategoryType? = null,
    val limit: Int = 20,
    val page: Int = 0,
    val keyword: String? = null,
) {
    fun toQuery(): SearchScoreRejectionsQuery = SearchScoreRejectionsQuery(year, categoryType, limit, page, keyword)
}
