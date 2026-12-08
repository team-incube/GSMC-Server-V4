package team.incube.gsmc.domain.score.adapter.web

import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.score.ScoreRankingQuery

/**
 * 반·학년 순위 조회 GraphQL 입력 DTO입니다.
 *
 * @param grade 학년 (1~3)
 * @param classNumber 반 (1~4), 비우면 학년 전체
 * @param categoryType 순위 기준 카테고리 유형, 비우면 총점
 */
data class SearchScoreRankingInput(
    val grade: Int,
    val classNumber: Int? = null,
    val categoryType: CategoryType? = null,
) {
    fun toQuery(): ScoreRankingQuery = ScoreRankingQuery(grade, classNumber, categoryType)
}
