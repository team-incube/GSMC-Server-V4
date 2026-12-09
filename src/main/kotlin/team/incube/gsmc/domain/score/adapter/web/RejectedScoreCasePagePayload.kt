package team.incube.gsmc.domain.score.adapter.web

import team.incube.gsmc.domain.score.RejectedScoreCase
import team.incube.gsmc.domain.score.RejectedScoreCaseSearchResult

/**
 * 반려 사례 조회 Query의 GraphQL 응답 DTO입니다.
 * 도메인 [RejectedScoreCaseSearchResult]의 `totalElements`(`Long`)를 `Int`로 변환합니다.
 */
data class RejectedScoreCasePagePayload(
    val items: List<RejectedScoreCase>,
    val totalPages: Int,
    val totalElements: Int,
)

fun RejectedScoreCaseSearchResult.toPayload(): RejectedScoreCasePagePayload =
    RejectedScoreCasePagePayload(items, totalPages, totalElements.toInt())
