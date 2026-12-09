package team.incube.gsmc.domain.score

import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.user.User

/**
 * 순위 조회 조건
 *
 * @param grade 학년 (1~3)
 * @param classNumber 반 (1~4), null이면 학년 전체
 * @param categoryType 순위 기준 카테고리 유형, null이면 총점
 */
data class ScoreRankingQuery(
    val grade: Int,
    val classNumber: Int?,
    val categoryType: CategoryType?,
)

/**
 * 학생 한 명의 순위
 *
 * @param rank 1부터 시작하는 순위. 동점이어도 정렬 순서대로 매기므로 공동 순위가 없다.
 * @param member 학생
 * @param score 순위 기준 점수 (총점 또는 카테고리 인정 점수, 승인된 점수만 반영)
 */
data class ScoreRanking(
    val rank: Int,
    val member: User,
    val score: Int,
)
