package team.incube.gsmc.domain.score.adapter.out.persistence.entity

import team.incube.gsmc.domain.score.ScoreRejection

fun ScoreRejectionJpaEntity.toDomain(): ScoreRejection =
    ScoreRejection(
        rejectionId = rejectionId,
        scoreId = scoreId,
        categoryType = categoryType,
        categoryKoreanName = categoryKoreanName,
        activityName = activityName,
        rejectionReason = rejectionReason,
        rejectedAt = rejectedAt,
    )

fun ScoreRejection.toEntity(): ScoreRejectionJpaEntity =
    ScoreRejectionJpaEntity(
        rejectionId = rejectionId,
        scoreId = scoreId,
        categoryType = categoryType,
        categoryKoreanName = categoryKoreanName,
        activityName = activityName,
        rejectionReason = rejectionReason,
        rejectedAt = rejectedAt,
    )
