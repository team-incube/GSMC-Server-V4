package team.incube.gsmc.domain.score.adapter.web

import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.score.SearchRejectedScoresQuery

data class SearchRejectedScoreCaseInput(
    val year: Int? = null,
    val categoryType: CategoryType? = null,
    val limit: Int = 20,
    val page: Int = 0,
) {
    fun toQuery(): SearchRejectedScoresQuery = SearchRejectedScoresQuery(year, categoryType, limit, page)
}
