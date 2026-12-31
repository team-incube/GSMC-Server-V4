package team.incube.gsmc.domain.score.adapter.out.persistence.entity

import team.incube.gsmc.domain.score.ScoreReviewHistory

fun ScoreReviewHistoryJpaEntity.toDomain(): ScoreReviewHistory =
    ScoreReviewHistory(
        historyId = historyId,
        scoreId = scoreId,
        fromStatus = fromStatus,
        toStatus = toStatus,
        actorId = actorId,
        reason = reason,
        submissionVersion = submissionVersion,
        createdAt = createdAt,
    )

fun ScoreReviewHistory.toEntity(): ScoreReviewHistoryJpaEntity =
    ScoreReviewHistoryJpaEntity(
        historyId = historyId,
        scoreId = scoreId,
        fromStatus = fromStatus,
        toStatus = toStatus,
        actorId = actorId,
        reason = reason,
        submissionVersion = submissionVersion,
        createdAt = createdAt,
    )
