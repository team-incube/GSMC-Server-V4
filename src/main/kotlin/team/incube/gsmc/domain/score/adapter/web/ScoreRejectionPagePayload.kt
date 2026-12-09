package team.incube.gsmc.domain.score.adapter.web

import team.incube.gsmc.domain.score.ScoreRejection
import team.incube.gsmc.domain.score.ScoreRejectionSearchResult

/**
 * 반려 사례 검색 GraphQL 응답 DTO입니다. 학생 식별 정보와 내부 점수 ID는 노출하지 않습니다.
 */
data class ScoreRejectionPagePayload(
    val items: List<ScoreRejection>,
    val totalPages: Int,
    val totalElements: Int,
)

fun ScoreRejectionSearchResult.toPayload(): ScoreRejectionPagePayload =
    ScoreRejectionPagePayload(
        items = items,
        totalPages = totalPages,
        totalElements = totalElements.toInt(),
    )
