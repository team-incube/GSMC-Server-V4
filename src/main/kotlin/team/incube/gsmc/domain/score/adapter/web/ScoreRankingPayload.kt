package team.incube.gsmc.domain.score.adapter.web

import team.incube.gsmc.domain.member.adapter.web.MemberPayload
import team.incube.gsmc.domain.member.adapter.web.toPayload
import team.incube.gsmc.domain.score.ScoreRanking

/**
 * 학생 한 명의 순위 GraphQL 응답 DTO입니다.
 */
data class ScoreRankingPayload(
    val rank: Int,
    val member: MemberPayload,
    val score: Int,
)

fun ScoreRanking.toPayload(): ScoreRankingPayload =
    ScoreRankingPayload(
        rank = rank,
        member = member.toPayload(),
        score = score,
    )
