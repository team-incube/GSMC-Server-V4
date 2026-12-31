package team.incube.gsmc.domain.score.adapter.web

import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.score.ScoreStatus
import team.incube.gsmc.domain.score.SearchReviewScoresQuery

data class SearchReviewScoreInput(
    val statuses: List<ScoreStatus>? = null,
    val grade: Int? = null,
    val classNumber: Int? = null,
    val name: String? = null,
    val categoryType: CategoryType? = null,
    val keyword: String? = null,
    val limit: Int = 20,
    val page: Int = 0,
) {
    fun toQuery(): SearchReviewScoresQuery =
        SearchReviewScoresQuery(
            statuses = statuses.orEmpty().toSet(),
            grade = grade,
            classNumber = classNumber,
            name = name,
            categoryType = categoryType,
            keyword = keyword,
            limit = limit,
            page = page,
        )
}
