package team.incube.gsmc.domain.score.adapter.web

import team.incube.gsmc.domain.category.CategoryType
import team.incube.gsmc.domain.member.adapter.web.MemberPayload
import team.incube.gsmc.domain.member.adapter.web.toPayload
import team.incube.gsmc.domain.score.ReviewScoreItem
import team.incube.gsmc.domain.score.ReviewScoreSearchResult
import team.incube.gsmc.domain.score.Score

/**
 * 교사용 심사 점수 검색 Query의 GraphQL 응답 DTO입니다.
 * 도메인 [ReviewScoreSearchResult]의 `totalElements`(`Long`)를 `Int`로 변환합니다.
 */
data class ReviewScorePagePayload(
    val items: List<ReviewScoreItemPayload>,
    val totalPages: Int,
    val totalElements: Int,
)

/** 교사용 심사 점수 검색 결과 한 건의 GraphQL 응답 DTO입니다. */
data class ReviewScoreItemPayload(
    val score: Score,
    val member: MemberPayload,
    val categoryType: CategoryType,
    val categoryKoreanName: String,
)

private fun ReviewScoreItem.toPayload(): ReviewScoreItemPayload =
    ReviewScoreItemPayload(
        score = score,
        member = member.toPayload(),
        categoryType = categoryType,
        categoryKoreanName = categoryKoreanName,
    )

/**
 * 도메인 모델 [ReviewScoreSearchResult]를 [ReviewScorePagePayload]로 변환한다.
 *
 * @receiver 변환할 도메인 객체
 * @return 변환된 [ReviewScorePagePayload]
 */
fun ReviewScoreSearchResult.toPayload(): ReviewScorePagePayload =
    ReviewScorePagePayload(
        items = items.map { it.toPayload() },
        totalPages = totalPages,
        totalElements = totalElements.toInt(),
    )
