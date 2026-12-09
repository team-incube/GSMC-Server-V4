package team.incube.gsmc.domain.score

import java.time.LocalDateTime

/** 현재 심사 대기 중인 점수의 회원별 요약입니다. */
data class MemberPendingScore(
    val memberId: Long,
    val pendingCount: Int,
    val latestRequestedAt: LocalDateTime?,
)
